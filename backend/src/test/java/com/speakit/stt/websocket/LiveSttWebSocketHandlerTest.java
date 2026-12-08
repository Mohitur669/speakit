package com.speakit.stt.websocket;

import com.speakit.security.JwtService;
import com.speakit.tts.service.WSTicketService;
import com.speakit.user.entity.User;
import com.speakit.user.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;

import java.net.URI;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class LiveSttWebSocketHandlerTest {

    @Mock
    private WSTicketService wsTicketService;

    @Mock
    private JwtService jwtService;

    @Mock
    private UserRepository userRepository;

    @Mock
    private WebSocketSession session;

    @InjectMocks
    private LiveSttWebSocketHandler handler;

    @BeforeEach
    void setUp() {
        lenient().when(session.getId()).thenReturn("test-session-123");
    }

    @Test
    void afterConnectionEstablished_NoAuthParam_ClosesWithNotAcceptable() throws Exception {
        when(session.getUri()).thenReturn(URI.create("wss://localhost:8443/ws/live-stt"));

        handler.afterConnectionEstablished(session);

        verify(session).close(argThat(status -> status.getCode() == CloseStatus.NOT_ACCEPTABLE.getCode()));
    }

    @Test
    void afterConnectionEstablished_ValidToken_AuthenticatesAndSendsReady() throws Exception {
        when(session.getUri()).thenReturn(URI.create("wss://localhost:8443/ws/live-stt?token=valid-jwt-token"));
        when(jwtService.extractUsername("valid-jwt-token")).thenReturn("alice");
        when(jwtService.extractSessionVersion("valid-jwt-token")).thenReturn(1L);

        User mockUser = new User();
        mockUser.setUsername("alice");
        mockUser.setActive(true);
        mockUser.setPlanType(com.speakit.billing.entity.PlanType.PRO);
        when(userRepository.findByUsername("alice")).thenReturn(Optional.of(mockUser));

        handler.afterConnectionEstablished(session);

        verify(session).sendMessage(any(TextMessage.class));
        verify(session, never()).close(any(CloseStatus.class));
    }

    @Test
    void afterConnectionEstablished_FreeUser_ClosesWithPolicyViolation() throws Exception {
        when(session.getUri()).thenReturn(URI.create("wss://localhost:8443/ws/live-stt?token=valid-jwt-token"));
        when(jwtService.extractUsername("valid-jwt-token")).thenReturn("free_user");
        when(jwtService.extractSessionVersion("valid-jwt-token")).thenReturn(1L);

        User freeUser = new User();
        freeUser.setUsername("free_user");
        freeUser.setActive(true);
        freeUser.setPlanType(com.speakit.billing.entity.PlanType.FREE);
        when(userRepository.findByUsername("free_user")).thenReturn(Optional.of(freeUser));

        handler.afterConnectionEstablished(session);

        verify(session).close(argThat(status -> status.getCode() == CloseStatus.POLICY_VIOLATION.getCode()));
    }

    @Test
    void afterConnectionEstablished_InactiveUser_ClosesWithPolicyViolation() throws Exception {
        when(session.getUri()).thenReturn(URI.create("wss://localhost:8443/ws/live-stt?token=valid-jwt-token"));
        when(jwtService.extractUsername("valid-jwt-token")).thenReturn("inactive_user");
        lenient().when(jwtService.extractSessionVersion("valid-jwt-token")).thenReturn(1L);

        User inactiveUser = new User();
        inactiveUser.setUsername("inactive_user");
        inactiveUser.setActive(false);
        when(userRepository.findByUsername("inactive_user")).thenReturn(Optional.of(inactiveUser));

        handler.afterConnectionEstablished(session);

        verify(session).close(argThat(status -> status.getCode() == CloseStatus.POLICY_VIOLATION.getCode()));
    }

    @Test
    void afterConnectionClosed_CleansUpSession() throws Exception {
        when(session.getUri()).thenReturn(URI.create("wss://localhost:8443/ws/live-stt?token=valid-jwt-token"));
        when(jwtService.extractUsername("valid-jwt-token")).thenReturn("alice");
        when(jwtService.extractSessionVersion("valid-jwt-token")).thenReturn(1L);

        User mockUser = new User();
        mockUser.setUsername("alice");
        mockUser.setActive(true);
        mockUser.setPlanType(com.speakit.billing.entity.PlanType.PRO);
        when(userRepository.findByUsername("alice")).thenReturn(Optional.of(mockUser));

        handler.afterConnectionEstablished(session);
        handler.afterConnectionClosed(session, CloseStatus.NORMAL);

        // After close, handleTextMessage should not attempt processing for the session
        handler.handleTextMessage(session, new TextMessage("{\"mode\":\"transcribe\"}"));
    }

    @Test
    void afterConnectionEstablished_ExpiredPaidUser_ClosesWithPolicyViolation() throws Exception {
        com.speakit.parameter.service.SystemParameterService paramService = mock(com.speakit.parameter.service.SystemParameterService.class);
        com.speakit.tts.repository.TtsHistoryRepository historyRepo = mock(com.speakit.tts.repository.TtsHistoryRepository.class);
        com.speakit.billing.service.SubscriptionService subService = new com.speakit.billing.service.SubscriptionService(paramService, historyRepo);
        org.springframework.test.util.ReflectionTestUtils.setField(handler, "subscriptionService", subService);

        when(session.getUri()).thenReturn(URI.create("wss://localhost:8443/ws/live-stt?token=valid-jwt-token"));
        when(jwtService.extractUsername("valid-jwt-token")).thenReturn("expired_pro");
        when(jwtService.extractSessionVersion("valid-jwt-token")).thenReturn(1L);

        User expiredUser = new User();
        expiredUser.setUsername("expired_pro");
        expiredUser.setActive(true);
        expiredUser.setPlanType(com.speakit.billing.entity.PlanType.PRO_PLUS);
        expiredUser.setSubscriptionStatus(com.speakit.billing.entity.SubscriptionStatus.ACTIVE);
        expiredUser.setPlanExpiry(java.time.LocalDateTime.now().minusDays(1));
        when(userRepository.findByUsername("expired_pro")).thenReturn(Optional.of(expiredUser));

        handler.afterConnectionEstablished(session);

        verify(session).close(argThat(status -> status.getCode() == CloseStatus.POLICY_VIOLATION.getCode()));
        verify(session, never()).sendMessage(any());
    }

    @Test
    void afterConnectionEstablished_RevokedToken_ClosesWithNotAcceptable() throws Exception {
        when(session.getUri()).thenReturn(URI.create("wss://localhost:8443/ws/live-stt?token=revoked-jwt"));
        when(jwtService.extractUsername("revoked-jwt")).thenReturn("alice");
        lenient().when(jwtService.extractSessionVersion("revoked-jwt")).thenReturn(1L);

        User alice = new User();
        alice.setUsername("alice");
        alice.setActive(true);
        alice.setSessionVersion(2L);
        alice.setPlanType(com.speakit.billing.entity.PlanType.PRO);
        lenient().when(userRepository.findByUsername("alice")).thenReturn(Optional.of(alice));

        handler.afterConnectionEstablished(session);

        verify(session).close(argThat(status -> status.getCode() == CloseStatus.NOT_ACCEPTABLE.getCode()));
        verify(session, never()).sendMessage(any());
    }

    @Test
    void processUpstreamTextMessage_deductsQuotaPerFinalChunkAndClosesOnExhaustion() throws Exception {
        com.speakit.parameter.service.SystemParameterService paramService = mock(com.speakit.parameter.service.SystemParameterService.class);
        when(paramService.getPlanFeatureParameter(anyString(), anyString())).thenAnswer(inv -> inv.getArgument(1));
        com.speakit.billing.service.SubscriptionService subService =
                new com.speakit.billing.service.SubscriptionService(paramService, mock(com.speakit.tts.repository.TtsHistoryRepository.class));
        org.springframework.test.util.ReflectionTestUtils.setField(handler, "subscriptionService", subService);

        when(session.getUri()).thenReturn(URI.create("wss://localhost:8443/ws/live-stt?token=valid-jwt-token"));
        when(session.isOpen()).thenReturn(true);
        when(jwtService.extractUsername("valid-jwt-token")).thenReturn("pro_user");
        when(jwtService.extractSessionVersion("valid-jwt-token")).thenReturn(1L);

        User proUser = new User();
        proUser.setId(77L);
        proUser.setUsername("pro_user");
        proUser.setActive(true);
        proUser.setSessionVersion(1L);
        proUser.setPlanType(com.speakit.billing.entity.PlanType.PRO);
        when(userRepository.findByUsername("pro_user")).thenReturn(Optional.of(proUser));

        // 1st final chunk fits; 2nd final chunk exhausts quota
        when(userRepository.tryConsumeSttChars(eq(77L), eq(5L), eq(5000L), any(java.time.LocalDate.class)))
                .thenReturn(1)
                .thenReturn(0);

        handler.afterConnectionEstablished(session);
        var ctx = handler.getSessionContext("test-session-123");

        handler.processUpstreamTextMessage(ctx, new TextMessage("{\"type\":\"transcript.final\",\"text\":\"Hello\"}"));
        verify(userRepository, times(1)).tryConsumeSttChars(eq(77L), eq(5L), eq(5000L), any(java.time.LocalDate.class));
        verify(session, never()).close(any());

        handler.processUpstreamTextMessage(ctx, new TextMessage("{\"type\":\"transcript.final\",\"text\":\"World\"}"));
        verify(session).close(argThat(status -> status.getCode() == CloseStatus.POLICY_VIOLATION.getCode()));
    }

    @Test
    void handleBinaryMessage_slicedByteBufferWithNonZeroArrayOffset_copiesOnlyRemainingBytes() throws Exception {
        when(session.getUri()).thenReturn(URI.create("wss://localhost:8443/ws/live-stt?token=valid-jwt-token"));
        when(jwtService.extractUsername("valid-jwt-token")).thenReturn("alice");
        when(jwtService.extractSessionVersion("valid-jwt-token")).thenReturn(1L);

        User alice = new User();
        alice.setUsername("alice");
        alice.setActive(true);
        alice.setPlanType(com.speakit.billing.entity.PlanType.PRO);
        when(userRepository.findByUsername("alice")).thenReturn(Optional.of(alice));

        handler.afterConnectionEstablished(session);

        WebSocketSession upstream = mock(WebSocketSession.class);
        when(upstream.isOpen()).thenReturn(true);
        var ctx = handler.getSessionContext("test-session-123");
        org.springframework.test.util.ReflectionTestUtils.setField(ctx, "upstreamSession", upstream);

        byte[] backing = new byte[]{9, 9, 1, 2, 3, 9};
        java.nio.ByteBuffer sliced = java.nio.ByteBuffer.wrap(backing, 2, 3).slice();

        handler.handleBinaryMessage(session, new org.springframework.web.socket.BinaryMessage(sliced));

        String expectedB64 = java.util.Base64.getEncoder().encodeToString(new byte[]{1, 2, 3});
        verify(upstream).sendMessage(argThat(msg ->
                msg instanceof TextMessage tm && tm.getPayload().contains("\"" + expectedB64 + "\"")));
    }

    @Test
    void handleTextMessage_malformedJsonWithQuotes_serializesValidJsonErrorWithoutRawExceptionLeak() throws Exception {
        when(session.getUri()).thenReturn(URI.create("wss://localhost:8443/ws/live-stt?token=valid-jwt-token"));
        when(jwtService.extractUsername("valid-jwt-token")).thenReturn("alice");
        when(jwtService.extractSessionVersion("valid-jwt-token")).thenReturn(1L);

        User alice = new User();
        alice.setUsername("alice");
        alice.setActive(true);
        alice.setPlanType(com.speakit.billing.entity.PlanType.PRO);
        when(userRepository.findByUsername("alice")).thenReturn(Optional.of(alice));

        handler.afterConnectionEstablished(session);
        clearInvocations(session);
        handler.handleTextMessage(session, new TextMessage("{bad\"json\"token"));

        var captor = org.mockito.ArgumentCaptor.forClass(org.springframework.web.socket.WebSocketMessage.class);
        verify(session).sendMessage(captor.capture());
        String sentPayload = ((TextMessage) captor.getValue()).getPayload();
        var parsed = new com.fasterxml.jackson.databind.ObjectMapper().readTree(sentPayload);
        org.junit.jupiter.api.Assertions.assertEquals("error", parsed.get("type").asText());
        org.junit.jupiter.api.Assertions.assertFalse(parsed.get("message").asText().contains("Unexpected character"),
                "Client WebSocket error must not expose raw Jackson parser internals: " + sentPayload);
    }
}
