package com.speakit.tts.controller;

import com.speakit.stt.entity.SpeechToTextRequest;
import com.speakit.stt.repository.LiveSessionTurnRepository;
import org.jspecify.annotations.Nullable;
import com.speakit.stt.repository.SpeechToTextRequestRepository;
import com.speakit.tts.dto.TtsHistoryDto;
import com.speakit.tts.repository.TtsHistoryRepository;
import com.speakit.tts.service.AudioStorageService;
import com.speakit.tts.service.PollyService;
import com.speakit.tts.service.ElevenLabsService;
import com.speakit.tts.service.SarvamService;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.InputStreamResource;
import org.springframework.data.web.PagedModel;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.io.InputStream;
import java.net.URI;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * REST controller for retrieving user-specific analytics, audio streaming, and history management.
 */
@RestController
@RequestMapping("/api/history")
@RequiredArgsConstructor
@Slf4j
public class HistoryController {

    private final TtsHistoryRepository ttsHistoryRepository;
    private final SpeechToTextRequestRepository speechToTextRequestRepository;
    private final LiveSessionTurnRepository liveSessionTurnRepository;
    private final AudioStorageService audioStorageService;
    private final PollyService pollyService;
    private final ElevenLabsService elevenLabsService;
    private final SarvamService sarvamService;

    @GetMapping
    public ResponseEntity<PagedModel<TtsHistoryDto>> getHistory(
            HttpServletRequest request,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "ALL") String type
    ) {
        Long userId = (Long) request.getAttribute("userId");
        if (userId == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }

        String filterType = (type != null) ? type.trim().toUpperCase() : "ALL";
        var pageable = com.speakit.shared.util.PaginationUtils.boundedPageRequest(page, size);

        if ("TTS".equals(filterType) || "TRANSLATE".equals(filterType)) {
            Page<TtsHistoryDto> historyPage = ttsHistoryRepository
                    .findRecentHistoryByUserId(userId, pageable)
                    .map(this::mapTtsToDto);
            return ResponseEntity.ok(new PagedModel<>(historyPage));
        }

        if ("LIVE".equals(filterType) || "LIVE_CHAT".equals(filterType)) {
            Page<TtsHistoryDto> livePage = speechToTextRequestRepository
                    .findLiveHistoryByUserId(userId, pageable)
                    .map(this::mapSttToDto);
            return ResponseEntity.ok(new PagedModel<>(livePage));
        }

        if ("STT".equals(filterType) || "TRANSCRIBE".equals(filterType)) {
            Page<TtsHistoryDto> sttPage = speechToTextRequestRepository
                    .findSttOnlyHistoryByUserId(userId, pageable)
                    .map(this::mapSttToDto);
            return ResponseEntity.ok(new PagedModel<>(sttPage));
        }

        // "ALL": Paginate combined TTS and STT records via SQL UNION ALL before hydrating DTOs
        Page<TtsHistoryRepository.UnifiedHistoryEntryProjection> keysPage = ttsHistoryRepository
                .findUnifiedHistoryByUserId(userId, pageable);

        List<Long> ttsIds = keysPage.getContent().stream()
                .filter(entry -> "TTS".equals(entry.getSourceType()))
                .map(TtsHistoryRepository.UnifiedHistoryEntryProjection::getRecordId)
                .toList();
        List<Long> sttIds = keysPage.getContent().stream()
                .filter(entry -> "STT".equals(entry.getSourceType()))
                .map(TtsHistoryRepository.UnifiedHistoryEntryProjection::getRecordId)
                .toList();

        Map<Long, com.speakit.tts.entity.TtsHistory> ttsById = ttsIds.isEmpty()
                ? Collections.emptyMap()
                : ttsHistoryRepository.findAllByIdInAndUserId(ttsIds, userId).stream()
                        .collect(Collectors.toMap(com.speakit.tts.entity.TtsHistory::getId, Function.identity()));
        Map<Long, SpeechToTextRequest> sttById = sttIds.isEmpty()
                ? Collections.emptyMap()
                : speechToTextRequestRepository.findAllByIdInAndUserId(sttIds, userId).stream()
                        .collect(Collectors.toMap(SpeechToTextRequest::getId, Function.identity()));

        List<TtsHistoryDto> pagedItems = new ArrayList<>(keysPage.getNumberOfElements());
        for (var entry : keysPage.getContent()) {
            if ("TTS".equals(entry.getSourceType())) {
                var tts = ttsById.get(entry.getRecordId());
                if (tts != null) pagedItems.add(mapTtsToDto(tts));
            } else {
                var stt = sttById.get(entry.getRecordId());
                if (stt != null) pagedItems.add(mapSttToDto(stt));
            }
        }

        Page<TtsHistoryDto> unifiedPage = new PageImpl<>(pagedItems, PageRequest.of(page, size), keysPage.getTotalElements());
        return ResponseEntity.ok(new PagedModel<>(unifiedPage));
    }

    private boolean isLiveSession(SpeechToTextRequest stt) {
        if (stt == null) return false;
        if ("conversation".equalsIgnoreCase(stt.getProcessingMode())) return true;
        if ("LIVE".equalsIgnoreCase(stt.getProvider())) return true;
        String title = stt.getOriginalFilename();
        if (title != null && (title.toLowerCase().contains("live conversation") || title.toLowerCase().contains("live session"))) {
            return true;
        }
        String transcript = stt.getTranscript();
        if (transcript != null && (transcript.contains("↳ [") || transcript.contains("[Speaker") || transcript.contains("[Person"))) {
            return true;
        }
        return false;
    }

    private TtsHistoryDto mapTtsToDto(com.speakit.tts.entity.TtsHistory history) {
        String resolvedAudioUrl = history.getAudioUrl();
        if (history.getStorageKey() != null) {
            resolvedAudioUrl = audioStorageService.buildPublicUrl(history.getStorageKey());
        }
        return TtsHistoryDto.builder()
                .id(history.getId())
                .voiceId(history.getVoiceId())
                .voiceName(history.getVoiceName())
                .voiceType(history.getVoiceType())
                .outputFormat(history.getOutputFormat())
                .characterCount(history.getCharacterCount())
                .textSnippet(history.getTextSnippet())
                .fullText(history.getFullText() != null ? history.getFullText() : history.getTextSnippet())
                .audioUrl(resolvedAudioUrl)
                .createdAt(history.getCreatedAt())
                .engineType("TTS")
                .status("SUCCESS")
                .build();
    }

    private TtsHistoryDto mapSttToDto(SpeechToTextRequest stt) {
        String transcript = stt.getTranscript() != null ? stt.getTranscript().trim() : "";
        String title = stt.getOriginalFilename() != null ? stt.getOriginalFilename() : "Audio Transcription";

        String snippet = transcript;
        if (snippet.length() > 75) {
            snippet = snippet.substring(0, 75) + "...";
        }
        if (snippet.isEmpty()) {
            snippet = title;
        }

        boolean live = isLiveSession(stt);
        String displayName = title;
        if (!live) {
            if ("SARVAM".equalsIgnoreCase(stt.getProvider())) {
                displayName = "Sarvam Saaras";
            } else if (stt.getProvider() != null) {
                displayName = stt.getProvider();
            }
        }

        int charCount = stt.getTranscriptLength() != null && stt.getTranscriptLength() > 0
                ? stt.getTranscriptLength()
                : transcript.length();

        String resolvedSttUrl = stt.getAudioUrl();
        if (resolvedSttUrl == null && stt.getStorageKey() != null) {
            resolvedSttUrl = audioStorageService.buildPublicUrl(stt.getStorageKey());
        }

        return TtsHistoryDto.builder()
                .id(stt.getId())
                .sessionId(stt.getSessionId())
                .voiceId(stt.getLanguage() != null ? stt.getLanguage() : "hi-IN")
                .voiceName(displayName)
                .voiceType(live ? "LIVE" : "STT")
                .outputFormat("wav")
                .characterCount(charCount)
                .textSnippet(snippet)
                .fullText(transcript)
                .audioUrl(resolvedSttUrl)
                .createdAt(stt.getUpdatedAt() != null ? stt.getUpdatedAt() : stt.getCreatedAt())
                .engineType(live ? "LIVE" : "STT")
                .transliteration(stt.getTransliteration())
                .mode(stt.getProcessingMode() != null ? stt.getProcessingMode() : "transcribe")
                .filename(title)
                .status(stt.getStatus() != null ? stt.getStatus() : "SUCCESS")
                .build();
    }

    /**
     * Streams or redirects to the audio file for a given history item.
     * Enforces ownership authorization before streaming.
     */
    @GetMapping("/{id}/audio")
    public ResponseEntity<?> getHistoryAudio(
            HttpServletRequest request,
            @PathVariable Long id
    ) {
        Long userId = (Long) request.getAttribute("userId");
        if (userId == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }

        var ttsOpt = ttsHistoryRepository.findByIdAndUserId(id, userId);
        com.speakit.tts.entity.TtsHistory ttsHistory = ttsOpt.orElse(null);
        String storageKey;
        String audioUrl;
        String outputFormat;

        if (ttsHistory != null) {
            storageKey = ttsHistory.getStorageKey();
            audioUrl = ttsHistory.getAudioUrl();
            outputFormat = ttsHistory.getOutputFormat();
        } else {
            var sttOpt = speechToTextRequestRepository.findByIdAndUserId(id, userId);
            if (sttOpt.isEmpty()) {
                return ResponseEntity.status(HttpStatus.NOT_FOUND).build();
            }
            var stt = sttOpt.get();
            storageKey = stt.getStorageKey();
            audioUrl = stt.getAudioUrl();
            outputFormat = inferAudioFormat(storageKey, audioUrl, stt.getOriginalFilename());
        }

        // 1. If storageKey exists, always build and redirect to latest canonical Cloudflare R2 CDN URL
        if (storageKey != null) {
            String cdnUrl = audioStorageService.buildPublicUrl(storageKey);
            if (cdnUrl != null && cdnUrl.startsWith("http")) {
                return ResponseEntity.status(HttpStatus.FOUND)
                        .location(URI.create(cdnUrl))
                        .build();
            }
        } else if (audioUrl != null && audioUrl.startsWith("http") && !audioUrl.contains("speakit.com")) {
            return ResponseEntity.status(HttpStatus.FOUND)
                    .location(URI.create(audioUrl))
                    .build();
        }

        // 2. Stream audio from storage (R2 or local fallback disk)
        try {
            InputStream audioStream = audioStorageService.getAudioInputStream(storageKey, audioUrl);
            if (audioStream == null && ttsHistory != null) {
                // Self-Healing On-Demand Synthesis Fallback for legacy TTS history items without storage
                audioStream = resynthesizeAudio(ttsHistory);
            }
            if (audioStream == null) {
                return ResponseEntity.status(HttpStatus.NOT_FOUND).build();
            }

            MediaType mediaType = getMediaType(outputFormat);
            return ResponseEntity.ok()
                    .contentType(mediaType)
                    .header(HttpHeaders.CACHE_CONTROL, "private, max-age=31536000, immutable")
                    .body(new InputStreamResource(audioStream));
        } catch (Exception e) {
            log.error("Failed to stream audio for history ID {} (user {}): {}", id, userId, e.getMessage());
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }

    /**
     * Resynthesizes audio on-demand for older history records where audio files were not stored,
     * saving it to storage so subsequent plays are instant.
     */
    private @Nullable InputStream resynthesizeAudio(com.speakit.tts.entity.TtsHistory history) {
        try {
            String text = history.getFullText() != null ? history.getFullText() : history.getTextSnippet();
            if (text == null || text.trim().isEmpty()) return null;

            String voiceId = history.getVoiceId();
            String format = history.getOutputFormat() != null ? history.getOutputFormat() : "mp3";
            InputStream stream = null;

            if ("NATURAL".equalsIgnoreCase(history.getVoiceType()) && elevenLabsService != null) {
                stream = elevenLabsService.synthesizeSpeech(text, voiceId);
            } else if ("INDIAN".equalsIgnoreCase(history.getVoiceType()) && sarvamService != null) {
                stream = sarvamService.synthesizeSpeech(text, voiceId, "hi-IN", 1.0, 22050);
            } else if (pollyService != null) {
                software.amazon.awssdk.services.polly.model.Engine engine = 
                        "NEURAL".equalsIgnoreCase(history.getVoiceType()) ? 
                        software.amazon.awssdk.services.polly.model.Engine.NEURAL : 
                        software.amazon.awssdk.services.polly.model.Engine.STANDARD;
                stream = pollyService.synthesizeSpeech(text, voiceId, format, java.util.Map.of("engine", engine));
            }

            if (stream == null) return null;
            byte[] bytes = stream.readAllBytes();

            try {
                Long ownerId = history.getUser() != null ? history.getUser().getId() : 0L;
                var stored = audioStorageService.storeAudio(ownerId, bytes, format);
                history.setAudioUrl(stored.url());
                history.setStorageKey(stored.storageKey());
                ttsHistoryRepository.save(history);
            } catch (Exception e) {
                log.warn("Failed to persist on-demand synthesized audio for history {}: {}", history.getId(), e.getMessage());
            }

            return new java.io.ByteArrayInputStream(bytes);
        } catch (Exception e) {
            log.error("On-demand synthesis failed for history ID {}: {}", history.getId(), e.getMessage());
            return null;
        }
    }

    @DeleteMapping("/delete")
    public ResponseEntity<Void> deleteSelected(
            HttpServletRequest request,
            @RequestBody @jakarta.validation.constraints.Size(max = 100, message = "Maximum 100 items can be deleted at once") List<Long> ids,
            @RequestParam(required = false, defaultValue = "ALL") String type
    ) {
        Long userId = (Long) request.getAttribute("userId");
        if (userId == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }

        String filterType = (type != null) ? type.trim().toUpperCase() : "ALL";
        java.time.OffsetDateTime now = java.time.OffsetDateTime.now(java.time.ZoneOffset.UTC);

        if (!"STT".equals(filterType)) {
            ttsHistoryRepository.softDeleteAllByIdInAndUserId(ids, userId, now);
        }

        if (!"TTS".equals(filterType)) {
            if (liveSessionTurnRepository != null) {
                liveSessionTurnRepository.softDeleteAllByRequestIdInAndUserId(ids, userId, now);
            }
            speechToTextRequestRepository.softDeleteAllByIdInAndUserId(ids, userId, now);
        }

        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/clear-all")
    public ResponseEntity<Void> clearAll(
            HttpServletRequest request,
            @RequestParam(required = false, defaultValue = "ALL") String type
    ) {
        Long userId = (Long) request.getAttribute("userId");
        if (userId == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }

        String filterType = (type != null) ? type.trim().toUpperCase() : "ALL";
        java.time.OffsetDateTime now = java.time.OffsetDateTime.now(java.time.ZoneOffset.UTC);

        if (!"STT".equals(filterType)) {
            ttsHistoryRepository.softDeleteAllByUserId(userId, now);
        }

        if (!"TTS".equals(filterType)) {
            if (liveSessionTurnRepository != null) {
                liveSessionTurnRepository.softDeleteAllByUserId(userId, now);
            }
            speechToTextRequestRepository.softDeleteAllByUserId(userId, now);
        }

        return ResponseEntity.noContent().build();
    }

    private String inferAudioFormat(@Nullable String storageKey, @Nullable String audioUrl, @Nullable String originalFilename) {
        for (String candidate : new String[]{storageKey, audioUrl, originalFilename}) {
            if (candidate != null && candidate.contains(".")) {
                String clean = candidate.contains("?") ? candidate.substring(0, candidate.indexOf('?')) : candidate;
                int dot = clean.lastIndexOf('.');
                if (dot >= 0 && dot < clean.length() - 1) {
                    return clean.substring(dot + 1);
                }
            }
        }
        return "mp3";
    }

    private MediaType getMediaType(String format) {
        if (format == null) return MediaType.parseMediaType("audio/mpeg");
        return switch (format.toLowerCase()) {
            case "mp3" -> MediaType.parseMediaType("audio/mpeg");
            case "ogg", "ogg_vorbis" -> MediaType.parseMediaType("audio/ogg");
            case "pcm", "wav", "wave" -> MediaType.parseMediaType("audio/wav");
            case "webm" -> MediaType.parseMediaType("audio/webm");
            case "m4a" -> MediaType.parseMediaType("audio/mp4");
            default -> MediaType.APPLICATION_OCTET_STREAM;
        };
    }
}
