package com.speakit.stt.controller;

import com.speakit.billing.entity.PlanType;
import com.speakit.billing.entity.SubscriptionStatus;
import com.speakit.billing.service.SubscriptionService;
import com.speakit.parameter.service.SystemParameterService;
import com.speakit.stt.dto.TranslationRequest;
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
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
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
        when(systemParameterService.isFeatureEnabled("STT_ENABLED", true)).thenReturn(true);
        when(httpRequest.getAttribute("userId")).thenReturn(1L);
        when(httpRequest.getAttribute("planType")).thenReturn(PlanType.PRO_PLUS);
        when(httpRequest.getAttribute("subscriptionStatus")).thenReturn(SubscriptionStatus.ACTIVE);
        when(httpRequest.getAttribute("planExpiry")).thenReturn(LocalDateTime.now().plusDays(10));
        when(subscriptionService.hasSpeechToText(any(), any(), any())).thenReturn(true);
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
                .validateMonthlyCharacterQuota(eq(82428L), eq(0), eq(PlanType.PRO_PLUS), any(), any());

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
}
