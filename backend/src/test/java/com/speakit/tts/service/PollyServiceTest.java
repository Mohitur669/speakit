package com.speakit.tts.service;

import com.speakit.billing.entity.PlanType;
import com.speakit.tts.exception.SpeechConversionException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import software.amazon.awssdk.services.polly.PollyClient;
import software.amazon.awssdk.services.polly.model.Engine;
import software.amazon.awssdk.services.polly.model.Voice;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PollyServiceTest {

    @InjectMocks
    private PollyService pollyService;

    @Mock
    private PollyClient pollyClient;

    @Test
    void getBestEngineForVoice_Neural() {
        // We need to spy on pollyService because getRawAvailableVoices() is called internally
        PollyService spyService = spy(pollyService);
        
        Voice neuralVoice = Voice.builder()
                .id("Joanna")
                .supportedEngines(Engine.NEURAL, Engine.STANDARD)
                .build();
        
        doReturn(List.of(neuralVoice)).when(spyService).getRawAvailableVoices();
        
        // Premium user should get Neural
        Engine engine = spyService.getBestEngineForVoice("Joanna", PlanType.PRO);
        
        assertEquals(Engine.NEURAL, engine);
    }

    @Test
    void getBestEngineForVoice_StandardOnly() {
        PollyService spyService = spy(pollyService);
        
        Voice standardVoice = Voice.builder()
                .id("Justin")
                .supportedEngines(Engine.STANDARD)
                .build();
        
        doReturn(List.of(standardVoice)).when(spyService).getRawAvailableVoices();
        
        Engine engine = spyService.getBestEngineForVoice("Justin", PlanType.FREE);
        
        assertEquals(Engine.STANDARD, engine);
    }

    @Test
    void getBestEngineForVoice_NeuralFallbackForFreeUser() {
        PollyService spyService = spy(pollyService);
        
        Voice neuralVoice = Voice.builder()
                .id("Joanna")
                .supportedEngines(Engine.NEURAL, Engine.STANDARD)
                .build();
        
        doReturn(List.of(neuralVoice)).when(spyService).getRawAvailableVoices();
        
        // Free user should be restricted to Standard even if Neural is available
        Engine engine = spyService.getBestEngineForVoice("Joanna", PlanType.FREE);
        
        assertEquals(Engine.STANDARD, engine);
    }

    @Test
    void getBestEngineForVoice_NeuralOnly_PremiumUser() {
        PollyService spyService = spy(pollyService);
        
        Voice neuralOnlyVoice = Voice.builder()
                .id("Danielle")
                .supportedEngines(Engine.NEURAL)
                .build();
        
        doReturn(List.of(neuralOnlyVoice)).when(spyService).getRawAvailableVoices();
        
        Engine engine = spyService.getBestEngineForVoice("Danielle", PlanType.PRO);
        
        assertEquals(Engine.NEURAL, engine);
    }

    @Test
    void getBestEngineForVoice_NeuralOnly_FreeUser() {
        PollyService spyService = spy(pollyService);
        
        Voice neuralOnlyVoice = Voice.builder()
                .id("Danielle")
                .supportedEngines(Engine.NEURAL)
                .build();
        
        doReturn(List.of(neuralOnlyVoice)).when(spyService).getRawAvailableVoices();
        
        assertThrows(SpeechConversionException.class, () -> {
            spyService.getBestEngineForVoice("Danielle", PlanType.FREE);
        });
    }

    @Test
    void getAvailableVoices_FiltersNeuralOnlyForFreeUser() {
        PollyService spyService = spy(pollyService);
        
        Voice neuralOnlyVoice = Voice.builder()
                .id("Danielle")
                .name("Danielle")
                .gender("Female")
                .supportedEngines(Engine.NEURAL)
                .build();
                
        Voice dualVoice = Voice.builder()
                .id("Joanna")
                .name("Joanna")
                .gender("Female")
                .supportedEngines(Engine.NEURAL, Engine.STANDARD)
                .build();
        
        doReturn(List.of(neuralOnlyVoice, dualVoice)).when(spyService).getRawAvailableVoices();
        
        // Free user list
        List<Map<String, Object>> freeVoices = spyService.getAvailableVoices(PlanType.FREE);
        assertEquals(1, freeVoices.size());
        assertEquals("Joanna", freeVoices.get(0).get("id"));
        
        // Premium user list
        List<Map<String, Object>> premiumVoices = spyService.getAvailableVoices(PlanType.PRO);
        assertEquals(2, premiumVoices.size());
    }

    @Test
    void getRawAvailableVoices_usesCaffeineCacheAndCoalescesConcurrentLoads() throws Exception {
        Object cache = org.springframework.test.util.ReflectionTestUtils.getField(pollyService, "voiceCache");
        assertTrue(cache instanceof com.github.benmanes.caffeine.cache.Cache<?, ?>,
                "PollyService must use a thread-safe Caffeine Cache for voices");

        Voice joanna = Voice.builder().id("Joanna").name("Joanna").supportedEngines(Engine.NEURAL).build();
        when(pollyClient.describeVoices(any(software.amazon.awssdk.services.polly.model.DescribeVoicesRequest.class)))
                .thenAnswer(inv -> {
                    Thread.sleep(25);
                    return software.amazon.awssdk.services.polly.model.DescribeVoicesResponse.builder()
                            .voices(joanna)
                            .build();
                });

        int threads = 8;
        java.util.concurrent.CountDownLatch ready = new java.util.concurrent.CountDownLatch(threads);
        java.util.concurrent.CountDownLatch start = new java.util.concurrent.CountDownLatch(1);
        java.util.List<java.util.concurrent.Future<List<Voice>>> futures = new java.util.ArrayList<>();
        try (var pool = java.util.concurrent.Executors.newFixedThreadPool(threads)) {
            for (int i = 0; i < threads; i++) {
                futures.add(pool.submit(() -> {
                    ready.countDown();
                    start.await();
                    return pollyService.getRawAvailableVoices();
                }));
            }
            ready.await();
            start.countDown();
            for (var f : futures) {
                assertEquals(1, f.get().size());
            }
        }

        verify(pollyClient, times(1))
                .describeVoices(any(software.amazon.awssdk.services.polly.model.DescribeVoicesRequest.class));
    }
}
