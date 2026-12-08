package com.speakit.tts.service;

import com.speakit.billing.entity.PlanType;
import com.speakit.tts.dto.LongFormJobStatusDto;
import com.speakit.tts.dto.TtsRequest;
import com.speakit.tts.repository.TtsHistoryRepository;
import com.speakit.user.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.io.ByteArrayInputStream;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class LongFormSynthesisServiceTest {

    @Mock
    private PollyService pollyService;

    @Mock
    private AudioStorageService audioStorageService;

    @Mock
    private TtsHistoryRepository ttsHistoryRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private PdfProcessingService pdfProcessingService;

    @Mock
    private ElevenLabsService elevenLabsService;

    @Mock
    private SarvamService sarvamService;

    private LongFormSynthesisService longFormSynthesisService;

    @BeforeEach
    void setUp() {
        longFormSynthesisService = new LongFormSynthesisService(
                pollyService,
                audioStorageService,
                ttsHistoryRepository,
                userRepository,
                pdfProcessingService,
                elevenLabsService,
                sarvamService
        );
    }

    @Test
    @DisplayName("Splits text into sentence-aware chunks respecting size boundaries")
    void testTextChunking() {
        String longText = "First sentence here. Second sentence follows. Third sentence wraps up this section.";
        List<String> chunks = longFormSynthesisService.chunkText(longText, 35);

        assertNotNull(chunks);
        assertTrue(chunks.size() >= 2);
        for (String chunk : chunks) {
            assertTrue(chunk.length() <= 50);
        }
    }

    @Test
    @DisplayName("Submitting a long form synthesis job creates an in-memory job tracker")
    void testSubmitJob() throws Exception {
        TtsRequest request = new TtsRequest();
        request.setText("Paragraph one for document synthesis. Paragraph two continues the story.");
        request.setVoiceId("Joanna");
        request.setOutputFormat("mp3");

        when(pollyService.synthesizeSpeech(anyString(), anyString(), anyString(), anyMap()))
                .thenReturn(new ByteArrayInputStream(new byte[]{1, 2, 3, 4}));

        when(audioStorageService.storePdfAudioFile(anyLong(), any(), anyString()))
                .thenReturn(new AudioStorageService.StoredAudio("https://cdn-speakit-audio.mohitur.com/pdf-audio/doc_1.mp3", "pdf-audio/doc_1.mp3", 1024L, "audio/mpeg"));

        LongFormJobStatusDto job = longFormSynthesisService.submitJob(1L, PlanType.PRO, request);

        assertNotNull(job);
        assertNotNull(job.getJobId());
        assertTrue(job.getTotalChunks() >= 1);

        LongFormJobStatusDto status = longFormSynthesisService.getJobStatus(job.getJobId(), 1L);
        assertNotNull(status);
    }

    @Test
    @DisplayName("Submitting with documentToken claims staged text and consumes token")
    void testSubmitJobWithDocumentToken() throws Exception {
        TtsRequest request = new TtsRequest();
        request.setDocumentToken("token-123");
        request.setVoiceId("Joanna");
        request.setOutputFormat("mp3");

        PdfProcessingService.StagedDocument staged = new PdfProcessingService.StagedDocument(
                "token-123",
                1L,
                "Report.pdf",
                "Extracted text from staged document. Another sentence follows for synthesis.",
                10,
                2,
                15,
                System.currentTimeMillis()
        );

        when(pdfProcessingService.claimStagedDocument("token-123", 1L)).thenReturn(staged);
        when(pollyService.synthesizeSpeech(anyString(), anyString(), anyString(), anyMap()))
                .thenReturn(new ByteArrayInputStream(new byte[]{1, 2, 3, 4}));
        when(audioStorageService.storePdfAudioFile(anyLong(), any(), anyString()))
                .thenReturn(new AudioStorageService.StoredAudio("https://cdn-speakit-audio.mohitur.com/pdf-audio/doc_2.mp3", "pdf-audio/doc_2.mp3", 2048L, "audio/mpeg"));

        LongFormJobStatusDto job = longFormSynthesisService.submitJob(1L, PlanType.PRO, request);

        assertNotNull(job);
        assertEquals("Report.pdf", job.getSourceFileName());
        verify(pdfProcessingService).removeStagedDocument("token-123");
    }

    @Test
    @DisplayName("jobRegistry is bounded and does not grow unbounded across repeated jobs")
    @SuppressWarnings("unchecked")
    void testJobRegistryIsBounded() throws Exception {
        when(pollyService.synthesizeSpeech(anyString(), anyString(), anyString(), anyMap()))
                .thenReturn(new ByteArrayInputStream(new byte[]{1, 2, 3}));
        when(audioStorageService.storePdfAudioFile(anyLong(), any(), anyString()))
                .thenReturn(new AudioStorageService.StoredAudio("https://cdn/doc.mp3", "pdf-audio/doc.mp3", 3L, "audio/mpeg"));

        TtsRequest request = new TtsRequest();
        request.setText("Short text.");
        request.setVoiceId("Joanna");
        request.setOutputFormat("mp3");

        for (int i = 0; i < 5_050; i++) {
            longFormSynthesisService.submitJob(1L, PlanType.PRO, request);
        }

        Object registry = org.springframework.test.util.ReflectionTestUtils.getField(longFormSynthesisService, "jobRegistry");
        assertTrue(registry instanceof com.github.benmanes.caffeine.cache.Cache<?, ?>,
                "jobRegistry must be a bounded expiring Caffeine Cache");
        com.github.benmanes.caffeine.cache.Cache<?, ?> cache = (com.github.benmanes.caffeine.cache.Cache<?, ?>) registry;
        cache.cleanUp();
        assertTrue(cache.estimatedSize() <= 5_000, "jobRegistry size must stay bounded <= 5000");
    }

    @Test
    @DisplayName("jobRegistry evicts completed jobs after 1-hour TTL")
    void testJobRegistryEvictsAfterTtl() throws Exception {
        java.util.concurrent.atomic.AtomicLong fakeNanos = new java.util.concurrent.atomic.AtomicLong(0L);
        LongFormSynthesisService timedService = new LongFormSynthesisService(
                pollyService, audioStorageService, ttsHistoryRepository, userRepository,
                pdfProcessingService, elevenLabsService, sarvamService, fakeNanos::get);

        when(pollyService.synthesizeSpeech(anyString(), anyString(), anyString(), anyMap()))
                .thenReturn(new ByteArrayInputStream(new byte[]{1, 2, 3}));
        when(audioStorageService.storePdfAudioFile(anyLong(), any(), anyString()))
                .thenReturn(new AudioStorageService.StoredAudio("https://cdn/doc.mp3", "pdf-audio/doc.mp3", 3L, "audio/mpeg"));

        TtsRequest request = new TtsRequest();
        request.setText("Short text.");
        request.setVoiceId("Joanna");
        request.setOutputFormat("mp3");

        LongFormJobStatusDto job = timedService.submitJob(1L, PlanType.PRO, request);
        assertNotNull(timedService.getJobStatus(job.getJobId(), 1L));

        fakeNanos.addAndGet(java.util.concurrent.TimeUnit.HOURS.toNanos(1) + 1L);
        assertNull(timedService.getJobStatus(job.getJobId(), 1L), "Job must be evicted after 1-hour TTL");
    }

    @Test
    @DisplayName("Streams long-form chunks to temp file and deletes temp file even when upload throws")
    void processJobAsync_streamsToTempFileAndDeletesOnUploadFailure() throws Exception {
        when(pollyService.synthesizeSpeech(anyString(), anyString(), anyString(), anyMap()))
                .thenReturn(new ByteArrayInputStream(new byte[]{1, 2, 3, 4}));

        java.util.concurrent.atomic.AtomicReference<java.nio.file.Path> capturedPath = new java.util.concurrent.atomic.AtomicReference<>();
        when(audioStorageService.storePdfAudioFile(eq(1L), any(java.nio.file.Path.class), eq("mp3"))).thenAnswer(inv -> {
            java.nio.file.Path tempFile = inv.getArgument(1);
            capturedPath.set(tempFile);
            assertTrue(java.nio.file.Files.exists(tempFile), "Temp audio file must exist during upload");
            assertEquals(4L, java.nio.file.Files.size(tempFile));
            throw new java.io.IOException("Simulated R2 upload failure");
        });

        TtsRequest request = new TtsRequest();
        request.setText("First sentence here.");
        request.setVoiceId("Joanna");
        request.setOutputFormat("mp3");

        LongFormJobStatusDto job = longFormSynthesisService.submitJob(1L, PlanType.PRO, request);

        assertNotNull(capturedPath.get(), "LongFormSynthesisService must upload via storePdfAudioFile(Path)");
        assertFalse(java.nio.file.Files.exists(capturedPath.get()), "Temp file must be deleted in finally even on upload failure");
        assertEquals("FAILED", job.getStatus());
    }

    @Test
    @DisplayName("Coerces non-appendable multi-chunk output formats to mp3 to avoid corrupted container headers")
    void submitJob_multiChunkNonAppendableFormat_coercesToMp3() throws Exception {
        when(pollyService.synthesizeSpeech(anyString(), anyString(), anyString(), anyMap()))
                .thenAnswer(inv -> new ByteArrayInputStream(new byte[]{1, 2, 3}));
        when(audioStorageService.storePdfAudioFile(anyLong(), any(), anyString()))
                .thenReturn(new AudioStorageService.StoredAudio("https://cdn/doc.mp3", "pdf-audio/doc.mp3", 6L, "audio/mpeg"));

        String chunkA = "A".repeat(750) + ".";
        String chunkB = "B".repeat(750) + ".";
        TtsRequest request = new TtsRequest();
        request.setText(chunkA + " " + chunkB);
        request.setVoiceId("Joanna");
        request.setOutputFormat("ogg_vorbis");

        LongFormJobStatusDto job = longFormSynthesisService.submitJob(1L, PlanType.PRO, request);

        assertEquals("COMPLETED", job.getStatus());
        verify(pollyService, atLeast(2)).synthesizeSpeech(anyString(), eq("Joanna"), eq("mp3"), anyMap());
        verify(audioStorageService).storePdfAudioFile(eq(1L), any(), eq("mp3"));
    }

    @Test
    @DisplayName("Shared SarvamService voice parser handles composite speaker:lang and fallback defaults")
    void sarvamVoiceParser_handlesCompositeAndDefaultLanguage() {
        var parsed = SarvamService.parseSpeakerAndLanguage("ananya:ta-IN", "hi-IN");
        assertEquals("ananya", parsed.speaker());
        assertEquals("ta-IN", parsed.languageCode());

        var fallback = SarvamService.parseSpeakerAndLanguage("bulbul", "en-IN");
        assertEquals("bulbul", fallback.speaker());
        assertEquals("en-IN", fallback.languageCode());
    }
}
