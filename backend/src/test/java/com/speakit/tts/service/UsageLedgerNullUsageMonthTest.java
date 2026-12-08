package com.speakit.tts.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.speakit.auth.dto.AuthResponse;
import com.speakit.auth.repository.OtpVerificationRepository;
import com.speakit.auth.repository.PendingRegistrationRepository;
import com.speakit.auth.service.AuthService;
import com.speakit.billing.entity.PlanType;
import com.speakit.billing.entity.SubscriptionStatus;
import com.speakit.billing.repository.PaymentRepository;
import com.speakit.billing.repository.SubscriptionRepository;
import com.speakit.billing.service.SubscriptionService;
import com.speakit.config.WebSocketConfig;
import com.speakit.notification.repository.LogBackupAuditRepository;
import com.speakit.notification.service.DiscordService;
import com.speakit.notification.service.EmailService;
import com.speakit.notification.service.OtpEmailSender;
import com.speakit.parameter.service.SystemParameterService;
import com.speakit.security.JwtService;
import com.speakit.security.WebSocketAuthHelper;
import com.speakit.stt.controller.SttController;
import com.speakit.stt.dto.SpeechToTextResult;
import com.speakit.stt.repository.LiveSessionTurnRepository;
import com.speakit.stt.repository.SpeechToTextRequestRepository;
import com.speakit.stt.service.SttService;
import com.speakit.stt.service.TranscriptExportService;
import com.speakit.stt.service.TranslationService;
import com.speakit.stt.validator.AudioFileValidator;
import com.speakit.stt.websocket.ElevenLabsLiveTtsWebSocketHandler;
import com.speakit.stt.websocket.LiveSttWebSocketHandler;
import com.speakit.tts.repository.TtsHistoryRepository;
import com.speakit.user.entity.User;
import com.speakit.user.repository.UsageLedgerProjection;
import com.speakit.user.repository.UserAvatarHistoryRepository;
import com.speakit.user.repository.UserRepository;
import com.speakit.user.service.AvatarStorageService;
import com.speakit.user.service.UserSessionCacheService;
import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;

import java.net.URI;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class UsageLedgerNullUsageMonthTest {

    private SubscriptionService realSubService(SystemParameterService paramService, TtsHistoryRepository ttsHistoryRepo) {
        when(paramService.getPlanFeatureParameter(anyString(), anyString())).thenAnswer(inv -> inv.getArgument(1));
        return new SubscriptionService(paramService, ttsHistoryRepo);
    }

    private UsageLedgerProjection nullMonthLedger(long ttsChars, long sttChars) {
        UsageLedgerProjection ledger = mock(UsageLedgerProjection.class);
        when(ledger.getUsageMonth()).thenReturn(null);
        lenient().when(ledger.getTtsChars()).thenReturn(ttsChars);
        lenient().when(ledger.getSttChars()).thenReturn(sttChars);
        return ledger;
    }

    @Test
    void ttsService_sumCharactersUsed_nullUsageMonthDoesNotThrowNpe() {
        UserRepository userRepo = mock(UserRepository.class);
        TtsHistoryRepository historyRepo = mock(TtsHistoryRepository.class);
        SubscriptionService subSvc = realSubService(mock(SystemParameterService.class), historyRepo);
        TtsService ttsService = new TtsService(subSvc, historyRepo, userRepo);

        UsageLedgerProjection ledger = nullMonthLedger(500L, 100L);
        when(userRepo.findUsageLedgerById(1L)).thenReturn(Optional.of(ledger));

        long total = assertDoesNotThrow(() -> ttsService.sumCharactersUsed(1L, LocalDateTime.now().withDayOfMonth(1)));
        assertEquals(0L, total);
    }

    @Test
    void authService_getUserProfile_nullUsageMonthDoesNotThrow() {
        UserRepository userRepo = mock(UserRepository.class);
        TtsHistoryRepository historyRepo = mock(TtsHistoryRepository.class);
        SpeechToTextRequestRepository sttRepo = mock(SpeechToTextRequestRepository.class);
        SubscriptionService subSvc = realSubService(mock(SystemParameterService.class), historyRepo);

        AuthService authService = new AuthService(
                userRepo, mock(PendingRegistrationRepository.class), mock(PasswordEncoder.class), mock(JwtService.class),
                mock(OtpVerificationRepository.class), mock(OtpEmailSender.class), mock(WSTicketService.class), mock(WebSocketConfig.class),
                historyRepo, sttRepo, subSvc, mock(AvatarStorageService.class), mock(UserAvatarHistoryRepository.class),
                mock(UserSessionCacheService.class), mock(LiveSessionTurnRepository.class), mock(SubscriptionRepository.class),
                mock(PaymentRepository.class), mock(LogBackupAuditRepository.class), mock(EmailService.class), mock(DiscordService.class)
        );
        User user = User.builder()
                .id(1L).username("alice").email("a@b.com").password("p").role("ROLE_USER")
                .planType(PlanType.FREE).subscriptionStatus(SubscriptionStatus.ACTIVE).sessionVersion(1L).build();
        when(userRepo.findByUsername("alice")).thenReturn(Optional.of(user));
        UsageLedgerProjection ledger = nullMonthLedger(99999L, 0L);
        when(userRepo.findUsageLedgerById(1L)).thenReturn(Optional.of(ledger));
        when(historyRepo.sumCharactersUsedSince(eq(1L), any())).thenReturn(0L);
        when(sttRepo.sumCharactersUsedSince(eq(1L), any())).thenReturn(0L);

        AuthResponse profile = assertDoesNotThrow(() -> authService.getUserProfile("alice"));
        assertEquals(0, profile.getCharactersUsed());
    }

    @Test
    void sttController_enforceMonthlyQuota_nullUsageMonthTreatsUsageAsZero() throws Exception {
        UserRepository userRepo = mock(UserRepository.class);
        SystemParameterService paramService = mock(SystemParameterService.class);
        when(paramService.isFeatureEnabled("STT_ENABLED", true)).thenReturn(true);
        SubscriptionService subSvc = realSubService(paramService, mock(TtsHistoryRepository.class));
        SttService sttService = mock(SttService.class);
        when(sttService.transcribe(any(), any(), any(), any(), any()))
                .thenReturn(SpeechToTextResult.builder().transcript("ok").provider("SARVAM").build());

        SttController controller = new SttController(
                sttService, subSvc, mock(AudioFileValidator.class), paramService, mock(TranslationService.class),
                userRepo, mock(SpeechToTextRequestRepository.class), mock(LiveSessionTurnRepository.class), mock(TranscriptExportService.class)
        );

        // High prior-month counters with null usageMonth must treat current month usage as 0 (not block)
        UsageLedgerProjection ledger = nullMonthLedger(99999L, 0L);
        when(userRepo.findUsageLedgerById(1L)).thenReturn(Optional.of(ledger));
        when(userRepo.tryConsumeSttChars(eq(1L), anyLong(), anyLong(), any(LocalDate.class))).thenReturn(1);

        HttpServletRequest req = mock(HttpServletRequest.class);
        when(req.getAttribute("userId")).thenReturn(1L);
        when(req.getAttribute("planType")).thenReturn(PlanType.PRO);
        when(req.getAttribute("subscriptionStatus")).thenReturn(SubscriptionStatus.ACTIVE);
        when(req.getAttribute("planExpiry")).thenReturn(LocalDateTime.now().plusDays(10));

        MockMultipartFile file = new MockMultipartFile("file", "clip.wav", "audio/wav", new byte[]{1, 2});
        var resp = assertDoesNotThrow(() -> controller.transcribe(file, "hi-IN", null, "transcribe", req));
        assertEquals(200, resp.getStatusCode().value());
    }

    @Test
    void liveSttWebSocketHandler_nullUsageMonthDoesNotThrowAndAllowsSession() throws Exception {
        UserRepository userRepo = mock(UserRepository.class);
        JwtService jwtService = mock(JwtService.class);
        SystemParameterService paramService = mock(SystemParameterService.class);
        SubscriptionService subSvc = realSubService(paramService, mock(TtsHistoryRepository.class));
        WebSocketAuthHelper authHelper = new WebSocketAuthHelper(mock(WSTicketService.class), jwtService, userRepo);

        LiveSttWebSocketHandler handler = new LiveSttWebSocketHandler(authHelper, userRepo);
        ReflectionTestUtils.setField(handler, "subscriptionService", subSvc);

        User user = new User();
        user.setId(1L);
        user.setUsername("alice");
        user.setActive(true);
        user.setSessionVersion(1L);
        user.setPlanType(PlanType.PRO);
        user.setSubscriptionStatus(SubscriptionStatus.ACTIVE);
        user.setPlanExpiry(LocalDateTime.now().plusDays(5));
        user.setMonthlyTtsCharsUsed(99999L);
        user.setUsageMonth(null);
        when(jwtService.extractUsername("tok")).thenReturn("alice");
        when(jwtService.extractSessionVersion("tok")).thenReturn(1L);
        when(userRepo.findByUsername("alice")).thenReturn(Optional.of(user));

        WebSocketSession session = mock(WebSocketSession.class);
        when(session.getId()).thenReturn("s1");
        when(session.getUri()).thenReturn(URI.create("wss://localhost/ws/live-stt?token=tok"));
        when(session.isOpen()).thenReturn(true);

        assertDoesNotThrow(() -> handler.afterConnectionEstablished(session));
        verify(session, never()).close(argThat(cs -> cs.getCode() == CloseStatus.POLICY_VIOLATION.getCode()));
    }

    @Test
    void elevenLabsLiveTtsWebSocketHandler_nullUsageMonthDoesNotThrowOnConnectOrFrame() throws Exception {
        UserRepository userRepo = mock(UserRepository.class);
        JwtService jwtService = mock(JwtService.class);
        SystemParameterService paramService = mock(SystemParameterService.class);
        when(paramService.isVoiceBridgeEnabled()).thenReturn(true);
        SubscriptionService subSvc = realSubService(paramService, mock(TtsHistoryRepository.class));
        WebSocketAuthHelper authHelper = new WebSocketAuthHelper(mock(WSTicketService.class), jwtService, userRepo);

        ElevenLabsLiveTtsWebSocketHandler handler = new ElevenLabsLiveTtsWebSocketHandler(
                authHelper, userRepo, new ObjectMapper(), paramService) {
            @Override
            protected void executeUpstreamConnect(org.springframework.web.socket.handler.TextWebSocketHandler h,
                                                  org.springframework.web.socket.WebSocketHttpHeaders headers,
                                                  URI uri) {
                // no-op in unit test
            }
        };
        ReflectionTestUtils.setField(handler, "subscriptionService", subSvc);
        ReflectionTestUtils.setField(handler, "elevenLabsApiKey", "xi-test");

        User user = new User();
        user.setId(1L);
        user.setUsername("bob");
        user.setActive(true);
        user.setSessionVersion(1L);
        user.setPlanType(PlanType.PRO_PLUS);
        user.setSubscriptionStatus(SubscriptionStatus.ACTIVE);
        user.setPlanExpiry(LocalDateTime.now().plusDays(5));
        user.setMonthlyTtsCharsUsed(99999L);
        user.setUsageMonth(null);
        when(jwtService.extractUsername("tok")).thenReturn("bob");
        when(jwtService.extractSessionVersion("tok")).thenReturn(1L);
        when(userRepo.findByUsername("bob")).thenReturn(Optional.of(user));
        UsageLedgerProjection ledger = nullMonthLedger(99999L, 0L);
        when(userRepo.findUsageLedgerById(1L)).thenReturn(Optional.of(ledger));

        WebSocketSession session = mock(WebSocketSession.class);
        Map<String, Object> attrs = new HashMap<>();
        when(session.getAttributes()).thenReturn(attrs);
        when(session.getId()).thenReturn("s2");
        when(session.getUri()).thenReturn(URI.create("wss://localhost/ws/live-tts?token=tok&voiceId=abc123"));

        assertDoesNotThrow(() -> handler.afterConnectionEstablished(session));
        verify(session, never()).close(any());

        assertDoesNotThrow(() -> handler.handleMessage(session, new TextMessage("{\"text\":\"Hello world\"}")));
        verify(userRepo).incrementTtsCharsUsed(eq(1L), eq(11L), any(LocalDate.class));
    }
}
