package com.speakit.stt.websocket;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.speakit.billing.entity.PlanType;
import com.speakit.billing.entity.SubscriptionStatus;
import com.speakit.parameter.service.SystemParameterService;
import com.speakit.security.JwtService;
import com.speakit.security.WebSocketAuthHelper;
import com.speakit.user.entity.User;
import com.speakit.user.repository.UserRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.*;
import org.springframework.web.socket.client.standard.StandardWebSocketClient;
import org.springframework.web.socket.handler.AbstractWebSocketHandler;
import org.springframework.web.socket.handler.TextWebSocketHandler;

import java.io.IOException;
import java.net.URI;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Phase 4: Live Voice Bridge — ElevenLabs Streaming TTS WebSocket Proxy.
 *
 * Flow:
 *   iOS client → /ws/live-tts?token=JWT&voiceId=xxx
 *   → Backend validates JWT, checks PRO_PLUS plan gate
 *   → Opens ElevenLabs streaming TTS WS (wss://api.elevenlabs.io/v1/text-to-speech/{voiceId}/stream-input)
 *   → Forwards text JSON chunks from iOS → ElevenLabs upstream
 *   → Receives binary audio (MP3) frames from ElevenLabs → forwards to iOS
 *
 * ElevenLabs Streaming TTS Protocol:
 *   - Send: {"text":"sentence chunk","try_trigger_generation":true}
 *   - Send: {"text":""} to flush and close
 *   - Receive: binary MP3 audio chunks (stream them directly to client for playback)
 *   - Model: eleven_flash_v2_5 (lowest latency, ~75ms first chunk)
 *
 * Plan Gate: PRO_PLUS and above only.
 * Target latency: < 800ms end-to-end (Sarvam STT ~100-200ms + ElevenLabs TTS ~75ms + network).
 */
@Component
@Slf4j
public class ElevenLabsLiveTtsWebSocketHandler extends AbstractWebSocketHandler {

    private final WebSocketAuthHelper webSocketAuthHelper;
    private final UserRepository userRepository;
    private final ObjectMapper objectMapper;
    private final SystemParameterService systemParameterService;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.speakit.billing.service.SubscriptionService subscriptionService;

    public ElevenLabsLiveTtsWebSocketHandler(
            JwtService jwtService,
            UserRepository userRepository,
            ObjectMapper objectMapper,
            SystemParameterService systemParameterService) {
        this(new WebSocketAuthHelper(null, jwtService, userRepository), userRepository, objectMapper, systemParameterService);
    }

    @org.springframework.beans.factory.annotation.Autowired
    public ElevenLabsLiveTtsWebSocketHandler(
            WebSocketAuthHelper webSocketAuthHelper,
            UserRepository userRepository,
            ObjectMapper objectMapper,
            SystemParameterService systemParameterService) {
        this.webSocketAuthHelper = webSocketAuthHelper;
        this.userRepository = userRepository;
        this.objectMapper = objectMapper;
        this.systemParameterService = systemParameterService;
    }

    @Value("${elevenlabs.apiKey:}")
    private String elevenLabsApiKey;

    // ElevenLabs streaming TTS base URL
    private static final String EL_STREAM_BASE = "wss://api.elevenlabs.io/v1/text-to-speech/%s/stream-input?model_id=eleven_flash_v2_5&output_format=mp3_44100_128";

    // Tracks upstream ElevenLabs sessions per client session ID
    private final Map<String, WebSocketSession> upstreamSessions = new ConcurrentHashMap<>();
    private final Map<String, AtomicBoolean> upstreamReady = new ConcurrentHashMap<>();
    private final Map<String, AtomicBoolean> upstreamConnecting = new ConcurrentHashMap<>();
    private final Map<String, Queue<String>> pendingTextQueues = new ConcurrentHashMap<>();

    @Override
    public void afterConnectionEstablished(WebSocketSession session) throws Exception {
        String query = session.getUri() != null ? session.getUri().getQuery() : null;

        if (!webSocketAuthHelper.hasAuthParam(query)) {
            log.warn("Live TTS WS: Missing auth token/ticket. Closing session {}", session.getId());
            session.close(new CloseStatus(4001, "Authentication required"));
            return;
        }

        // --- Feature Flag Gate: VOICE_BRIDGE_FLAG ---
        if (!systemParameterService.isVoiceBridgeEnabled()) {
            log.info("Live TTS WS: Connection rejected. Voice Bridge is disabled by feature flag.");
            session.close(new CloseStatus(4003, "Voice Bridge feature is currently disabled"));
            return;
        }

        // --- Authentication: ticket or JWT with sessionVersion + active check ---
        WebSocketAuthHelper.AuthResult auth = webSocketAuthHelper.authenticate(query);
        if (!auth.isAuthenticated()) {
            log.warn("Live TTS WS: Authentication failed ({}). Closing session {}", auth.status(), session.getId());
            int code = auth.status() == WebSocketAuthHelper.Status.USER_INACTIVE ? 4003 : 4001;
            session.close(new CloseStatus(code, "Invalid or expired session"));
            return;
        }

        User user = auth.user();
        String username = user.getUsername();

        // --- Plan Gate: PRO_PLUS and above only ---
        PlanType plan = user.getPlanType() != null ? user.getPlanType() : PlanType.FREE;
        if (plan.getRank() < PlanType.PRO_PLUS.getRank()) {
            log.info("Live TTS WS: Access denied for user={} (plan={}). PRO_PLUS required.", username, plan);
            session.close(new CloseStatus(4003, "Live Voice Bridge requires Pro Plus plan"));
            return;
        }

        if (subscriptionService != null) {
            PlanType effectivePlan = subscriptionService.getEffectivePlan(plan, user.getSubscriptionStatus(), user.getPlanExpiry());
            if (effectivePlan.getRank() < PlanType.PRO_PLUS.getRank()) {
                log.info("Live TTS WS: Expired/inactive subscription for user={}", username);
                session.close(new CloseStatus(4003, "Active Pro Plus subscription required"));
                return;
            }
            java.time.LocalDate currentMonth = java.time.LocalDate.now().withDayOfMonth(1);
            long usedChars = (user.getUsageMonth() != null && !user.getUsageMonth().isBefore(currentMonth))
                    ? (user.getMonthlyTtsCharsUsed() + user.getMonthlySttCharsUsed())
                    : 0L;
            try {
                subscriptionService.validateMonthlyCharacterQuota(
                        usedChars, 0, plan, user.getSubscriptionStatus(), user.getPlanExpiry());
            } catch (IllegalStateException ex) {
                log.info("Live TTS WS: Monthly character quota exceeded for user={}", username);
                session.close(new CloseStatus(4003, "Monthly character quota exceeded"));
                return;
            }
        }

        // --- Voice ID from ?voiceId= query param ---
        String voiceId = webSocketAuthHelper.extractParam(query, "voiceId");
        if (voiceId == null || !voiceId.matches("^[a-zA-Z0-9_-]+$")) {
            log.warn("Live TTS WS: Missing or invalid voiceId for user={}. Closing session {}", username, session.getId());
            session.close(new CloseStatus(4004, "Valid voiceId query parameter is required"));
            return;
        }

        if (elevenLabsApiKey == null || elevenLabsApiKey.isBlank()) {
            log.error("Live TTS WS: ElevenLabs API key not configured. Closing session {}", session.getId());
            session.close(new CloseStatus(1011, "TTS service not configured"));
            return;
        }

        log.info("Live TTS WS: Client connected: user={}, plan={}, voiceId={}, sessionId={}",
                username, plan, voiceId, session.getId());

        // Store auth context on session
        session.getAttributes().put("username", username);
        session.getAttributes().put("userId", user.getId());
        session.getAttributes().put("voiceId", voiceId);
        session.getAttributes().put("planType", plan);
        session.getAttributes().put("subscriptionStatus", user.getSubscriptionStatus());
        if (user.getPlanExpiry() != null) {
            session.getAttributes().put("planExpiry", user.getPlanExpiry());
        }

        // Open ElevenLabs upstream WebSocket
        openUpstreamSession(session, voiceId);
    }

    @Override
    protected void handleTextMessage(WebSocketSession clientSession, TextMessage message) throws Exception {
        String payload = message.getPayload();
        int charsToBill = extractTextLength(payload);
        if (charsToBill > 0) {
            Long userId = (Long) clientSession.getAttributes().get("userId");
            if (userId != null) {
                if (subscriptionService != null) {
                    PlanType plan = (PlanType) clientSession.getAttributes().get("planType");
                    SubscriptionStatus status = (SubscriptionStatus) clientSession.getAttributes().get("subscriptionStatus");
                    LocalDateTime expiry = (LocalDateTime) clientSession.getAttributes().get("planExpiry");
                    LocalDate currentMonth = LocalDate.now().withDayOfMonth(1);
                    long usedChars = userRepository.findUsageLedgerById(userId)
                            .map(l -> (l.getUsageMonth() != null && !l.getUsageMonth().isBefore(currentMonth))
                                    ? (l.getTtsChars() + l.getSttChars())
                                    : 0L)
                            .orElse(0L);
                    try {
                        subscriptionService.validateMonthlyCharacterQuota(usedChars, charsToBill, plan, status, expiry);
                    } catch (IllegalStateException ex) {
                        log.info("Live TTS WS: Monthly character quota exhausted during session for userId={}", userId);
                        clientSession.close(new CloseStatus(4003, "Monthly character quota exceeded"));
                        closeUpstream(clientSession.getId());
                        return;
                    }
                }
                userRepository.incrementTtsCharsUsed(userId, charsToBill, LocalDate.now().withDayOfMonth(1));
            }
        }

        // Forward text chunk JSON from iOS client → ElevenLabs upstream
        String sessionId = clientSession.getId();
        WebSocketSession upstream = upstreamSessions.get(sessionId);
        if (upstream == null || !upstream.isOpen()) {
            Queue<String> queue = pendingTextQueues.computeIfAbsent(sessionId, k -> new ConcurrentLinkedQueue<>());
            if (queue.size() < 100) {
                queue.offer(payload);
            }
            AtomicBoolean connecting = upstreamConnecting.computeIfAbsent(sessionId, k -> new AtomicBoolean(false));
            if (!connecting.get()) {
                log.warn("Live TTS WS: Upstream not available for session {}. Opening/re-opening.", sessionId);
                String voiceId = (String) clientSession.getAttributes().get("voiceId");
                if (voiceId != null) {
                    openUpstreamSession(clientSession, voiceId);
                }
            } else {
                log.debug("Live TTS WS: Upstream handshake in flight for session {}; queued text frame.", sessionId);
            }
            return;
        }

        // iOS sends: {"text":"sentence chunk","try_trigger_generation":true}
        // or: {"text":""} to flush/end
        log.debug("Live TTS WS: Forwarding text chunk ({} chars) for session {}", payload.length(), clientSession.getId());

        try {
            upstream.sendMessage(new TextMessage(payload));
        } catch (IOException e) {
            log.error("Live TTS WS: Failed to forward text to ElevenLabs for session {}", clientSession.getId(), e);
        }
    }

    private int extractTextLength(String payload) {
        if (payload == null || payload.isBlank()) {
            return 0;
        }
        try {
            JsonNode node = objectMapper.readTree(payload);
            return node.path("text").asText("").trim().length();
        } catch (Exception e) {
            log.warn("Live TTS WS: Failed to parse incoming text payload for character billing: {}", e.getMessage());
            return 0;
        }
    }

    @Override
    protected void handleBinaryMessage(WebSocketSession clientSession, BinaryMessage message) {
        // iOS should not be sending binary — ignore but log
        log.debug("Live TTS WS: Unexpected binary from iOS client session {}", clientSession.getId());
    }

    @Override
    public void afterConnectionClosed(WebSocketSession clientSession, CloseStatus status) {
        log.info("Live TTS WS: Client disconnected: sessionId={}, status={}", clientSession.getId(), status);
        closeUpstream(clientSession.getId());
    }

    @Override
    public void handleTransportError(WebSocketSession clientSession, Throwable exception) {
        log.error("Live TTS WS: Transport error for session {}", clientSession.getId(), exception);
        closeUpstream(clientSession.getId());
    }

    // --- Internal helpers ---

    /**
     * Opens an ElevenLabs streaming TTS WebSocket for the given client session.
     * Sends the BOS (beginning-of-stream) initialization message with voice settings.
     * Receives binary MP3 audio chunks and forwards them back to the iOS client.
     */
    private void openUpstreamSession(WebSocketSession clientSession, String voiceId) {
        String sessionId = clientSession.getId();
        WebSocketSession existing = upstreamSessions.get(sessionId);
        if (existing != null && existing.isOpen()) {
            return;
        }
        AtomicBoolean connecting = upstreamConnecting.computeIfAbsent(sessionId, k -> new AtomicBoolean(false));
        if (!connecting.compareAndSet(false, true)) {
            return;
        }

        String elUrl = String.format(EL_STREAM_BASE, voiceId);
        AtomicBoolean ready = upstreamReady.computeIfAbsent(sessionId, k -> new AtomicBoolean(false));

        // Upstream handler: ElevenLabs → iOS client
        TextWebSocketHandler upstreamHandler = new TextWebSocketHandler() {
            @Override
            public void afterConnectionEstablished(WebSocketSession upstream) throws Exception {
                log.info("Live TTS WS: ElevenLabs upstream connected for clientSession={}", sessionId);
                upstreamSessions.put(sessionId, upstream);
                connecting.set(false);
                ready.set(true);

                // Send BOS (beginning of stream) message with voice settings
                Map<String, Object> bos = new LinkedHashMap<>();
                bos.put("text", " ");
                bos.put("voice_settings", Map.of(
                        "stability", 0.5,
                        "similarity_boost", 0.75,
                        "use_speaker_boost", true
                ));
                bos.put("xi_api_key", elevenLabsApiKey);
                bos.put("try_trigger_generation", true);
                upstream.sendMessage(new TextMessage(objectMapper.writeValueAsString(bos)));

                // Flush any text frames received while upstream handshake was in flight
                Queue<String> queue = pendingTextQueues.get(sessionId);
                if (queue != null) {
                    String queuedPayload;
                    while ((queuedPayload = queue.poll()) != null) {
                        upstream.sendMessage(new TextMessage(queuedPayload));
                    }
                }
            }

            @Override
            protected void handleTextMessage(WebSocketSession upstream, TextMessage message) {
                // ElevenLabs may send JSON metadata (not audio); parse and ignore or forward
                log.debug("Live TTS WS: ElevenLabs upstream text frame: {}", message.getPayload());
            }

            @Override
            protected void handleBinaryMessage(WebSocketSession upstream, BinaryMessage message) {
                // Forward binary MP3 audio chunk to iOS client
                if (clientSession.isOpen()) {
                    try {
                        clientSession.sendMessage(message);
                        log.debug("Live TTS WS: Forwarded {} audio bytes to iOS client session {}",
                                message.getPayloadLength(), sessionId);
                    } catch (IOException e) {
                        log.error("Live TTS WS: Failed to forward audio to iOS client session {}",
                                sessionId, e);
                    }
                }
            }

            @Override
            public void afterConnectionClosed(WebSocketSession upstream, CloseStatus status) {
                log.info("Live TTS WS: ElevenLabs upstream closed: clientSession={}, status={}",
                        sessionId, status);
                upstreamSessions.remove(sessionId);
                connecting.set(false);
                ready.set(false);

                // Signal EOS to iOS client if still open
                if (clientSession.isOpen()) {
                    try {
                        clientSession.sendMessage(new TextMessage("{\"type\":\"audio_end\"}"));
                    } catch (IOException ignored) {}
                }
            }

            @Override
            public void handleTransportError(WebSocketSession upstream, Throwable exception) {
                log.error("Live TTS WS: ElevenLabs upstream transport error for clientSession={}",
                        sessionId, exception);
                upstreamSessions.remove(sessionId);
                connecting.set(false);
                ready.set(false);
            }
        };

        try {
            WebSocketHttpHeaders elHeaders = new WebSocketHttpHeaders();
            // API key passed in BOS message — no header auth needed for streaming endpoint
            executeUpstreamConnect(upstreamHandler, elHeaders, URI.create(elUrl));
            log.info("Live TTS WS: Connecting to ElevenLabs upstream: voiceId={}, sessionId={}", voiceId, sessionId);
        } catch (Exception e) {
            connecting.set(false);
            log.error("Live TTS WS: Failed to connect to ElevenLabs upstream for session {}", sessionId, e);
            try {
                clientSession.close(new CloseStatus(1011, "Failed to connect to TTS upstream"));
            } catch (IOException ignored) {}
        }
    }

    protected void executeUpstreamConnect(TextWebSocketHandler upstreamHandler, WebSocketHttpHeaders headers, URI uri) {
        new StandardWebSocketClient().execute(upstreamHandler, headers, uri);
    }

    private void closeUpstream(String clientSessionId) {
        WebSocketSession upstream = upstreamSessions.remove(clientSessionId);
        upstreamReady.remove(clientSessionId);
        upstreamConnecting.remove(clientSessionId);
        pendingTextQueues.remove(clientSessionId);
        if (upstream != null && upstream.isOpen()) {
            try {
                // Send EOS flush signal before closing
                upstream.sendMessage(new TextMessage("{\"text\":\"\"}"));
                upstream.close(CloseStatus.NORMAL);
            } catch (IOException e) {
                log.warn("Live TTS WS: Error closing ElevenLabs upstream for clientSession={}", clientSessionId);
            }
        }
    }
}
