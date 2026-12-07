package com.speakit.tts.controller;

import com.speakit.billing.entity.PlanType;
import com.speakit.billing.entity.SubscriptionStatus;
import com.speakit.billing.service.SubscriptionService;
import com.speakit.parameter.service.SystemParameterService;
import com.speakit.tts.dto.TtsRequest;
import com.speakit.tts.repository.TtsHistoryRepository;
import com.speakit.tts.service.AudioStorageService;
import com.speakit.tts.service.ElevenLabsService;
import com.speakit.tts.service.LongFormSynthesisService;
import com.speakit.tts.service.PollyService;
import com.speakit.tts.service.SarvamService;
import com.speakit.tts.service.TtsService;
import com.speakit.user.entity.User;
import com.speakit.user.repository.UserRepository;
import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockMultipartFile;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@SpringBootTest
class TtsQuotaConcurrencyAndToolsTest {

    @Autowired
    private TtsService realTtsService;

    @Autowired
    private UserRepository realUserRepository;

    @Autowired
    private TtsHistoryRepository realTtsHistoryRepository;

    @Autowired
    private SubscriptionService realSubscriptionService;

    @Test
    void audioTools_billMonthlyQuotaOnSuccess() throws Exception {
        ElevenLabsService elevenLabsService = mock(ElevenLabsService.class);
        AudioStorageService audioStorageService = mock(AudioStorageService.class);
        SystemParameterService paramService = mock(SystemParameterService.class);
        UserRepository mockUserRepo = mock(UserRepository.class);
        TtsHistoryRepository mockHistoryRepo = mock(TtsHistoryRepository.class);

        when(paramService.getPlanFeatureParameter(anyString(), anyString()))
                .thenAnswer(inv -> inv.getArgument(1));
        when(paramService.getPlanFeatureParameter("MONTHLY_PRO_PLUS_CHARACTERS", "10000")).thenReturn("10000");

        SubscriptionService subSvc = new SubscriptionService(paramService, mockHistoryRepo);
        TtsService ttsSvc = new TtsService(subSvc, mockHistoryRepo, mockUserRepo);

        TtsController controller = new TtsController(
                mock(PollyService.class),
                elevenLabsService,
                mock(SarvamService.class),
                ttsSvc,
                subSvc,
                mockUserRepo,
                audioStorageService,
                mock(LongFormSynthesisService.class),
                null
        );

        HttpServletRequest req = mock(HttpServletRequest.class);
        when(req.getAttribute("userId")).thenReturn(77L);
        when(req.getAttribute("planType")).thenReturn(PlanType.PRO_PLUS);
        when(req.getAttribute("subscriptionStatus")).thenReturn(SubscriptionStatus.ACTIVE);
        when(req.getAttribute("planExpiry")).thenReturn(LocalDateTime.now().plusDays(15));

        com.speakit.user.repository.UsageLedgerProjection ledger = mock(com.speakit.user.repository.UsageLedgerProjection.class);
        lenient().when(ledger.getUsageMonth()).thenReturn(LocalDate.now().withDayOfMonth(1));
        lenient().when(ledger.getTtsChars()).thenReturn(0L);
        lenient().when(ledger.getSttChars()).thenReturn(0L);
        lenient().when(mockUserRepo.findUsageLedgerById(77L)).thenReturn(java.util.Optional.of(ledger));
        when(mockUserRepo.tryConsumeTtsChars(eq(77L), anyLong(), anyLong(), any(LocalDate.class))).thenReturn(1);

        when(elevenLabsService.isolateAudio(any(), anyString())).thenReturn(new byte[]{1, 2, 3});
        when(elevenLabsService.speechToSpeech(any(), anyString(), anyString())).thenReturn(new byte[]{4, 5, 6});
        when(elevenLabsService.generateSoundEffect(anyString(), any())).thenReturn(new byte[]{7, 8, 9});
        when(audioStorageService.storeAudio(eq(77L), any(), eq("mp3")))
                .thenReturn(new AudioStorageService.StoredAudio("https://cdn/tool.mp3", "k", 3L, "audio/mpeg"));

        MockMultipartFile file = new MockMultipartFile("file", "clip.mp3", "audio/mpeg", new byte[]{1, 2, 3});

        ResponseEntity<?> isoResp = controller.isolateAudio(file, req, null);
        assertEquals(HttpStatus.OK, isoResp.getStatusCode());

        ResponseEntity<?> stsResp = controller.speechToSpeech(file, "voice_1", req, null);
        assertEquals(HttpStatus.OK, stsResp.getStatusCode());

        ResponseEntity<?> sfxResp = controller.generateSoundEffect(Map.of("prompt", "Thunderstorm rain"), req, null);
        assertEquals(HttpStatus.OK, sfxResp.getStatusCode());

        verify(mockUserRepo, times(3)).tryConsumeTtsChars(eq(77L), longThat(c -> c >= 500), anyLong(), any(LocalDate.class));
    }

    @Test
    void concurrentTtsRequests_atRemainingQuota_onlyFittingRequestsSucceed() throws Exception {
        int monthlyLimit = realSubscriptionService.getMonthlyCharacterLimit(PlanType.FREE);
        assertTrue(monthlyLimit > 20, "Expected positive FREE monthly limit, got " + monthlyLimit);
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        User user = User.builder()
                .username("race_" + suffix)
                .email("race_" + suffix + "@example.com")
                .password("hashed")
                .role("ROLE_USER")
                .planType(PlanType.FREE)
                .subscriptionStatus(SubscriptionStatus.ACTIVE)
                .emailVerified(true)
                .accountStatus("ACTIVE")
                .monthlyTtsCharsUsed(monthlyLimit - 20L)
                .monthlySttCharsUsed(0L)
                .usageMonth(LocalDate.now().withDayOfMonth(1))
                .build();
        user = realUserRepository.saveAndFlush(user);
        final Long userId = user.getId();

        try {
            // Remaining FREE quota is 3000 - 2980 = 20 chars.
            // Fire 5 parallel requests of 10 chars each; strictly 2 must succeed.
            int threads = 5;
            CountDownLatch ready = new CountDownLatch(threads);
            CountDownLatch start = new CountDownLatch(1);
            AtomicInteger successCount = new AtomicInteger(0);
            AtomicInteger rejectedCount = new AtomicInteger(0);

            try (ExecutorService pool = Executors.newFixedThreadPool(threads)) {
                List<Callable<Void>> tasks = new ArrayList<>();
                for (int i = 0; i < threads; i++) {
                    tasks.add(() -> {
                        TtsRequest req = new TtsRequest();
                        req.setVoiceId("Joanna");
                        req.setOutputFormat("mp3");
                        req.setText("1234567890"); // 10 chars
                        ready.countDown();
                        start.await();
                        try {
                            realTtsService.validatePlanAccess(PlanType.FREE, SubscriptionStatus.ACTIVE, null, req, userId);
                            realTtsService.recordHistory(userId, "Joanna", "Joanna", "STANDARD", "mp3", 10, req.getText(), null, null, false);
                            successCount.incrementAndGet();
                        } catch (RuntimeException ex) {
                            rejectedCount.incrementAndGet();
                        }
                        return null;
                    });
                }

                List<Future<Void>> futures = new ArrayList<>();
                for (Callable<Void> t : tasks) {
                    futures.add(pool.submit(t));
                }
                ready.await();
                start.countDown();
                for (Future<Void> f : futures) {
                    f.get();
                }
            }

            User refreshed = realUserRepository.findById(userId).orElseThrow();
            assertEquals(2, successCount.get(), "Only 2 of 5 parallel 10-char requests fit in 20-char remaining quota (limit=" + monthlyLimit + ", finalUsed=" + refreshed.getMonthlyTtsCharsUsed() + ")");
            assertEquals(3, rejectedCount.get());
            assertTrue(refreshed.getMonthlyTtsCharsUsed() <= monthlyLimit,
                    "Used characters must never exceed monthly limit under concurrent load, was: " + refreshed.getMonthlyTtsCharsUsed());
        } finally {
            realTtsHistoryRepository.hardDeleteAllByUserId(userId);
            realUserRepository.hardDeleteById(userId);
        }
    }
}
