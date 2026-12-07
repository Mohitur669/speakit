package com.speakit.tts.controller;

import com.speakit.billing.entity.PlanType;
import com.speakit.billing.entity.SubscriptionStatus;
import com.speakit.billing.service.SubscriptionService;
import com.speakit.tts.dto.TtsRequest;
import com.speakit.tts.service.AudioStorageService;
import com.speakit.tts.service.ElevenLabsService;
import com.speakit.tts.service.LongFormSynthesisService;
import com.speakit.tts.service.PollyService;
import com.speakit.tts.service.SarvamService;
import com.speakit.tts.service.TtsService;
import com.speakit.user.repository.UserRepository;
import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import software.amazon.awssdk.services.polly.model.Engine;

import java.io.ByteArrayInputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class TtsControllerMemoryTest {

    @Test
    void synthesize_doesNotDuplicateAudioBufferViaLoopCopy() throws Exception {
        String source = Files.readString(Path.of("src/main/java/com/speakit/tts/controller/TtsController.java"));
        assertFalse(source.contains("new byte[audioBytes.length]"),
                "TtsController.synthesize must not allocate a duplicate byte[audioBytes.length] copy");

        PollyService pollyService = mock(PollyService.class);
        ElevenLabsService elevenLabsService = mock(ElevenLabsService.class);
        SarvamService sarvamService = mock(SarvamService.class);
        TtsService ttsService = mock(TtsService.class);
        SubscriptionService subscriptionService = mock(SubscriptionService.class);
        UserRepository userRepository = mock(UserRepository.class);
        AudioStorageService audioStorageService = mock(AudioStorageService.class);
        LongFormSynthesisService longFormService = mock(LongFormSynthesisService.class);

        TtsController controller = new TtsController(
                pollyService, elevenLabsService, sarvamService, ttsService,
                subscriptionService, userRepository, audioStorageService, longFormService, null
        );

        byte[] payload = new byte[]{10, 20, 30, 40};
        when(subscriptionService.getEffectivePlan(any(), any(), any())).thenReturn(PlanType.PRO);
        when(subscriptionService.getMaxCharacters(any(), any(), any())).thenReturn(200);
        when(pollyService.getBestEngineForVoice("Joanna", PlanType.PRO)).thenReturn(Engine.NEURAL);
        when(pollyService.synthesizeSpeech(eq("Hello"), eq("Joanna"), eq("mp3"), anyMap()))
                .thenReturn(new ByteArrayInputStream(payload));

        AtomicReference<byte[]> storedRef = new AtomicReference<>();
        when(audioStorageService.storeAudio(eq(1L), any(byte[].class), eq("mp3"))).thenAnswer(inv -> {
            byte[] b = inv.getArgument(1);
            storedRef.set(b);
            return new AudioStorageService.StoredAudio("https://cdn/audio.mp3", "k", b.length, "audio/mpeg");
        });

        HttpServletRequest req = mock(HttpServletRequest.class);
        when(req.getAttribute("userId")).thenReturn(1L);
        when(req.getAttribute("planType")).thenReturn(PlanType.PRO);
        when(req.getAttribute("subscriptionStatus")).thenReturn(SubscriptionStatus.ACTIVE);
        when(req.getAttribute("planExpiry")).thenReturn(LocalDateTime.now().plusDays(10));

        TtsRequest ttsReq = new TtsRequest();
        ttsReq.setText("Hello");
        ttsReq.setVoiceId("Joanna");
        ttsReq.setOutputFormat("mp3");

        ResponseEntity<byte[]> resp = controller.synthesize(ttsReq, req, null);
        assertEquals(HttpStatus.OK, resp.getStatusCode());
        assertSame(storedRef.get(), resp.getBody(), "Synthesize response and storage must reuse the exact same byte[] buffer");
    }
}
