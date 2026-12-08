package com.speakit.tts.controller;

import com.speakit.stt.entity.SpeechToTextRequest;
import com.speakit.stt.repository.LiveSessionTurnRepository;
import com.speakit.stt.repository.SpeechToTextRequestRepository;
import com.speakit.tts.dto.TtsHistoryDto;
import com.speakit.tts.entity.TtsHistory;
import com.speakit.tts.repository.TtsHistoryRepository;
import com.speakit.tts.service.AudioStorageService;
import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.core.io.Resource;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.web.PagedModel;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.io.ByteArrayInputStream;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class HistoryControllerTest {

    @Mock
    private TtsHistoryRepository ttsHistoryRepository;

    @Mock
    private SpeechToTextRequestRepository speechToTextRequestRepository;

    @Mock
    private LiveSessionTurnRepository liveSessionTurnRepository;

    @Mock
    private AudioStorageService audioStorageService;

    @Mock
    private HttpServletRequest httpRequest;

    private HistoryController historyController;

    private final Long userId = 42L;

    @BeforeEach
    void setUp() {
        historyController = new HistoryController(
                ttsHistoryRepository,
                speechToTextRequestRepository,
                liveSessionTurnRepository,
                audioStorageService
        );
        when(httpRequest.getAttribute("userId")).thenReturn(userId);
    }

    @Test
    void testGetHistory_All_MergesTtsAndStt() {
        LocalDateTime now = LocalDateTime.now();
        TtsHistory ttsItem = TtsHistory.builder()
                .id(1L)
                .voiceId("Joanna")
                .voiceName("Joanna")
                .voiceType("NEURAL")
                .characterCount(25)
                .textSnippet("Hello from TTS")
                .createdAt(now.minusHours(1))
                .build();

        SpeechToTextRequest sttItem = SpeechToTextRequest.builder()
                .id(2L)
                .provider("SARVAM")
                .language("hi-IN")
                .transcript("नमस्ते दुनिया")
                .transliteration("namaste duniya")
                .processingMode("transcribe")
                .transcriptLength(12)
                .status("SUCCESS")
                .createdAt(now)
                .build();

        TtsHistoryRepository.UnifiedHistoryEntryProjection sttEntry = mock(TtsHistoryRepository.UnifiedHistoryEntryProjection.class);
        when(sttEntry.getSourceType()).thenReturn("STT");
        when(sttEntry.getRecordId()).thenReturn(2L);
        TtsHistoryRepository.UnifiedHistoryEntryProjection ttsEntry = mock(TtsHistoryRepository.UnifiedHistoryEntryProjection.class);
        when(ttsEntry.getSourceType()).thenReturn("TTS");
        when(ttsEntry.getRecordId()).thenReturn(1L);

        when(ttsHistoryRepository.findUnifiedHistoryByUserId(eq(userId), any(PageRequest.class)))
                .thenReturn(new PageImpl<>(List.of(sttEntry, ttsEntry)));
        when(ttsHistoryRepository.findAllByIdInAndUserId(eq(List.of(1L)), eq(userId)))
                .thenReturn(List.of(ttsItem));
        when(speechToTextRequestRepository.findAllByIdInAndUserId(eq(List.of(2L)), eq(userId)))
                .thenReturn(List.of(sttItem));

        ResponseEntity<PagedModel<TtsHistoryDto>> response = historyController.getHistory(httpRequest, 0, 10, "ALL");

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        List<TtsHistoryDto> items = response.getBody().getContent().stream().toList();
        assertEquals(2, items.size());

        // STT was created 'now', TTS was created 'now - 1h', so STT should come first
        assertEquals("STT", items.get(0).getEngineType());
        assertEquals("नमस्ते दुनिया", items.get(0).getFullText());
        assertEquals("namaste duniya", items.get(0).getTransliteration());
        assertEquals("Sarvam Saaras", items.get(0).getVoiceName());

        assertEquals("TTS", items.get(1).getEngineType());
        assertEquals("Hello from TTS", items.get(1).getTextSnippet());
    }

    @Test
    void testGetHistory_TtsOnly() {
        TtsHistory ttsItem = TtsHistory.builder()
                .id(1L)
                .voiceId("Joanna")
                .voiceName("Joanna")
                .voiceType("NEURAL")
                .characterCount(25)
                .textSnippet("Hello from TTS")
                .createdAt(LocalDateTime.now())
                .build();

        when(ttsHistoryRepository.findRecentHistoryByUserId(eq(userId), any(PageRequest.class)))
                .thenReturn(new PageImpl<>(List.of(ttsItem)));

        ResponseEntity<PagedModel<TtsHistoryDto>> response = historyController.getHistory(httpRequest, 0, 10, "TTS");

        assertEquals(HttpStatus.OK, response.getStatusCode());
        List<TtsHistoryDto> items = response.getBody().getContent().stream().toList();
        assertEquals(1, items.size());
        assertEquals("TTS", items.get(0).getEngineType());
        verify(speechToTextRequestRepository, never()).findByUserIdOrderByCreatedAtDesc(any(), any());
    }

    @Test
    void testGetHistory_SttOnly() {
        SpeechToTextRequest sttItem = SpeechToTextRequest.builder()
                .id(2L)
                .provider("SARVAM")
                .language("hi-IN")
                .transcript("नमस्ते")
                .status("SUCCESS")
                .createdAt(LocalDateTime.now())
                .build();

        when(speechToTextRequestRepository.findSttOnlyHistoryByUserId(eq(userId), any(PageRequest.class)))
                .thenReturn(new PageImpl<>(List.of(sttItem)));

        ResponseEntity<PagedModel<TtsHistoryDto>> response = historyController.getHistory(httpRequest, 0, 10, "STT");

        assertEquals(HttpStatus.OK, response.getStatusCode());
        List<TtsHistoryDto> items = response.getBody().getContent().stream().toList();
        assertEquals(1, items.size());
        assertEquals("STT", items.get(0).getEngineType());
        verify(ttsHistoryRepository, never()).findRecentHistoryByUserId(any(), any());
    }

    @Test
    void testDeleteSelected_All_SoftDeletesRowsAndRetainsR2Objects() {
        List<Long> ids = List.of(1L, 2L);

        ResponseEntity<Void> response = historyController.deleteSelected(httpRequest, ids, "ALL");

        assertEquals(HttpStatus.NO_CONTENT, response.getStatusCode());
        verify(ttsHistoryRepository).softDeleteAllByIdInAndUserId(eq(ids), eq(userId), any());
        verify(liveSessionTurnRepository).softDeleteAllByRequestIdInAndUserId(eq(ids), eq(userId), any());
        verify(speechToTextRequestRepository).softDeleteAllByIdInAndUserId(eq(ids), eq(userId), any());
        verifyNoInteractions(audioStorageService);
    }

    @Test
    void testClearAll_All_SoftDeletesRowsAndRetainsR2Objects() {
        ResponseEntity<Void> response = historyController.clearAll(httpRequest, "ALL");

        assertEquals(HttpStatus.NO_CONTENT, response.getStatusCode());
        verify(ttsHistoryRepository).softDeleteAllByUserId(eq(userId), any());
        verify(liveSessionTurnRepository).softDeleteAllByUserId(eq(userId), any());
        verify(speechToTextRequestRepository).softDeleteAllByUserId(eq(userId), any());
        verifyNoInteractions(audioStorageService);
    }

    @Test
    void testGetHistoryAudio_setsPrivateCacheControlHeader() throws Exception {
        TtsHistory history = TtsHistory.builder()
                .id(15L)
                .storageKey("translate-audio/u_42_tts.mp3")
                .audioUrl("/uploads/translate-audio/u_42_tts.mp3")
                .outputFormat("mp3")
                .build();
        when(ttsHistoryRepository.findByIdAndUserId(15L, userId)).thenReturn(Optional.of(history));
        when(audioStorageService.getAudioInputStream("translate-audio/u_42_tts.mp3", "/uploads/translate-audio/u_42_tts.mp3"))
                .thenReturn(new ByteArrayInputStream("TTS_BYTES".getBytes()));

        ResponseEntity<?> response = historyController.getHistoryAudio(httpRequest, 15L);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertEquals("private, max-age=31536000, immutable",
                response.getHeaders().getFirst(HttpHeaders.CACHE_CONTROL));
    }

    @Test
    void testGetHistoryAudio_fallsBackToLocalSttAudioForOwner_andRejectsNonOwner() throws Exception {
        SpeechToTextRequest sttRecord = SpeechToTextRequest.builder()
                .id(99L)
                .storageKey("transcribe-audio/u_42_memo.wav")
                .audioUrl("/uploads/transcribe-audio/u_42_memo.wav")
                .originalFilename("memo.wav")
                .build();
        when(ttsHistoryRepository.findByIdAndUserId(99L, userId)).thenReturn(Optional.empty());
        when(speechToTextRequestRepository.findByIdAndUserId(99L, userId)).thenReturn(Optional.of(sttRecord));
        when(audioStorageService.getAudioInputStream("transcribe-audio/u_42_memo.wav", "/uploads/transcribe-audio/u_42_memo.wav"))
                .thenReturn(new ByteArrayInputStream("STT_WAV_BYTES".getBytes()));

        ResponseEntity<?> ownerResp = historyController.getHistoryAudio(httpRequest, 99L);

        assertEquals(HttpStatus.OK, ownerResp.getStatusCode());
        assertEquals("private, max-age=31536000, immutable",
                ownerResp.getHeaders().getFirst(HttpHeaders.CACHE_CONTROL));
        assertArrayEquals("STT_WAV_BYTES".getBytes(), ((Resource) ownerResp.getBody()).getContentAsByteArray());

        HttpServletRequest otherRequest = mock(HttpServletRequest.class);
        when(otherRequest.getAttribute("userId")).thenReturn(777L);
        when(ttsHistoryRepository.findByIdAndUserId(99L, 777L)).thenReturn(Optional.empty());
        when(speechToTextRequestRepository.findByIdAndUserId(99L, 777L)).thenReturn(Optional.empty());

        ResponseEntity<?> nonOwnerResp = historyController.getHistoryAudio(otherRequest, 99L);
        assertEquals(HttpStatus.NOT_FOUND, nonOwnerResp.getStatusCode());
    }

    @Test
    void testGetHistoryAudio_streamsAuthenticatedBytesEvenWhenPublicUrlExists_neverRedirects() throws Exception {
        TtsHistory history = TtsHistory.builder()
                .id(16L)
                .storageKey("translate-audio/u_42_private.mp3")
                .audioUrl("https://pub-r2.example.com/translate-audio/u_42_private.mp3")
                .outputFormat("mp3")
                .build();
        when(ttsHistoryRepository.findByIdAndUserId(16L, userId)).thenReturn(Optional.of(history));
        lenient().when(audioStorageService.buildPublicUrl("translate-audio/u_42_private.mp3"))
                .thenReturn("https://pub-r2.example.com/translate-audio/u_42_private.mp3");
        when(audioStorageService.getAudioInputStream("translate-audio/u_42_private.mp3",
                "https://pub-r2.example.com/translate-audio/u_42_private.mp3"))
                .thenReturn(new ByteArrayInputStream("PRIVATE_BYTES".getBytes()));

        ResponseEntity<?> response = historyController.getHistoryAudio(httpRequest, 16L);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNull(response.getHeaders().getLocation(), "Must not redirect to unsigned CDN URL");
        assertEquals("private, max-age=31536000, immutable",
                response.getHeaders().getFirst(HttpHeaders.CACHE_CONTROL));
        assertArrayEquals("PRIVATE_BYTES".getBytes(), ((Resource) response.getBody()).getContentAsByteArray());
    }

    @Test
    void testGetHistoryAudio_whenStoredAudioMissing_returnsNotFoundWithoutResynthesis() throws Exception {
        TtsHistory history = TtsHistory.builder()
                .id(17L)
                .voiceType("NATURAL")
                .voiceId("el-voice")
                .fullText("Expensive legacy text")
                .outputFormat("mp3")
                .build();
        when(ttsHistoryRepository.findByIdAndUserId(17L, userId)).thenReturn(Optional.of(history));
        when(audioStorageService.getAudioInputStream(null, null)).thenReturn(null);

        ResponseEntity<?> response = historyController.getHistoryAudio(httpRequest, 17L);

        assertEquals(HttpStatus.NOT_FOUND, response.getStatusCode());
        verify(ttsHistoryRepository, never()).save(any());
    }
}
