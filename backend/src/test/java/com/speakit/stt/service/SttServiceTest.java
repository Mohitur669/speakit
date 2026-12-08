package com.speakit.stt.service;
import com.speakit.billing.entity.PlanType;
import com.speakit.billing.entity.SubscriptionStatus;
import com.speakit.parameter.service.SystemParameterService;
import com.speakit.stt.exception.SttException;

import com.speakit.user.entity.User;
import com.speakit.user.repository.UserRepository;
import com.speakit.stt.dto.SpeechToTextResult;
import com.speakit.stt.provider.ElevenLabsSpeechToTextProvider;
import com.speakit.stt.provider.SarvamSpeechToTextProvider;
import com.speakit.stt.repository.SpeechToTextRequestRepository;
import com.speakit.tts.service.AudioStorageService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;

import java.io.File;
import java.nio.file.Path;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SttServiceTest {

    @Mock
    private SarvamSpeechToTextProvider sarvamProvider;
    @Mock
    private ElevenLabsSpeechToTextProvider elevenLabsProvider;
    @Mock
    private SpeechToTextRequestRepository sttRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private SystemParameterService systemParameterService;
    @Mock
    private AudioStorageService audioStorageService;

    @InjectMocks
    private SttService sttService;

    @Test
    void transcribe_PrimarySuccess_NoFallback() {
        MockMultipartFile file = new MockMultipartFile("file", "test.mp3", "audio/mpeg", new byte[10]);
        SpeechToTextResult expected = SpeechToTextResult.builder()
                .transcript("Success")
                .provider("SARVAM")
                .duration(10.0)
                .build();

        lenient().when(systemParameterService.getLiveParameter(anyString(), anyString())).thenReturn("60000");
        lenient().when(systemParameterService.getLongParameter(anyString(), anyLong())).thenReturn(60000L);
        lenient().when(sarvamProvider.getName()).thenReturn("SARVAM");
        when(sarvamProvider.transcribe(any(File.class), eq("en"))).thenReturn(expected);
        when(userRepository.getReferenceById(1L)).thenReturn(new User());

        SpeechToTextResult actual = sttService.transcribe(file, "en", 1L, null);

        assertNotNull(actual);
        assertEquals("SARVAM", actual.getProvider());
        verify(elevenLabsProvider, never()).transcribe(any(), any());
        verify(sttRepository, times(1)).save(any());
    }

    @Test
    void transcribe_PrimaryFailure_FallbackToElevenLabs() {
        MockMultipartFile file = new MockMultipartFile("file", "test.mp3", "audio/mpeg", new byte[10]);
        SpeechToTextResult expectedFallback = SpeechToTextResult.builder()
                .transcript("Fallback Success")
                .provider("ELEVEN_LABS")
                .duration(5.0)
                .build();

        lenient().when(sarvamProvider.getName()).thenReturn("SARVAM");
        lenient().when(elevenLabsProvider.getName()).thenReturn("ELEVEN_LABS");
        lenient().when(systemParameterService.getLiveParameter(anyString(), anyString())).thenReturn("60000");
        lenient().when(systemParameterService.getLongParameter(anyString(), anyLong())).thenReturn(60000L);
        
        // Primary fails
        when(sarvamProvider.transcribe(any(File.class), eq("en"))).thenThrow(new RuntimeException("Service Down"));
        // Fallback succeeds for entitled PRO_PLUS user
        User proPlusUser = User.builder()
                .id(1L)
                .planType(PlanType.PRO_PLUS)
                .subscriptionStatus(SubscriptionStatus.ACTIVE)
                .build();
        when(userRepository.findById(1L)).thenReturn(Optional.of(proPlusUser));
        when(elevenLabsProvider.transcribe(any(File.class), eq("en"))).thenReturn(expectedFallback);
        when(userRepository.getReferenceById(1L)).thenReturn(proPlusUser);

        SpeechToTextResult actual = sttService.transcribe(file, "en", 1L, null);

        assertNotNull(actual);
        assertEquals("ELEVEN_LABS", actual.getProvider());
        verify(sttRepository, times(1)).save(any());
    }

    @Test
    void transcribe_proUserWhenSarvamFails_neverFallsBackToElevenLabs() {
        MockMultipartFile file = new MockMultipartFile("file", "test.mp3", "audio/mpeg", new byte[10]);
        User proUser = User.builder()
                .id(1L)
                .planType(PlanType.PRO)
                .subscriptionStatus(SubscriptionStatus.ACTIVE)
                .build();

        lenient().when(sarvamProvider.getName()).thenReturn("SARVAM");
        lenient().when(systemParameterService.getLongParameter(anyString(), anyLong())).thenReturn(60000L);
        when(userRepository.findById(1L)).thenReturn(Optional.of(proUser));
        when(sarvamProvider.transcribe(any(File.class), eq("en"))).thenThrow(new RuntimeException("Sarvam Down"));

        assertThrows(SttException.class, () -> sttService.transcribe(file, "en", 1L, "SARVAM"));
        verifyNoInteractions(elevenLabsProvider);
    }

    @Test
    void transcribe_archivesAudioViaTempPathWithoutBufferingMultipartBytesInHeap() throws Exception {
        MockMultipartFile file = new MockMultipartFile("file", "test.wav", "audio/wav", new byte[]{1, 2, 3, 4}) {
            @Override
            public byte[] getBytes() {
                throw new AssertionError("Must not call multipartFile.getBytes() when temp file already exists on disk");
            }
        };
        User proUser = User.builder()
                .id(1L)
                .planType(PlanType.PRO)
                .subscriptionStatus(SubscriptionStatus.ACTIVE)
                .build();
        SpeechToTextResult expected = SpeechToTextResult.builder()
                .transcript("Hello")
                .provider("SARVAM")
                .duration(1.0)
                .build();

        lenient().when(sarvamProvider.getName()).thenReturn("SARVAM");
        lenient().when(systemParameterService.getLongParameter(anyString(), anyLong())).thenReturn(60000L);
        lenient().when(userRepository.findById(1L)).thenReturn(Optional.of(proUser));
        when(userRepository.getReferenceById(1L)).thenReturn(proUser);
        when(sarvamProvider.transcribe(any(File.class), eq("en"))).thenReturn(expected);
        when(audioStorageService.storeTranscribeAudioFile(eq(1L), any(Path.class), eq("wav")))
                .thenReturn(new AudioStorageService.StoredAudio("https://r2.speakit.local/transcribe-audio/clip.wav", "transcribe-audio/clip.wav", 4L, "audio/wav"));

        SpeechToTextResult actual = sttService.transcribe(file, "en", 1L, "SARVAM");

        assertNotNull(actual);
        verify(audioStorageService, times(1)).storeTranscribeAudioFile(eq(1L), any(Path.class), eq("wav"));
        verify(audioStorageService, never()).storeTranscribeAudio(anyLong(), any(byte[].class), anyString());
    }
}
