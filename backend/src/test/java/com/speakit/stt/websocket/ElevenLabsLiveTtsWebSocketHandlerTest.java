package com.speakit.stt.websocket;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.speakit.billing.entity.PlanType;
import com.speakit.security.JwtService;
import com.speakit.user.entity.User;
import com.speakit.user.repository.UserRepository;
import com.speakit.parameter.service.SystemParameterService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.*;
import org.springframework.web.socket.*;

import java.net.URI;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

import static org.mockito.Mockito.*;

/**
 * Unit tests for ElevenLabsLiveTtsWebSocketHandler.
 * Verifies plan gating, JWT validation, and voiceId validation.
 */
class ElevenLabsLiveTtsWebSocketHandlerTest {

    @InjectMocks
    private ElevenLabsLiveTtsWebSocketHandler handler;

    @Mock
    private JwtService jwtService;

    @Mock
    private UserRepository userRepository;

    @Mock
    private ObjectMapper objectMapper;

    @Mock
    private SystemParameterService systemParameterService;

    @Mock
    private WebSocketSession session;

    @BeforeEach
    void setUp() {
        MockitoAnnotations.openMocks(this);
        // Provide a safe map for session attributes
        Map<String, Object> attributes = new HashMap<>();
        when(session.getAttributes()).thenReturn(attributes);
        when(session.getId()).thenReturn("test-session-live-tts");
        // Default feature flag to enabled so other tests test their specific logic
        when(systemParameterService.isVoiceBridgeEnabled()).thenReturn(true);
    }

    @Test
    void rejectConnection_whenNoToken() throws Exception {
        when(session.getUri()).thenReturn(URI.create("ws://localhost/ws/live-tts?voiceId=abc123"));

        handler.afterConnectionEstablished(session);

        verify(session).close(argThat(cs -> cs.getCode() == 4001));
    }

    @Test
    void rejectConnection_whenInvalidToken() throws Exception {
        when(session.getUri()).thenReturn(URI.create("ws://localhost/ws/live-tts?token=bad&voiceId=abc123"));
        when(jwtService.extractUsername("bad")).thenThrow(new RuntimeException("Invalid JWT"));

        handler.afterConnectionEstablished(session);

        verify(session).close(argThat(cs -> cs.getCode() == 4001));
    }

    @Test
    void rejectConnection_whenUserIsFreePlan() throws Exception {
        when(session.getUri()).thenReturn(URI.create("ws://localhost/ws/live-tts?token=valid&voiceId=abc123"));
        when(jwtService.extractUsername("valid")).thenReturn("freeuser");
        when(jwtService.extractSessionVersion("valid")).thenReturn(1L);

        User freeUser = mock(User.class);
        when(freeUser.getPlanType()).thenReturn(PlanType.FREE);
        when(freeUser.isActive()).thenReturn(true);
        when(freeUser.getSessionVersion()).thenReturn(1L);
        when(userRepository.findByUsername("freeuser")).thenReturn(Optional.of(freeUser));

        handler.afterConnectionEstablished(session);

        // Should close with 4003 (plan gate)
        verify(session).close(argThat(cs -> cs.getCode() == 4003));
    }

    @Test
    void rejectConnection_whenUserIsProPlan_notPlusOrAbove() throws Exception {
        when(session.getUri()).thenReturn(URI.create("ws://localhost/ws/live-tts?token=valid&voiceId=abc123"));
        when(jwtService.extractUsername("valid")).thenReturn("prouser");
        when(jwtService.extractSessionVersion("valid")).thenReturn(1L);

        User proUser = mock(User.class);
        when(proUser.getPlanType()).thenReturn(PlanType.PRO);
        when(proUser.isActive()).thenReturn(true);
        when(proUser.getSessionVersion()).thenReturn(1L);
        when(userRepository.findByUsername("prouser")).thenReturn(Optional.of(proUser));

        handler.afterConnectionEstablished(session);

        // PRO is rank 1, PRO_PLUS is rank 2 — should be gated
        verify(session).close(argThat(cs -> cs.getCode() == 4003));
    }

    @Test
    void rejectConnection_whenVoiceIdMissing() throws Exception {
        when(session.getUri()).thenReturn(URI.create("ws://localhost/ws/live-tts?token=valid"));
        when(jwtService.extractUsername("valid")).thenReturn("ppuser");
        when(jwtService.extractSessionVersion("valid")).thenReturn(1L);

        User ppUser = mock(User.class);
        when(ppUser.getPlanType()).thenReturn(PlanType.PRO_PLUS);
        when(ppUser.isActive()).thenReturn(true);
        when(ppUser.getSessionVersion()).thenReturn(1L);
        when(ppUser.getUsername()).thenReturn("ppuser");
        when(userRepository.findByUsername("ppuser")).thenReturn(Optional.of(ppUser));

        handler.afterConnectionEstablished(session);

        // Missing voiceId → close 4004
        verify(session).close(argThat(cs -> cs.getCode() == 4004));
    }

    @Test
    void rejectConnection_whenApiKeyNotConfigured() throws Exception {
        when(session.getUri()).thenReturn(URI.create("ws://localhost/ws/live-tts?token=valid&voiceId=abc123"));
        when(jwtService.extractUsername("valid")).thenReturn("ppuser");
        when(jwtService.extractSessionVersion("valid")).thenReturn(1L);

        User ppUser = mock(User.class);
        when(ppUser.getPlanType()).thenReturn(PlanType.PRO_PLUS);
        when(ppUser.isActive()).thenReturn(true);
        when(ppUser.getSessionVersion()).thenReturn(1L);
        when(ppUser.getUsername()).thenReturn("ppuser");
        when(userRepository.findByUsername("ppuser")).thenReturn(Optional.of(ppUser));

        // apiKey is blank by default (not injected in test) → should close 1011
        handler.afterConnectionEstablished(session);

        verify(session).close(argThat(cs -> cs.getCode() == 1011));
    }

    @Test
    void rejectConnection_whenVoiceBridgeFeatureDisabled() throws Exception {
        when(session.getUri()).thenReturn(URI.create("ws://localhost/ws/live-tts?token=valid&voiceId=abc123"));
        when(jwtService.extractUsername("valid")).thenReturn("ppuser");
        when(systemParameterService.isVoiceBridgeEnabled()).thenReturn(false);

        handler.afterConnectionEstablished(session);

        // Feature flag disabled → close 4003 with disabled reason
        verify(session).close(argThat(cs -> cs.getCode() == 4003 && "Voice Bridge feature is currently disabled".equals(cs.getReason())));
    }

    @Test
    void rejectConnection_whenTokenSessionVersionRevoked() throws Exception {
        when(session.getUri()).thenReturn(URI.create("ws://localhost/ws/live-tts?token=revoked&voiceId=abc123"));
        when(jwtService.extractUsername("revoked")).thenReturn("ppuser");
        lenient().when(jwtService.extractSessionVersion("revoked")).thenReturn(1L);

        User ppUser = mock(User.class);
        lenient().when(ppUser.getPlanType()).thenReturn(PlanType.PRO_PLUS);
        lenient().when(ppUser.getId()).thenReturn(3L);
        lenient().when(ppUser.isActive()).thenReturn(true);
        lenient().when(ppUser.getSessionVersion()).thenReturn(2L);
        lenient().when(userRepository.findByUsername("ppuser")).thenReturn(Optional.of(ppUser));

        handler.afterConnectionEstablished(session);

        verify(session).close(argThat(cs -> cs.getCode() == 4001));
    }

    @Test
    void rejectConnection_whenUserDeactivated() throws Exception {
        when(session.getUri()).thenReturn(URI.create("ws://localhost/ws/live-tts?token=valid&voiceId=abc123"));
        when(jwtService.extractUsername("valid")).thenReturn("ppuser");
        lenient().when(jwtService.extractSessionVersion("valid")).thenReturn(1L);

        User inactiveUser = mock(User.class);
        lenient().when(inactiveUser.getPlanType()).thenReturn(PlanType.PRO_PLUS);
        lenient().when(inactiveUser.getId()).thenReturn(3L);
        lenient().when(inactiveUser.isActive()).thenReturn(false);
        lenient().when(inactiveUser.getSessionVersion()).thenReturn(1L);
        lenient().when(userRepository.findByUsername("ppuser")).thenReturn(Optional.of(inactiveUser));

        handler.afterConnectionEstablished(session);

        verify(session).close(argThat(cs -> cs.getCode() == 4001 || cs.getCode() == 4003));
    }

    @Test
    @SuppressWarnings("unchecked")
    void handleTextMessage_billsCharactersAndRejectsWhenQuotaExhausted() throws Exception {
        ObjectMapper realMapper = new ObjectMapper();
        ElevenLabsLiveTtsWebSocketHandler liveHandler = new ElevenLabsLiveTtsWebSocketHandler(
                jwtService, userRepository, realMapper, systemParameterService);

        com.speakit.parameter.service.SystemParameterService paramSvc = mock(com.speakit.parameter.service.SystemParameterService.class);
        when(paramSvc.getPlanFeatureParameter("MONTHLY_PRO_PLUS_CHARACTERS", "10000")).thenReturn("15");
        com.speakit.billing.service.SubscriptionService subSvc = new com.speakit.billing.service.SubscriptionService(
                paramSvc, mock(com.speakit.tts.repository.TtsHistoryRepository.class));
        org.springframework.test.util.ReflectionTestUtils.setField(liveHandler, "subscriptionService", subSvc);

        WebSocketSession upstream = mock(WebSocketSession.class);
        when(upstream.isOpen()).thenReturn(true);

        Map<String, Object> attrs = new HashMap<>();
        attrs.put("userId", 3L);
        attrs.put("username", "ppuser");
        attrs.put("voiceId", "abc123");
        attrs.put("planType", PlanType.PRO_PLUS);
        attrs.put("subscriptionStatus", com.speakit.billing.entity.SubscriptionStatus.ACTIVE);
        when(session.getAttributes()).thenReturn(attrs);
        when(session.isOpen()).thenReturn(true);

        Map<String, WebSocketSession> upstreams = (Map<String, WebSocketSession>)
                org.springframework.test.util.ReflectionTestUtils.getField(liveHandler, "upstreamSessions");
        upstreams.put("test-session-live-tts", upstream);

        when(userRepository.tryConsumeTtsChars(eq(3L), eq(11L), eq(15L), any(java.time.LocalDate.class)))
                .thenReturn(1);
        when(userRepository.tryConsumeTtsChars(eq(3L), eq(8L), eq(15L), any(java.time.LocalDate.class)))
                .thenReturn(0);

        // 1. First frame ("Hello world" = 11 chars) fits in 15-char limit -> billed atomically & forwarded
        liveHandler.handleTextMessage(session, new TextMessage("{\"text\":\"Hello world\",\"try_trigger_generation\":true}"));
        verify(userRepository).tryConsumeTtsChars(eq(3L), eq(11L), eq(15L), any(java.time.LocalDate.class));
        verify(userRepository, never()).incrementTtsCharsUsed(any(), anyLong(), any());
        verify(upstream, times(1)).sendMessage(any(TextMessage.class));

        // 2. Second frame ("Too much" = 8 chars; 11+8=19 > 15) -> rejected atomically & NOT forwarded
        liveHandler.handleTextMessage(session, new TextMessage("{\"text\":\"Too much\",\"try_trigger_generation\":true}"));
        verify(upstream, never()).sendMessage(argThat(msg -> ((TextMessage) msg).getPayload().contains("Too much")));
        verify(session).close(argThat(cs -> cs.getCode() == 4003));
    }

    @Test
    void incrementTtsCharsUsedQuery_guardsNullUsageMonth() throws Exception {
        java.lang.reflect.Method method = UserRepository.class.getMethod(
                "incrementTtsCharsUsed", Long.class, long.class, java.time.LocalDate.class);
        org.springframework.data.jpa.repository.Query query =
                method.getAnnotation(org.springframework.data.jpa.repository.Query.class);
        org.junit.jupiter.api.Assertions.assertNotNull(query);
        String sql = query.value();
        int first = sql.indexOf("u.usageMonth IS NULL OR u.usageMonth < :currentMonth");
        int second = first >= 0 ? sql.indexOf("u.usageMonth IS NULL OR u.usageMonth < :currentMonth", first + 1) : -1;
        org.junit.jupiter.api.Assertions.assertTrue(first >= 0 && second > first,
                "Both CASE blocks in incrementTtsCharsUsed must guard u.usageMonth IS NULL OR u.usageMonth < :currentMonth");
    }

    @Test
    @SuppressWarnings("unchecked")
    void handleTextMessage_concurrentSocketsShareAtomicQuota_rejectsOverspend() throws Exception {
        ObjectMapper realMapper = new ObjectMapper();
        ElevenLabsLiveTtsWebSocketHandler liveHandler = new ElevenLabsLiveTtsWebSocketHandler(
                jwtService, userRepository, realMapper, systemParameterService);

        com.speakit.parameter.service.SystemParameterService paramSvc = mock(com.speakit.parameter.service.SystemParameterService.class);
        when(paramSvc.getPlanFeatureParameter("MONTHLY_PRO_PLUS_CHARACTERS", "10000")).thenReturn("15");
        com.speakit.billing.service.SubscriptionService subSvc = new com.speakit.billing.service.SubscriptionService(
                paramSvc, mock(com.speakit.tts.repository.TtsHistoryRepository.class));
        org.springframework.test.util.ReflectionTestUtils.setField(liveHandler, "subscriptionService", subSvc);

        WebSocketSession sessionA = mock(WebSocketSession.class);
        WebSocketSession sessionB = mock(WebSocketSession.class);
        WebSocketSession upstreamA = mock(WebSocketSession.class);
        WebSocketSession upstreamB = mock(WebSocketSession.class);
        when(upstreamA.isOpen()).thenReturn(true);
        when(upstreamB.isOpen()).thenReturn(true);

        Map<String, Object> attrs = new HashMap<>();
        attrs.put("userId", 3L);
        attrs.put("username", "ppuser");
        attrs.put("voiceId", "abc123");
        attrs.put("planType", PlanType.PRO_PLUS);
        attrs.put("subscriptionStatus", com.speakit.billing.entity.SubscriptionStatus.ACTIVE);
        when(sessionA.getId()).thenReturn("s-a");
        when(sessionB.getId()).thenReturn("s-b");
        when(sessionA.getAttributes()).thenReturn(attrs);
        when(sessionB.getAttributes()).thenReturn(attrs);
        when(sessionA.isOpen()).thenReturn(true);
        when(sessionB.isOpen()).thenReturn(true);

        Map<String, WebSocketSession> upstreams = (Map<String, WebSocketSession>)
                org.springframework.test.util.ReflectionTestUtils.getField(liveHandler, "upstreamSessions");
        upstreams.put("s-a", upstreamA);
        upstreams.put("s-b", upstreamB);

        java.util.concurrent.atomic.AtomicLong dbUsed = new java.util.concurrent.atomic.AtomicLong(0);
        when(userRepository.tryConsumeTtsChars(eq(3L), anyLong(), eq(15L), any(java.time.LocalDate.class)))
                .thenAnswer(inv -> {
                    long req = inv.getArgument(1);
                    while (true) {
                        long cur = dbUsed.get();
                        if (cur + req > 15L) {
                            return 0;
                        }
                        if (dbUsed.compareAndSet(cur, cur + req)) {
                            return 1;
                        }
                    }
                });

        liveHandler.handleTextMessage(sessionA, new TextMessage("{\"text\":\"Ten chars!\"}"));
        liveHandler.handleTextMessage(sessionB, new TextMessage("{\"text\":\"Ten chars!\"}"));

        org.junit.jupiter.api.Assertions.assertEquals(10L, dbUsed.get());
        verify(upstreamA, times(1)).sendMessage(any(TextMessage.class));
        verify(upstreamB, never()).sendMessage(argThat(msg -> ((TextMessage) msg).getPayload().contains("Ten chars!")));
        verify(sessionB).close(argThat(cs -> cs.getCode() == 4003));
    }

    @Test
    void handleTextMessage_duringUpstreamHandshake_doesNotOpenDuplicateConnectionOrDropFrame() throws Exception {
        ObjectMapper realMapper = new ObjectMapper();
        java.util.List<org.springframework.web.socket.handler.TextWebSocketHandler> capturedHandlers = new java.util.ArrayList<>();
        ElevenLabsLiveTtsWebSocketHandler liveHandler = new ElevenLabsLiveTtsWebSocketHandler(
                jwtService, userRepository, realMapper, systemParameterService) {
            @Override
            protected void executeUpstreamConnect(
                    org.springframework.web.socket.handler.TextWebSocketHandler upstreamHandler,
                    org.springframework.web.socket.WebSocketHttpHeaders headers,
                    URI uri) {
                capturedHandlers.add(upstreamHandler);
            }
        };
        org.springframework.test.util.ReflectionTestUtils.setField(liveHandler, "elevenLabsApiKey", "el_test_key");

        when(session.getUri()).thenReturn(URI.create("ws://localhost/ws/live-tts?token=valid&voiceId=abc123"));
        when(jwtService.extractUsername("valid")).thenReturn("ppuser");
        when(jwtService.extractSessionVersion("valid")).thenReturn(1L);

        User ppUser = mock(User.class);
        when(ppUser.getPlanType()).thenReturn(PlanType.PRO_PLUS);
        when(ppUser.getId()).thenReturn(3L);
        when(ppUser.isActive()).thenReturn(true);
        when(ppUser.getSessionVersion()).thenReturn(1L);
        when(ppUser.getUsername()).thenReturn("ppuser");
        when(userRepository.findByUsername("ppuser")).thenReturn(Optional.of(ppUser));

        liveHandler.afterConnectionEstablished(session);
        org.junit.jupiter.api.Assertions.assertEquals(1, capturedHandlers.size(), "Initial connect opens 1 upstream");

        // Send 2 frames before upstream handshake completes
        liveHandler.handleTextMessage(session, new TextMessage("{\"text\":\"First turn\"}"));
        liveHandler.handleTextMessage(session, new TextMessage("{\"text\":\"Second turn\"}"));

        org.junit.jupiter.api.Assertions.assertEquals(1, capturedHandlers.size(),
                "Must not open duplicate upstream connection while handshake is in flight");

        // Complete upstream handshake and verify BOS + both queued frames flush in order
        WebSocketSession upstream = mock(WebSocketSession.class);
        when(upstream.isOpen()).thenReturn(true);
        capturedHandlers.get(0).afterConnectionEstablished(upstream);

        InOrder order = inOrder(upstream);
        order.verify(upstream).sendMessage(argThat(msg -> ((TextMessage) msg).getPayload().contains("xi_api_key")));
        order.verify(upstream).sendMessage(argThat(msg -> ((TextMessage) msg).getPayload().contains("First turn")));
        order.verify(upstream).sendMessage(argThat(msg -> ((TextMessage) msg).getPayload().contains("Second turn")));
    }
}
