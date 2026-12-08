package com.speakit.stt.controller;

import com.speakit.billing.entity.PlanType;
import com.speakit.billing.entity.SubscriptionStatus;
import com.speakit.billing.service.SubscriptionService;
import com.speakit.parameter.service.SystemParameterService;
import com.speakit.stt.dto.SpeechToTextResult;
import com.speakit.stt.dto.TranslationRequest;
import com.speakit.stt.dto.TranslationResponse;
import com.speakit.stt.dto.TransliterationRequest;
import com.speakit.stt.dto.TransliterationResponse;
import com.speakit.stt.repository.LiveSessionTurnRepository;
import com.speakit.stt.repository.SpeechToTextRequestRepository;
import com.speakit.stt.service.SttService;
import com.speakit.stt.service.TranscriptExportService;
import com.speakit.stt.service.TranslationService;
import com.speakit.stt.validator.AudioFileValidator;
import com.speakit.user.repository.UsageLedgerProjection;
import com.speakit.user.repository.UserRepository;
import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.jpa.repository.Query;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.lang.reflect.Method;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SttControllerQuotaTest {

    @Mock private SttService sttService;
    @Mock private SubscriptionService subscriptionService;
    @Mock private AudioFileValidator fileValidator;
    @Mock private SystemParameterService systemParameterService;
    @Mock private TranslationService translationService;
    @Mock private UserRepository userRepository;
    @Mock private SpeechToTextRequestRepository speechToTextRequestRepository;
    @Mock private LiveSessionTurnRepository liveSessionTurnRepository;
    @Mock private TranscriptExportService transcriptExportService;
    @Mock private HttpServletRequest httpRequest;

    private SttController controller;

    @BeforeEach
    void setUp() {
        controller = new SttController(
                sttService, subscriptionService, fileValidator, systemParameterService,
                translationService, userRepository, speechToTextRequestRepository,
                liveSessionTurnRepository, transcriptExportService
        );
        lenient().when(systemParameterService.isFeatureEnabled("STT_ENABLED", true)).thenReturn(true);
        lenient().when(httpRequest.getAttribute("userId")).thenReturn(1L);
        lenient().when(httpRequest.getAttribute("planType")).thenReturn(PlanType.PRO_PLUS);
        lenient().when(httpRequest.getAttribute("subscriptionStatus")).thenReturn(SubscriptionStatus.ACTIVE);
        lenient().when(httpRequest.getAttribute("planExpiry")).thenReturn(LocalDateTime.now().plusDays(10));
        lenient().when(subscriptionService.hasSpeechToText(any(), any(), any())).thenReturn(true);
        lenient().when(subscriptionService.getEffectivePlan(any(), any(), any())).thenReturn(PlanType.PRO_PLUS);
        lenient().when(subscriptionService.getSttUploadLimitBytes(any(), any(), any())).thenReturn(10_000_000L);
    }

    @Test
    void transcribe_rejectsWithForbiddenWhenMonthlyQuotaExceeded() {
        UsageLedgerProjection ledger = mock(UsageLedgerProjection.class);
        when(ledger.getUsageMonth()).thenReturn(LocalDate.now().withDayOfMonth(1));
        when(ledger.getTtsChars()).thenReturn(82428L);
        when(ledger.getSttChars()).thenReturn(0L);
        when(userRepository.findUsageLedgerById(1L)).thenReturn(Optional.of(ledger));
        doThrow(new IllegalStateException("Monthly character limit exceeded"))
                .when(subscriptionService)
                .validateMonthlyCharacterQuota(eq(82428L), anyInt(), eq(PlanType.PRO_PLUS), any(), any());

        MockMultipartFile file = new MockMultipartFile("file", "clip.wav", "audio/wav", new byte[]{1, 2, 3});
        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () ->
                controller.transcribe(file, "en-IN", "SARVAM", "transcribe", httpRequest)
        );
        assertEquals(HttpStatus.FORBIDDEN, ex.getStatusCode());
        verifyNoInteractions(sttService);
    }

    @Test
    void translate_rejectsWithForbiddenWhenMonthlyQuotaExceeded() {
        UsageLedgerProjection ledger = mock(UsageLedgerProjection.class);
        when(ledger.getUsageMonth()).thenReturn(LocalDate.now().withDayOfMonth(1));
        when(ledger.getTtsChars()).thenReturn(15000L);
        when(ledger.getSttChars()).thenReturn(0L);
        when(userRepository.findUsageLedgerById(1L)).thenReturn(Optional.of(ledger));
        doThrow(new IllegalStateException("Monthly character limit exceeded"))
                .when(subscriptionService)
                .validateMonthlyCharacterQuota(eq(15000L), eq(11), eq(PlanType.PRO_PLUS), any(), any());

        TranslationRequest req = new TranslationRequest();
        req.setText("Hello world");
        req.setSourceLanguage("en-IN");
        req.setTargetLanguage("hi-IN");

        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () ->
                controller.translate(req, httpRequest)
        );
        assertEquals(HttpStatus.FORBIDDEN, ex.getStatusCode());
        verifyNoInteractions(translationService);
    }

    @Test
    void transcribe_withOneCharRemaining_isBlockedAndDoesNotInvokeProvider() {
        when(subscriptionService.getEffectivePlan(PlanType.PRO_PLUS, SubscriptionStatus.ACTIVE,
                (LocalDateTime) httpRequest.getAttribute("planExpiry"))).thenReturn(PlanType.PRO_PLUS);
        when(subscriptionService.getMonthlyCharacterLimit(PlanType.PRO_PLUS)).thenReturn(10000);
        when(userRepository.tryConsumeSttChars(eq(1L), anyLong(), eq(10000L), any(LocalDate.class))).thenReturn(0);

        UsageLedgerProjection ledger = mock(UsageLedgerProjection.class);
        when(ledger.getUsageMonth()).thenReturn(LocalDate.now().withDayOfMonth(1));
        when(ledger.getTtsChars()).thenReturn(9999L);
        when(ledger.getSttChars()).thenReturn(0L);
        when(userRepository.findUsageLedgerById(1L)).thenReturn(Optional.of(ledger));
        doThrow(new IllegalStateException("Monthly character limit exceeded"))
                .when(subscriptionService)
                .validateMonthlyCharacterQuota(eq(9999L), intThat(c -> c >= 2), eq(PlanType.PRO_PLUS), any(), any());

        MockMultipartFile file = new MockMultipartFile("file", "clip.wav", "audio/wav", new byte[]{1, 2, 3});
        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () ->
                controller.transcribe(file, "en-IN", "SARVAM", "transcribe", httpRequest)
        );
        assertEquals(HttpStatus.FORBIDDEN, ex.getStatusCode());
        verifyNoInteractions(sttService);
    }

    @Test
    void transcribeLive_withOneCharRemaining_isBlockedAndDoesNotInvokeProvider() {
        when(systemParameterService.isFeatureEnabled("LIVE_RECORDING_ENABLED", true)).thenReturn(true);
        when(subscriptionService.hasLiveRecording(any(), any(), any())).thenReturn(true);
        when(subscriptionService.getEffectivePlan(PlanType.PRO_PLUS, SubscriptionStatus.ACTIVE,
                (LocalDateTime) httpRequest.getAttribute("planExpiry"))).thenReturn(PlanType.PRO_PLUS);
        when(subscriptionService.getMonthlyCharacterLimit(PlanType.PRO_PLUS)).thenReturn(10000);
        when(userRepository.tryConsumeSttChars(eq(1L), anyLong(), eq(10000L), any(LocalDate.class))).thenReturn(0);

        UsageLedgerProjection ledger = mock(UsageLedgerProjection.class);
        when(ledger.getUsageMonth()).thenReturn(LocalDate.now().withDayOfMonth(1));
        when(ledger.getTtsChars()).thenReturn(9999L);
        when(ledger.getSttChars()).thenReturn(0L);
        when(userRepository.findUsageLedgerById(1L)).thenReturn(Optional.of(ledger));
        doThrow(new IllegalStateException("Monthly character limit exceeded"))
                .when(subscriptionService)
                .validateMonthlyCharacterQuota(eq(9999L), intThat(c -> c >= 2), eq(PlanType.PRO_PLUS), any(), any());

        MockMultipartFile file = new MockMultipartFile("file", "live.webm", "audio/webm", new byte[]{1, 2, 3});
        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () ->
                controller.transcribeLive(file, "en-IN", "SARVAM", "transcribe", httpRequest)
        );
        assertEquals(HttpStatus.FORBIDDEN, ex.getStatusCode());
        verifyNoInteractions(sttService);
    }

    @Test
    void transliterate_withOneCharRemaining_isBlockedAtomically() {
        when(subscriptionService.getEffectivePlan(PlanType.PRO_PLUS, SubscriptionStatus.ACTIVE,
                (LocalDateTime) httpRequest.getAttribute("planExpiry"))).thenReturn(PlanType.PRO_PLUS);
        when(subscriptionService.getMonthlyCharacterLimit(PlanType.PRO_PLUS)).thenReturn(10000);
        when(userRepository.tryConsumeSttChars(eq(1L), eq(5L), eq(10000L), any(LocalDate.class))).thenReturn(0);

        UsageLedgerProjection ledger = mock(UsageLedgerProjection.class);
        when(ledger.getUsageMonth()).thenReturn(LocalDate.now().withDayOfMonth(1));
        when(ledger.getTtsChars()).thenReturn(9999L);
        when(ledger.getSttChars()).thenReturn(0L);
        when(userRepository.findUsageLedgerById(1L)).thenReturn(Optional.of(ledger));
        doThrow(new IllegalStateException("Monthly character limit exceeded"))
                .when(subscriptionService)
                .validateMonthlyCharacterQuota(eq(9999L), eq(5), eq(PlanType.PRO_PLUS), any(), any());

        TransliterationRequest req = new TransliterationRequest();
        req.setText("hello");
        req.setSourceLanguage("en-IN");
        req.setTargetLanguage("hi-IN");

        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () ->
                controller.transliterate(req, httpRequest)
        );
        assertEquals(HttpStatus.FORBIDDEN, ex.getStatusCode());
        verifyNoInteractions(translationService);
    }

    @Test
    void transcribe_deductsTranscriptCharsViaAtomicReservationAndExcessSettlement() {
        when(subscriptionService.getEffectivePlan(PlanType.PRO_PLUS, SubscriptionStatus.ACTIVE,
                (LocalDateTime) httpRequest.getAttribute("planExpiry"))).thenReturn(PlanType.PRO_PLUS);
        when(subscriptionService.getMonthlyCharacterLimit(PlanType.PRO_PLUS)).thenReturn(10000);
        when(subscriptionService.getSttUploadLimitBytes(any(), any(), any())).thenReturn(5_000_000L);
        when(userRepository.tryConsumeSttChars(eq(1L), eq(2L), eq(10000L), any(LocalDate.class))).thenReturn(1);
        when(sttService.transcribe(any(), any(), eq(1L), any(), any(), eq(true)))
                .thenReturn(SpeechToTextResult.builder().transcript("Hello world!").provider("SARVAM").build());

        MockMultipartFile file = new MockMultipartFile("file", "clip.wav", "audio/wav", new byte[]{1, 2, 3});
        var resp = controller.transcribe(file, "en-IN", "SARVAM", "transcribe", httpRequest);

        assertEquals(HttpStatus.OK, resp.getStatusCode());
        verify(userRepository).tryConsumeSttChars(eq(1L), eq(2L), eq(10000L), any(LocalDate.class));
        verify(userRepository).incrementSttCharsUsed(eq(1L), eq(10L), any(LocalDate.class));
    }

    @Test
    void translate_concurrentRequestsAtRemainingQuota_onlyFittingRequestsSucceed() throws Exception {
        final long cap = 100L;
        final AtomicLong ledgerUsed = new AtomicLong(95L); // 5 chars left
        when(subscriptionService.getEffectivePlan(PlanType.PRO_PLUS, SubscriptionStatus.ACTIVE,
                (LocalDateTime) httpRequest.getAttribute("planExpiry"))).thenReturn(PlanType.PRO_PLUS);
        when(subscriptionService.getMonthlyCharacterLimit(PlanType.PRO_PLUS)).thenReturn((int) cap);

        lenient().when(userRepository.findUsageLedgerById(1L)).thenAnswer(inv -> {
            UsageLedgerProjection p = mock(UsageLedgerProjection.class);
            lenient().when(p.getUsageMonth()).thenReturn(LocalDate.now().withDayOfMonth(1));
            lenient().when(p.getTtsChars()).thenReturn(0L);
            lenient().when(p.getSttChars()).thenReturn(ledgerUsed.get());
            return Optional.of(p);
        });
        lenient().when(userRepository.tryConsumeSttChars(eq(1L), anyLong(), eq(cap), any(LocalDate.class)))
                .thenAnswer(inv -> {
                    long reqChars = inv.getArgument(1);
                    while (true) {
                        long cur = ledgerUsed.get();
                        if (cur + reqChars > cap) {
                            return 0;
                        }
                        if (ledgerUsed.compareAndSet(cur, cur + reqChars)) {
                            return 1;
                        }
                    }
                });
        lenient().when(userRepository.incrementSttCharsUsed(eq(1L), anyLong(), any(LocalDate.class)))
                .thenAnswer(inv -> {
                    long delta = inv.getArgument(1);
                    ledgerUsed.addAndGet(delta);
                    return 1;
                });
        lenient().doAnswer(inv -> {
            long used = inv.getArgument(0);
            int requested = inv.getArgument(1);
            if (used + requested > cap) {
                throw new IllegalStateException("Monthly character limit exceeded");
            }
            return null;
        }).when(subscriptionService).validateMonthlyCharacterQuota(anyLong(), anyInt(), any(), any(), any());

        when(translationService.translate(any())).thenAnswer(inv -> {
            Thread.sleep(20);
            return TranslationResponse.builder().translatedText("hey").build();
        });

        int threads = 5;
        CountDownLatch startGate = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        List<Future<Boolean>> futures = new ArrayList<>();
        for (int i = 0; i < threads; i++) {
            futures.add(pool.submit(() -> {
                TranslationRequest req = new TranslationRequest();
                req.setText("hey"); // 3 chars: only 1 of 5 concurrent requests fits in 5 remaining chars
                req.setSourceLanguage("en-IN");
                req.setTargetLanguage("hi-IN");
                startGate.await();
                try {
                    controller.translate(req, httpRequest);
                    return true;
                } catch (ResponseStatusException ex) {
                    return false;
                }
            }));
        }
        startGate.countDown();
        int succeeded = 0;
        for (Future<Boolean> f : futures) {
            if (f.get()) succeeded++;
        }
        pool.shutdownNow();

        assertEquals(1, succeeded, "Exactly 1 concurrent translate call of 3 chars should fit within 5 remaining chars");
        assertTrue(ledgerUsed.get() <= cap, "Ledger must never exceed monthly cap under concurrent calls");
    }

    @Test
    void transcribeLive_expiredProPlusPlan_usesEffectivePlanForProviderEntitlement() {
        when(systemParameterService.isFeatureEnabled("LIVE_RECORDING_ENABLED", true)).thenReturn(true);
        when(subscriptionService.hasLiveRecording(any(), any(), any())).thenReturn(true);
        when(subscriptionService.getEffectivePlan(eq(PlanType.PRO_PLUS), eq(SubscriptionStatus.ACTIVE), any()))
                .thenReturn(PlanType.PRO);
        when(subscriptionService.getMonthlyCharacterLimit(PlanType.PRO)).thenReturn(10000);
        when(userRepository.tryConsumeSttChars(eq(1L), eq(2L), eq(10000L), any(LocalDate.class))).thenReturn(1);
        when(sttService.transcribe(any(), any(), eq(1L), eq("SARVAM"), anyString(), eq(false)))
                .thenReturn(SpeechToTextResult.builder().transcript("ok").provider("SARVAM").build());

        MockMultipartFile file = new MockMultipartFile("file", "live.webm", "audio/webm", new byte[]{1, 2, 3});
        var response = controller.transcribeLive(file, "en-IN", "ELEVEN_LABS", "dictation", httpRequest);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        verify(sttService).transcribe(any(), eq("en-IN"), eq(1L), eq("SARVAM"), eq("dictation"), eq(false));
    }

    @Test
    void transcribe_invalidFile_rejectsBeforeConsumingMonthlyQuota() {
        doThrow(new com.speakit.shared.exception.BusinessException("Invalid audio type"))
                .when(fileValidator).validate(any());

        MockMultipartFile file = new MockMultipartFile("file", "bad.exe", "application/octet-stream", new byte[]{1, 2, 3});
        assertThrows(com.speakit.shared.exception.BusinessException.class, () ->
                controller.transcribe(file, "en-IN", "SARVAM", "transcribe", httpRequest));

        verify(userRepository, never()).tryConsumeSttChars(anyLong(), anyLong(), anyLong(), any());
        verifyNoInteractions(sttService);
    }

    @Test
    void transcribe_whenProviderFails_refundsReservedMonthlyQuota() {
        when(subscriptionService.getEffectivePlan(PlanType.PRO_PLUS, SubscriptionStatus.ACTIVE,
                (LocalDateTime) httpRequest.getAttribute("planExpiry"))).thenReturn(PlanType.PRO_PLUS);
        when(subscriptionService.getMonthlyCharacterLimit(PlanType.PRO_PLUS)).thenReturn(10000);
        when(subscriptionService.getSttUploadLimitBytes(any(), any(), any())).thenReturn(5_000_000L);
        when(userRepository.tryConsumeSttChars(eq(1L), eq(2L), eq(10000L), any(LocalDate.class))).thenReturn(1);
        when(sttService.transcribe(any(), any(), eq(1L), any(), any(), eq(true)))
                .thenThrow(new com.speakit.stt.exception.SttException("Upstream down"));

        MockMultipartFile file = new MockMultipartFile("file", "clip.wav", "audio/wav", new byte[]{1, 2, 3});
        assertThrows(com.speakit.stt.exception.SttException.class, () ->
                controller.transcribe(file, "en-IN", "SARVAM", "transcribe", httpRequest));

        verify(userRepository, times(1)).refundSttCharsUsed(eq(1L), eq(2L), any(LocalDate.class));
    }

    @Test
    void incrementSttCharsUsedQuery_guardsNullUsageMonth() throws Exception {
        Method m = UserRepository.class.getMethod("incrementSttCharsUsed", Long.class, long.class, LocalDate.class);
        Query q = m.getAnnotation(Query.class);
        assertTrue(q.value().contains("u.usageMonth IS NULL OR u.usageMonth < :currentMonth"),
                "incrementSttCharsUsed must guard u.usageMonth IS NULL OR u.usageMonth < :currentMonth");
    }
}
