package com.speakit.tts.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.*;

@ExtendWith(MockitoExtension.class)
class ElevenLabsServiceTest {

    @InjectMocks
    private ElevenLabsService elevenLabsService;

    @BeforeEach
    void setUp() {
        // Leave apiKey blank to test graceful offline/unconfigured fallbacks
        ReflectionTestUtils.setField(elevenLabsService, "apiKey", "");
    }

    @Test
    void isolateAudio_NoApiKey_ReturnsOriginalAudio() {
        byte[] input = new byte[]{1, 2, 3, 4};
        byte[] result = elevenLabsService.isolateAudio(input, "test.mp3");
        assertArrayEquals(input, result);
    }

    @Test
    void speechToSpeech_NoApiKey_ReturnsOriginalAudio() {
        byte[] input = new byte[]{5, 6, 7, 8};
        byte[] result = elevenLabsService.speechToSpeech(input, "test.mp3", "validVoiceId");
        assertArrayEquals(input, result);
    }

    @Test
    void speechToSpeech_InvalidVoiceId_ThrowsException() {
        byte[] input = new byte[]{1, 2};
        assertThrows(IllegalArgumentException.class, () ->
                elevenLabsService.speechToSpeech(input, "test.mp3", "invalid!voice@id")
        );
    }

    @Test
    void generateSoundEffect_EmptyPrompt_ThrowsException() {
        assertThrows(IllegalArgumentException.class, () ->
                elevenLabsService.generateSoundEffect("", 3.0)
        );
    }

    @Test
    void getAvailableVoices_BlankKey_ReturnsEmpty() {
        var voices = elevenLabsService.getAvailableVoices();
        assertNotNull(voices);
        assertTrue(voices.isEmpty());
    }

    @Test
    void restTemplate_hasExplicitConnectAndReadTimeouts() {
        org.springframework.web.client.RestTemplate restTemplate =
                (org.springframework.web.client.RestTemplate) ReflectionTestUtils.getField(elevenLabsService, "restTemplate");
        assertNotNull(restTemplate);
        assertInstanceOf(org.springframework.http.client.JdkClientHttpRequestFactory.class, restTemplate.getRequestFactory());
        java.net.http.HttpClient client = (java.net.http.HttpClient) ReflectionTestUtils.getField(
                restTemplate.getRequestFactory(), "httpClient");
        assertNotNull(client);
        assertTrue(client.connectTimeout().isPresent() && client.connectTimeout().get().toMillis() > 0);
        java.time.Duration readTimeout = (java.time.Duration) ReflectionTestUtils.getField(
                restTemplate.getRequestFactory(), "readTimeout");
        assertNotNull(readTimeout);
        assertTrue(readTimeout.toMillis() > 0);
    }

    @Test
    @SuppressWarnings("unchecked")
    void getAvailableVoices_usesCaffeineCacheAndCoalescesConcurrentLoads() throws Exception {
        Object cache = ReflectionTestUtils.getField(elevenLabsService, "voiceCache");
        assertTrue(cache instanceof com.github.benmanes.caffeine.cache.Cache<?, ?>,
                "ElevenLabsService must use a thread-safe Caffeine Cache for voices");

        ReflectionTestUtils.setField(elevenLabsService, "apiKey", "xi-test-key");
        org.springframework.web.client.RestTemplate mockRest = org.mockito.Mockito.mock(org.springframework.web.client.RestTemplate.class);
        ReflectionTestUtils.setField(elevenLabsService, "restTemplate", mockRest);

        java.util.Map<String, Object> voiceObj = java.util.Map.of(
                "voice_id", "v1",
                "name", "Rachel",
                "category", "premade",
                "labels", java.util.Map.of("gender", "female", "accent", "american")
        );
        java.util.Map<String, Object> body = java.util.Map.of("voices", java.util.List.of(voiceObj));
        org.mockito.Mockito.when(mockRest.exchange(
                org.mockito.ArgumentMatchers.eq("https://api.elevenlabs.io/v1/voices"),
                org.mockito.ArgumentMatchers.eq(org.springframework.http.HttpMethod.GET),
                org.mockito.ArgumentMatchers.any(),
                org.mockito.ArgumentMatchers.any(org.springframework.core.ParameterizedTypeReference.class)
        )).thenAnswer(inv -> {
            Thread.sleep(25);
            return org.springframework.http.ResponseEntity.ok(body);
        });

        int threads = 8;
        java.util.concurrent.CountDownLatch ready = new java.util.concurrent.CountDownLatch(threads);
        java.util.concurrent.CountDownLatch start = new java.util.concurrent.CountDownLatch(1);
        java.util.List<java.util.concurrent.Future<java.util.List<java.util.Map<String, Object>>>> futures = new java.util.ArrayList<>();
        try (var pool = java.util.concurrent.Executors.newFixedThreadPool(threads)) {
            for (int i = 0; i < threads; i++) {
                futures.add(pool.submit(() -> {
                    ready.countDown();
                    start.await();
                    return elevenLabsService.getAvailableVoices();
                }));
            }
            ready.await();
            start.countDown();
            for (var f : futures) {
                assertEquals(1, f.get().size());
            }
        }

        org.mockito.Mockito.verify(mockRest, org.mockito.Mockito.times(1)).exchange(
                org.mockito.ArgumentMatchers.eq("https://api.elevenlabs.io/v1/voices"),
                org.mockito.ArgumentMatchers.eq(org.springframework.http.HttpMethod.GET),
                org.mockito.ArgumentMatchers.any(),
                org.mockito.ArgumentMatchers.any(org.springframework.core.ParameterizedTypeReference.class)
        );
    }
}
