package com.speakit.tts.controller;

import com.speakit.billing.entity.PlanType;
import com.speakit.billing.entity.SubscriptionStatus;
import com.speakit.billing.service.SubscriptionService;
import com.speakit.parameter.service.SystemParameterService;
import com.speakit.tts.dto.TtsRequest;
import com.speakit.tts.exception.SpeechConversionException;
import com.speakit.tts.repository.TtsHistoryRepository;
import com.speakit.tts.service.*;
import com.speakit.user.repository.UserRepository;
import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockMultipartFile;
import software.amazon.awssdk.services.polly.model.Engine;

import java.io.ByteArrayInputStream;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TtsControllerExpiryTest {

    @Mock private PollyService pollyService;
    @Mock private ElevenLabsService elevenLabsService;
    @Mock private SarvamService sarvamService;
    @Mock private TtsService ttsService;
    @Mock private SystemParameterService systemParameterService;
    @Mock private TtsHistoryRepository ttsHistoryRepository;
    @Mock private UserRepository userRepository;
    @Mock private AudioStorageService audioStorageService;
    @Mock private LongFormSynthesisService longFormSynthesisService;
    @Mock private PdfProcessingService pdfProcessingService;
    @Mock private HttpServletRequest httpRequest;

    private SubscriptionService subscriptionService;
    private TtsController controller;

    @BeforeEach
    void setUp() {
        lenient().when(systemParameterService.getPlanFeatureParameter(anyString(), anyString()))
                .thenAnswer(inv -> inv.getArgument(1));
        subscriptionService = new SubscriptionService(systemParameterService, ttsHistoryRepository);
        controller = new TtsController(
                pollyService,
                elevenLabsService,
                sarvamService,
                ttsService,
                subscriptionService,
                userRepository,
                audioStorageService,
                longFormSynthesisService,
                pdfProcessingService
        );

        lenient().when(httpRequest.getAttribute("userId")).thenReturn(1L);
        lenient().when(httpRequest.getAttribute("planType")).thenReturn(PlanType.PRO_PLUS);
        lenient().when(httpRequest.getAttribute("subscriptionStatus")).thenReturn(SubscriptionStatus.ACTIVE);
        lenient().when(httpRequest.getAttribute("planExpiry")).thenReturn(LocalDateTime.now().minusDays(2));
    }

    @Test
    void synthesize_expiredUser_downgradesPollyToFreeAndRejectsNeuralOnlyVoice() {
        TtsRequest req = new TtsRequest();
        req.setText("Hello world");
        req.setVoiceId("Danielle");
        req.setOutputFormat("mp3");

        when(pollyService.getBestEngineForVoice("Danielle", PlanType.FREE))
                .thenThrow(new SpeechConversionException("Voice 'Danielle' requires a premium subscription (Neural engine only)."));

        ResponseEntity<byte[]> response = controller.synthesize(req, httpRequest, null);

        assertEquals(HttpStatus.FORBIDDEN, response.getStatusCode());
        verify(pollyService).getBestEngineForVoice("Danielle", PlanType.FREE);
        verify(pollyService, never()).synthesizeSpeech(anyString(), anyString(), anyString(), anyMap());
    }

    @Test
    void synthesize_expiredUser_negotiatesStandardEngineInsteadOfNeural() throws Exception {
        TtsRequest req = new TtsRequest();
        req.setText("Hello world");
        req.setVoiceId("Joanna");
        req.setOutputFormat("mp3");

        when(pollyService.getBestEngineForVoice("Joanna", PlanType.FREE)).thenReturn(Engine.STANDARD);
        when(pollyService.synthesizeSpeech(eq("Hello world"), eq("Joanna"), eq("mp3"), anyMap()))
                .thenReturn(new ByteArrayInputStream(new byte[]{1, 2, 3}));
        when(audioStorageService.storeAudio(eq(1L), any(), eq("mp3")))
                .thenReturn(new AudioStorageService.StoredAudio("https://cdn.example.com/a.mp3", "k", 3L, "audio/mpeg"));

        ResponseEntity<byte[]> response = controller.synthesize(req, httpRequest, null);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        verify(pollyService).getBestEngineForVoice("Joanna", PlanType.FREE);
    }

    @Test
    void getVoices_expiredUser_returnsFreePollyVoicesAndExcludesPaidProviders() {
        when(pollyService.getAvailableVoices(PlanType.FREE)).thenReturn(List.of(Map.of("id", "Joanna")));

        ResponseEntity<List<Map<String, Object>>> response = controller.getVoices(httpRequest, null);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        verify(pollyService).getAvailableVoices(PlanType.FREE);
        verifyNoInteractions(elevenLabsService, sarvamService);
    }

    @Test
    void getUsage_expiredUser_reportsFreePlanAndLimits() {
        ResponseEntity<Map<String, Object>> response = controller.getUsage(httpRequest, null);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals("FREE", response.getBody().get("plan"));
        assertEquals(3000, response.getBody().get("characterLimit"));
        assertEquals(100, response.getBody().get("maxCharsPerRequest"));
        assertEquals(5, response.getBody().get("dailyLimit"));
    }

    @Test
    void analyzeDocument_expiredUser_enforcesFreePdfLimits() {
        MockMultipartFile file = new MockMultipartFile("file", "doc.pdf", "application/pdf", new byte[]{1, 2, 3});

        controller.analyzeDocument(file, httpRequest, null);

        verify(pdfProcessingService).analyzeAndStage(file, 1L, PlanType.FREE);
    }

    @Test
    void submitDocumentJob_expiredUser_blocksElevenLabsAndSarvamVoices() {
        MockMultipartFile file = new MockMultipartFile("file", "doc.pdf", "application/pdf", new byte[]{1, 2, 3});

        ResponseEntity<?> elevenLabsResp = controller.submitDocumentJob(
                file, "voice-123", "mp3", "Title", true, false, null, null, httpRequest, null);
        assertEquals(HttpStatus.FORBIDDEN, elevenLabsResp.getStatusCode());

        ResponseEntity<?> sarvamResp = controller.submitDocumentJob(
                file, "bulbul:v3", "mp3", "Title", false, true, "hi-IN", null, httpRequest, null);
        assertEquals(HttpStatus.FORBIDDEN, sarvamResp.getStatusCode());

        verifyNoInteractions(pdfProcessingService, longFormSynthesisService);
    }

    @Test
    void submitLongFormJob_expiredUser_blocksPaidVoiceIdBypassWithoutFlags() {
        TtsRequest req = new TtsRequest();
        req.setText("Long document text");
        req.setVoiceId("eleven-voice-id");
        req.setElevenLabs(false);
        req.setSarvam(false);

        when(elevenLabsService.getAvailableVoices()).thenReturn(List.of(Map.of("id", "eleven-voice-id")));

        ResponseEntity<?> response = controller.submitLongFormJob(req, httpRequest, null);

        assertEquals(HttpStatus.FORBIDDEN, response.getStatusCode());
        verifyNoInteractions(longFormSynthesisService);
    }

    @Test
    void submitLongFormJob_withDocumentToken_enforcesStagedDocumentQuotaBeforeQueuing() {
        TtsHistoryRepository mockHistRepo = mock(TtsHistoryRepository.class);
        UserRepository realFlowRepo = mock(UserRepository.class);
        SubscriptionService realSubSvc = new SubscriptionService(systemParameterService, mockHistRepo);
        TtsService realTtsSvc = new TtsService(realSubSvc, mockHistRepo, realFlowRepo);

        TtsController realQuotaController = new TtsController(
                pollyService,
                elevenLabsService,
                sarvamService,
                realTtsSvc,
                realSubSvc,
                realFlowRepo,
                audioStorageService,
                longFormSynthesisService,
                pdfProcessingService
        );

        HttpServletRequest freeReq = mock(HttpServletRequest.class);
        when(freeReq.getAttribute("userId")).thenReturn(55L);
        when(freeReq.getAttribute("planType")).thenReturn(PlanType.FREE);
        when(freeReq.getAttribute("subscriptionStatus")).thenReturn(SubscriptionStatus.ACTIVE);
        when(freeReq.getAttribute("planExpiry")).thenReturn(null);

        String stagedText = "A".repeat(500);
        when(pdfProcessingService.claimStagedDocument("doc-tok-99", 55L))
                .thenReturn(new PdfProcessingService.StagedDocument(
                        "doc-tok-99", 55L, "big.pdf", stagedText, 100, 1, 40, System.currentTimeMillis()));

        com.speakit.user.repository.UsageLedgerProjection ledger = mock(com.speakit.user.repository.UsageLedgerProjection.class);
        when(ledger.getUsageMonth()).thenReturn(java.time.LocalDate.now().withDayOfMonth(1));
        when(ledger.getTtsChars()).thenReturn(2900L);
        when(ledger.getSttChars()).thenReturn(0L);
        when(realFlowRepo.findUsageLedgerById(55L)).thenReturn(java.util.Optional.of(ledger));
        when(realFlowRepo.tryConsumeTtsChars(eq(55L), eq(500L), eq(3000L), any(java.time.LocalDate.class))).thenReturn(0);

        TtsRequest req = new TtsRequest();
        req.setDocumentToken("doc-tok-99");
        req.setVoiceId("Joanna");
        req.setOutputFormat("mp3");

        ResponseEntity<?> response = realQuotaController.submitLongFormJob(req, freeReq, null);

        assertEquals(HttpStatus.FORBIDDEN, response.getStatusCode(),
                "documentToken job exceeding FREE remaining quota (100 left, 500 needed) must be rejected before queuing");
        verify(realFlowRepo).tryConsumeTtsChars(eq(55L), eq(500L), eq(3000L), any(java.time.LocalDate.class));
        verifyNoInteractions(longFormSynthesisService);
    }

    @Test
    void submitLongFormJob_whenQueueSubmissionFails_refundsReservedQuota() {
        when(httpRequest.getAttribute("userId")).thenReturn(10L);
        when(httpRequest.getAttribute("planType")).thenReturn(PlanType.PRO);
        when(httpRequest.getAttribute("subscriptionStatus")).thenReturn(SubscriptionStatus.ACTIVE);
        when(httpRequest.getAttribute("planExpiry")).thenReturn(LocalDateTime.now().plusDays(10));
        when(pollyService.getBestEngineForVoice("Joanna", PlanType.PRO))
                .thenReturn(software.amazon.awssdk.services.polly.model.Engine.NEURAL);
        when(longFormSynthesisService.submitJob(any(), any(), any()))
                .thenThrow(new IllegalStateException("Queue overloaded"));

        TtsRequest req = new TtsRequest();
        req.setText("1234567890");
        req.setVoiceId("Joanna");
        req.setOutputFormat("mp3");

        controller.submitLongFormJob(req, httpRequest, null);

        verify(ttsService).refundMonthlyQuota(10L, 10);
    }

    @Test
    void isolateAudio_whenProviderThrowsSensitiveMessage_returnsSanitized500Error() throws Exception {
        when(httpRequest.getAttribute("userId")).thenReturn(10L);
        when(httpRequest.getAttribute("planType")).thenReturn(PlanType.PRO);
        when(httpRequest.getAttribute("subscriptionStatus")).thenReturn(SubscriptionStatus.ACTIVE);
        when(httpRequest.getAttribute("planExpiry")).thenReturn(LocalDateTime.now().plusDays(10));
        when(elevenLabsService.isolateAudio(any(), any()))
                .thenThrow(new RuntimeException("Upstream failed: xi-api-key=sk_live_secret_xyz"));

        org.springframework.mock.web.MockMultipartFile file = new org.springframework.mock.web.MockMultipartFile(
                "file", "voice.wav", "audio/wav", new byte[]{1, 2, 3});
        ResponseEntity<?> response = controller.isolateAudio(file, httpRequest, null);

        assertEquals(HttpStatus.INTERNAL_SERVER_ERROR, response.getStatusCode());
        String bodyStr = String.valueOf(response.getBody());
        assertFalse(bodyStr.contains("sk_live_secret_xyz"), "500 error body must not leak internal exception details");
        verify(ttsService).refundMonthlyQuota(eq(10L), anyInt());
    }
}
