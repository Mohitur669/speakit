package com.speakit.tts.controller;

import com.speakit.shared.aspect.RateLimitAction;
import com.speakit.shared.aspect.RateLimited;
import com.speakit.shared.exception.BusinessException;
import com.speakit.tts.dto.TtsRequest;
import com.speakit.billing.entity.PlanType;
import com.speakit.billing.entity.SubscriptionStatus;
import com.speakit.tts.service.TtsService;
import com.speakit.tts.service.AudioStorageService;
import com.speakit.tts.service.ElevenLabsService;
import com.speakit.tts.service.PollyService;
import com.speakit.tts.service.SarvamService;
import com.speakit.billing.service.SubscriptionService;
import com.speakit.shared.util.Sanitizer;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.InputStreamResource;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import software.amazon.awssdk.services.polly.model.Engine;

import java.io.IOException;
import java.io.InputStream;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.*;

import com.speakit.user.repository.UserRepository;
import java.security.Principal;

/**
 * Controller for Text-to-Speech operations including buffered and streaming synthesis,
 * usage tracking, and voice metadata retrieval.
 */
@RestController
@RequestMapping("/api/tts")
@Slf4j
public class TtsController {

    private static final int AUDIO_TOOL_CHAR_COST = 500;

    private final PollyService pollyService;
    private final ElevenLabsService elevenLabsService;
    private final SarvamService sarvamService;
    private final TtsService ttsService;
    private final SubscriptionService subscriptionService;
    private final UserRepository userRepository;
    private final AudioStorageService audioStorageService;
    private final com.speakit.tts.service.LongFormSynthesisService longFormSynthesisService;
    private final com.speakit.tts.service.PdfProcessingService pdfProcessingService;

    public TtsController(
            PollyService pollyService,
            ElevenLabsService elevenLabsService,
            SarvamService sarvamService,
            TtsService ttsService,
            SubscriptionService subscriptionService,
            UserRepository userRepository,
            AudioStorageService audioStorageService,
            @org.springframework.beans.factory.annotation.Autowired(required = false) com.speakit.tts.service.LongFormSynthesisService longFormSynthesisService,
            @org.springframework.beans.factory.annotation.Autowired(required = false) com.speakit.tts.service.PdfProcessingService pdfProcessingService
    ) {
        this.pollyService = pollyService;
        this.elevenLabsService = elevenLabsService;
        this.sarvamService = sarvamService;
        this.ttsService = ttsService;
        this.subscriptionService = subscriptionService;
        this.userRepository = userRepository;
        this.audioStorageService = audioStorageService;
        this.longFormSynthesisService = longFormSynthesisService;
        this.pdfProcessingService = pdfProcessingService;
    }

    private Long resolveUserId(HttpServletRequest request, Principal principal) {
        Long userId = (Long) request.getAttribute("userId");
        if (userId != null) {
            return userId;
        }
        if (principal != null && principal.getName() != null) {
            var userOpt = userRepository.findByUsername(principal.getName());
            if (userOpt.isPresent()) {
                var user = userOpt.get();
                request.setAttribute("userId", user.getId());
                request.setAttribute("planType", user.getPlanType());
                request.setAttribute("subscriptionStatus", user.getSubscriptionStatus());
                request.setAttribute("planExpiry", user.getPlanExpiry());
                return user.getId();
            }
        }
        return null;
    }

    @RateLimited(action = RateLimitAction.TTS)
    @PostMapping("/synthesize")
    @SuppressWarnings("TaintFlow")
    public ResponseEntity<byte[]> synthesize(@Valid @RequestBody TtsRequest request, HttpServletRequest httpRequest, Principal principal) {
        Long userId = resolveUserId(httpRequest, principal);
        PlanType planType = (PlanType) httpRequest.getAttribute("planType");
        SubscriptionStatus status = (SubscriptionStatus) httpRequest.getAttribute("subscriptionStatus");
        LocalDateTime expiry = (LocalDateTime) httpRequest.getAttribute("planExpiry");

        try {
            ttsService.validatePlanAccess(planType, status, expiry, request, userId);
        } catch (RuntimeException e) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(e.getMessage().getBytes());
        }

        // plan access validation is already throwing RuntimeException, which is good.

        int reservedChars = (request.getText() != null && userId != null) ? request.getText().trim().length() : 0;

        try {
            String sanitizedText = Sanitizer.sanitize(request.getText());
            if (sanitizedText == null || sanitizedText.isEmpty()) {
                throw new BusinessException("Text content is required.");
            }

            int maxChars = subscriptionService.getMaxCharacters(planType, status, expiry);

            if (sanitizedText.length() > maxChars) {
                throw new BusinessException("Character limit exceeded for your plan (" + maxChars + " characters).");
            }

            String sanitizedVoiceId = Sanitizer.sanitize(request.getVoiceId());
            String sanitizedOutputFormat = Sanitizer.sanitize(request.getOutputFormat());

            PlanType effectivePlan = subscriptionService.getEffectivePlan(planType, status, expiry);
            InputStream audioStream;
            String effectiveVoiceType;
            if (request.isElevenLabs()) {
                // noinspection TaintFlow
                // Pass voiceStyle for optional v4 emotion-directed synthesis
                audioStream = elevenLabsService.synthesizeSpeech(sanitizedText, sanitizedVoiceId, request.getVoiceStyle());
                effectiveVoiceType = "NATURAL";
            } else if (request.isSarvam()) {
                String speaker = sanitizedVoiceId;
                String langCode = request.getLanguageCode();
                
                if (sanitizedVoiceId.contains(":")) {
                    String[] parts = sanitizedVoiceId.split(":");
                    speaker = parts[0];
                    langCode = parts[1];
                }

                audioStream = sarvamService.synthesizeSpeech(
                        sanitizedText, 
                        speaker, 
                        langCode, 
                        request.getPace(), 
                        request.getSamplingRate()
                );
                effectiveVoiceType = "INDIAN";
            } else {
                // Security: Pass effectivePlan (respecting expiry/status) to negotiate authorized engine
                Engine engine;
                try {
                    engine = pollyService.getBestEngineForVoice(sanitizedVoiceId, effectivePlan);
                } catch (com.speakit.tts.exception.SpeechConversionException e) {
                    ttsService.refundMonthlyQuota(userId, reservedChars);
                    return ResponseEntity.status(HttpStatus.FORBIDDEN).body(e.getMessage().getBytes());
                }
                log.info("Negotiated Engine: {} for User: {} (EffectivePlan: {})", engine, userId, effectivePlan);
                
                audioStream = pollyService.synthesizeSpeech(
                        sanitizedText, 
                        sanitizedVoiceId, 
                        sanitizedOutputFormat, 
                        Map.of("engine", engine)
                );
                effectiveVoiceType = engine.toString();
            }

            // noinspection TaintFlow
            byte[] audioBytes = audioStream.readAllBytes();

            // Store synthesized audio in Cloudflare R2 / local fallback for on-demand streaming
            String audioUrl = null;
            String storageKey = null;
            try {
                var storedAudio = audioStorageService.storeAudio(userId, audioBytes, sanitizedOutputFormat);
                audioUrl = storedAudio.url();
                storageKey = storedAudio.storageKey();
            } catch (Exception e) {
                log.warn("Failed to store audio in R2/storage for user {}: {}", userId, e.getMessage());
            }

            ttsService.recordHistory(userId, sanitizedVoiceId, request.getVoiceName(), effectiveVoiceType, sanitizedOutputFormat, sanitizedText.length(), sanitizedText, audioUrl, storageKey, false);

            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(getMediaType(sanitizedOutputFormat));
            headers.setContentDisposition(ContentDisposition.attachment().filename("speech." + sanitizedOutputFormat).build());

            // noinspection TaintFlow
            return new ResponseEntity<>(audioBytes, headers, HttpStatus.OK);

        } catch (BusinessException e) {
            ttsService.refundMonthlyQuota(userId, reservedChars);
            throw e;
        } catch (IllegalArgumentException e) {
            ttsService.refundMonthlyQuota(userId, reservedChars);
            log.warn("Invalid TTS parameter for user {}: {}", userId, e.getMessage());
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(("Bad request: " + e.getMessage()).getBytes());
        } catch (Exception e) {
            ttsService.refundMonthlyQuota(userId, reservedChars);
            log.error("TTS failed for user {}: {}", userId, e.getMessage());
            // Security Fix: Do not return raw e.getMessage() to prevent information disclosure
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body("Speech synthesis failed. Please try again or contact support.".getBytes());
        }
    }

    @RateLimited(action = RateLimitAction.TTS)
    @PostMapping("/synthesize-stream")
    public ResponseEntity<?> synthesizeStream(@Valid @RequestBody TtsRequest request, HttpServletRequest httpRequest, Principal principal) {
        Long userId = resolveUserId(httpRequest, principal);
        PlanType planType = (PlanType) httpRequest.getAttribute("planType");
        SubscriptionStatus status = (SubscriptionStatus) httpRequest.getAttribute("subscriptionStatus");
        LocalDateTime expiry = (LocalDateTime) httpRequest.getAttribute("planExpiry");

        try {
            ttsService.validatePlanAccess(planType, status, expiry, request, userId);
        } catch (RuntimeException e) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(e.getMessage());
        }

        int reservedChars = (request.getText() != null && userId != null) ? request.getText().trim().length() : 0;

        try {
            String sanitizedText = Sanitizer.sanitize(request.getText());
            if (sanitizedText == null || sanitizedText.isEmpty()) {
                ttsService.refundMonthlyQuota(userId, reservedChars);
                return ResponseEntity.status(HttpStatus.BAD_REQUEST).body("Text content is required.");
            }

            int maxChars = subscriptionService.getMaxCharacters(planType, status, expiry);

            if (sanitizedText.length() > maxChars) {
                ttsService.refundMonthlyQuota(userId, reservedChars);
                return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                        .body("Character limit exceeded for your plan (" + maxChars + " characters).");
            }

            String sanitizedVoiceId = Sanitizer.sanitize(request.getVoiceId());
            String sanitizedOutputFormat = Sanitizer.sanitize(request.getOutputFormat());

            if (request.isElevenLabs() || request.isSarvam()) {
                ttsService.refundMonthlyQuota(userId, reservedChars);
                return synthesize(request, httpRequest, principal);
            }

            PlanType effectivePlan = subscriptionService.getEffectivePlan(planType, status, expiry);

            // Security: Negotiate engine based on effective plan (respecting expiry/status)
            Engine engine;
            try {
                engine = pollyService.getBestEngineForVoice(sanitizedVoiceId, effectivePlan);
            } catch (com.speakit.tts.exception.SpeechConversionException e) {
                ttsService.refundMonthlyQuota(userId, reservedChars);
                return ResponseEntity.status(HttpStatus.FORBIDDEN).body(e.getMessage());
            }
            log.info("Negotiated Stream Engine: {} for User: {} (EffectivePlan: {})", engine, userId, effectivePlan);

            InputStream stream = pollyService.synthesizeSpeech(
                    sanitizedText,
                    sanitizedVoiceId,
                    sanitizedOutputFormat,
                    Map.of("engine", engine)
            );

            // Use centralized logic to determine engine for accurate history/cost tracking
            String effectiveVoiceType = engine.toString();

            ttsService.recordHistory(userId, sanitizedVoiceId, request.getVoiceName(), effectiveVoiceType, sanitizedOutputFormat, sanitizedText.length(), sanitizedText, null, null, false);

            return ResponseEntity.ok()
                    .contentType(getMediaType(sanitizedOutputFormat))
                    .body(new InputStreamResource(stream));
        } catch (IllegalArgumentException e) {
            ttsService.refundMonthlyQuota(userId, reservedChars);
            log.warn("Invalid streaming TTS parameter for user {}: {}", userId, e.getMessage());
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body("Bad request: " + e.getMessage());
        } catch (Exception e) {
            ttsService.refundMonthlyQuota(userId, reservedChars);
            log.error("Streaming TTS failed for user {}: {}", userId, e.getMessage());
            // Security Fix: Prevent info disclosure
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body("Streaming conversion failed. Please try again later.");
        }
    }

    @GetMapping("/usage")
    public ResponseEntity<Map<String, Object>> getUsage(HttpServletRequest httpRequest, Principal principal) {
        Long userId = resolveUserId(httpRequest, principal);
        PlanType planType = (PlanType) httpRequest.getAttribute("planType");
        SubscriptionStatus status = (SubscriptionStatus) httpRequest.getAttribute("subscriptionStatus");
        LocalDateTime expiry = (LocalDateTime) httpRequest.getAttribute("planExpiry");

        PlanType effectivePlan = subscriptionService.getEffectivePlan(planType, status, expiry);
        Map<String, Object> usage = new HashMap<>();
        usage.put("plan", effectivePlan.name());

        if (userId != null) {
            LocalDateTime todayStart = LocalDateTime.now().truncatedTo(ChronoUnit.DAYS);
            long count = ttsService.countRecentHistory(userId, todayStart);
            usage.put("dailyCount", count);
            
            usage.put("dailyLimit", subscriptionService.getDailySynthesisLimit(planType, status, expiry));

            LocalDateTime monthStart = LocalDateTime.now().withDayOfMonth(1).truncatedTo(ChronoUnit.DAYS);
            long charsUsed = ttsService.sumCharactersUsed(userId, monthStart);
            usage.put("charactersUsed", charsUsed);
            usage.put("characterLimit", subscriptionService.getMonthlyCharacterLimit(effectivePlan));
            usage.put("maxCharsPerRequest", subscriptionService.getMaxCharacters(planType, status, expiry));
        }

        return ResponseEntity.ok(usage);
    }

    @RateLimited
    @GetMapping("/usage/analytics")
    public ResponseEntity<com.speakit.tts.dto.UsageAnalyticsDto> getUsageAnalytics(HttpServletRequest httpRequest, Principal principal) {
        Long userId = resolveUserId(httpRequest, principal);
        PlanType planType = (PlanType) httpRequest.getAttribute("planType");
        SubscriptionStatus status = (SubscriptionStatus) httpRequest.getAttribute("subscriptionStatus");
        LocalDateTime planExpiry = (LocalDateTime) httpRequest.getAttribute("planExpiry");
        if (userId == null) {
            return ResponseEntity.status(org.springframework.http.HttpStatus.UNAUTHORIZED).build();
        }
        com.speakit.tts.dto.UsageAnalyticsDto analytics = ttsService.getUsageAnalytics(userId, planType, status, planExpiry);
        return ResponseEntity.ok(analytics);
    }

    @RateLimited
    @GetMapping("/voices")
    public ResponseEntity<List<Map<String, Object>>> getVoices(HttpServletRequest httpRequest, Principal principal) {
        resolveUserId(httpRequest, principal);
        PlanType planType = (PlanType) httpRequest.getAttribute("planType");
        SubscriptionStatus status = (SubscriptionStatus) httpRequest.getAttribute("subscriptionStatus");
        LocalDateTime expiry = (LocalDateTime) httpRequest.getAttribute("planExpiry");
        PlanType effectivePlan = subscriptionService.getEffectivePlan(planType, status, expiry);
        List<Map<String, Object>> allVoices = new ArrayList<>();

        pollyService.getAvailableVoices(effectivePlan).forEach(v -> {
            allVoices.add(v);
        });

        if (subscriptionService.canUseElevenLabs(planType, status, expiry)) {
            allVoices.addAll(elevenLabsService.getAvailableVoices());
        }

        if (subscriptionService.canUseSarvam(planType, status, expiry)) {
            allVoices.addAll(sarvamService.getAvailableVoices());
        }

        return ResponseEntity.ok(allVoices);
    }

    @RateLimited
    @PostMapping(value = "/audio-isolation", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<?> isolateAudio(
            @RequestParam("file") MultipartFile file,
            HttpServletRequest httpRequest,
            Principal principal
    ) {
        Long userId = resolveUserId(httpRequest, principal);
        PlanType planType = (PlanType) httpRequest.getAttribute("planType");
        SubscriptionStatus status = (SubscriptionStatus) httpRequest.getAttribute("subscriptionStatus");
        LocalDateTime expiry = (LocalDateTime) httpRequest.getAttribute("planExpiry");
        PlanType effectivePlan = subscriptionService.getEffectivePlan(planType, status, expiry);
        if (effectivePlan == PlanType.FREE) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(Map.of("error", "Audio Isolation requires Pro plan or higher"));
        }

        if (file == null || file.isEmpty()) {
            return ResponseEntity.badRequest().body(Map.of("error", "Audio file must not be empty"));
        }

        boolean quotaReserved = false;
        try {
            enforceMonthlyQuota(userId, planType, status, expiry, AUDIO_TOOL_CHAR_COST);
            quotaReserved = true;
            byte[] cleanBytes = elevenLabsService.isolateAudio(file.getBytes(), file.getOriginalFilename());
            var stored = audioStorageService.storeAudio(userId, cleanBytes, "mp3");
            return ResponseEntity.ok(Map.of(
                    "status", "SUCCESS",
                    "audioUrl", stored.url(),
                    "sizeBytes", cleanBytes.length
            ));
        } catch (IllegalStateException e) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("error", e.getMessage()));
        } catch (IOException e) {
            if (quotaReserved) {
                ttsService.refundMonthlyQuota(userId, AUDIO_TOOL_CHAR_COST);
            }
            log.error("IO failure isolating audio for user {}", userId, e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("error", "Audio isolation failed. Please try again later."));
        } catch (RuntimeException e) {
            if (quotaReserved) {
                ttsService.refundMonthlyQuota(userId, AUDIO_TOOL_CHAR_COST);
            }
            log.error("Failed to isolate audio for user {}", userId, e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("error", "Audio isolation failed. Please try again later."));
        }
    }

    @RateLimited
    @PostMapping(value = "/speech-to-speech", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<?> speechToSpeech(
            @RequestParam("file") MultipartFile file,
            @RequestParam("voiceId") String voiceId,
            HttpServletRequest httpRequest,
            Principal principal
    ) {
        Long userId = resolveUserId(httpRequest, principal);
        PlanType planType = (PlanType) httpRequest.getAttribute("planType");
        SubscriptionStatus status = (SubscriptionStatus) httpRequest.getAttribute("subscriptionStatus");
        LocalDateTime expiry = (LocalDateTime) httpRequest.getAttribute("planExpiry");
        PlanType effectivePlan = subscriptionService.getEffectivePlan(planType, status, expiry);
        if (effectivePlan.getRank() < PlanType.PRO_PLUS.getRank()) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(Map.of("error", "Voice Changer / Speech-to-Speech requires Pro Plus or Enterprise plan"));
        }

        if (file == null || file.isEmpty()) {
            return ResponseEntity.badRequest().body(Map.of("error", "Audio file must not be empty"));
        }

        boolean quotaReserved = false;
        try {
            enforceMonthlyQuota(userId, planType, status, expiry, AUDIO_TOOL_CHAR_COST);
            quotaReserved = true;
            byte[] revoicedBytes = elevenLabsService.speechToSpeech(file.getBytes(), file.getOriginalFilename(), voiceId);
            var stored = audioStorageService.storeAudio(userId, revoicedBytes, "mp3");
            return ResponseEntity.ok(Map.of(
                    "status", "SUCCESS",
                    "audioUrl", stored.url(),
                    "voiceId", voiceId,
                    "sizeBytes", revoicedBytes.length
            ));
        } catch (IllegalStateException e) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("error", e.getMessage()));
        } catch (IOException e) {
            if (quotaReserved) {
                ttsService.refundMonthlyQuota(userId, AUDIO_TOOL_CHAR_COST);
            }
            log.error("IO failure during speech-to-speech for user {}", userId, e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("error", "Speech-to-Speech conversion failed. Please try again later."));
        } catch (RuntimeException e) {
            if (quotaReserved) {
                ttsService.refundMonthlyQuota(userId, AUDIO_TOOL_CHAR_COST);
            }
            log.error("Failed to convert speech-to-speech for user {}", userId, e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("error", "Speech-to-Speech conversion failed. Please try again later."));
        }
    }

    @RateLimited
    @PostMapping("/sound-effects")
    public ResponseEntity<?> generateSoundEffect(
            @RequestBody Map<String, Object> payload,
            HttpServletRequest httpRequest,
            Principal principal
    ) {
        Long userId = resolveUserId(httpRequest, principal);
        PlanType planType = (PlanType) httpRequest.getAttribute("planType");
        SubscriptionStatus status = (SubscriptionStatus) httpRequest.getAttribute("subscriptionStatus");
        LocalDateTime expiry = (LocalDateTime) httpRequest.getAttribute("planExpiry");
        PlanType effectivePlan = subscriptionService.getEffectivePlan(planType, status, expiry);
        if (effectivePlan.getRank() < PlanType.PRO_PLUS.getRank()) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(Map.of("error", "Sound Effects Generator requires Pro Plus or Enterprise plan"));
        }

        String prompt = (String) payload.get("prompt");
        if (prompt == null || prompt.isBlank()) {
            return ResponseEntity.badRequest().body(Map.of("error", "Prompt is required"));
        }

        Double duration = null;
        if (payload.get("durationSeconds") instanceof Number n) {
            duration = n.doubleValue();
        }

        int billableChars = Math.max(AUDIO_TOOL_CHAR_COST, prompt.trim().length());
        boolean quotaReserved = false;
        try {
            enforceMonthlyQuota(userId, planType, status, expiry, billableChars);
            quotaReserved = true;
            byte[] sfxBytes = elevenLabsService.generateSoundEffect(prompt, duration);
            var stored = audioStorageService.storeAudio(userId, sfxBytes, "mp3");
            return ResponseEntity.ok(Map.of(
                    "status", "SUCCESS",
                    "audioUrl", stored.url(),
                    "prompt", prompt,
                    "sizeBytes", sfxBytes.length
            ));
        } catch (IllegalStateException e) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("error", e.getMessage()));
        } catch (IOException | RuntimeException e) {
            if (quotaReserved) {
                ttsService.refundMonthlyQuota(userId, billableChars);
            }
            log.error("Failed to generate sound effects for user {}", userId, e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("error", "Sound Effects generation failed. Please try again later."));
        }
    }

    // MARK: - Long-Form Document & Audiobook Synthesis (Phase 3.1)
    @RateLimited(action = RateLimitAction.TTS)
    @PostMapping(value = "/documents/analyze", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<?> analyzeDocument(
            @RequestParam("file") MultipartFile file,
            HttpServletRequest httpRequest,
            Principal principal
    ) {
        Long userId = resolveUserId(httpRequest, principal);
        PlanType planType = (PlanType) httpRequest.getAttribute("planType");
        SubscriptionStatus status = (SubscriptionStatus) httpRequest.getAttribute("subscriptionStatus");
        LocalDateTime expiry = (LocalDateTime) httpRequest.getAttribute("planExpiry");

        if (userId == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }

        if (!subscriptionService.hasDocumentSynthesis(planType, status, expiry)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(Map.of("error", "Document Synthesis is not enabled for your subscription plan."));
        }

        if (pdfProcessingService == null) {
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                    .body(Map.of("error", "Document processing service is temporarily unavailable."));
        }

        try {
            PlanType effectivePlan = subscriptionService.getEffectivePlan(planType, status, expiry);
            com.speakit.tts.dto.DocumentAnalysisDto analysis = pdfProcessingService.analyzeAndStage(file, userId, effectivePlan);
            return ResponseEntity.ok(analysis);
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        } catch (RuntimeException e) {
            log.error("Failed to analyze PDF document for user {}", userId, e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("error", "Failed to process document. Please try again later."));
        }
    }

    @RateLimited(action = RateLimitAction.TTS)
    @PostMapping(value = "/jobs/document", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<?> submitDocumentJob(
            @RequestParam("file") MultipartFile file,
            @RequestParam(value = "voiceId", defaultValue = "Joanna") String voiceId,
            @RequestParam(value = "outputFormat", defaultValue = "mp3") String outputFormat,
            @RequestParam(value = "title", required = false) String title,
            @RequestParam(value = "isElevenLabs", defaultValue = "false") boolean isElevenLabs,
            @RequestParam(value = "isSarvam", defaultValue = "false") boolean isSarvam,
            @RequestParam(value = "languageCode", required = false) String languageCode,
            @RequestParam(value = "voiceStyle", required = false) String voiceStyle,
            HttpServletRequest httpRequest,
            Principal principal
    ) {
        Long userId = resolveUserId(httpRequest, principal);
        PlanType planType = (PlanType) httpRequest.getAttribute("planType");
        SubscriptionStatus status = (SubscriptionStatus) httpRequest.getAttribute("subscriptionStatus");
        LocalDateTime expiry = (LocalDateTime) httpRequest.getAttribute("planExpiry");

        if (userId == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }

        if (!subscriptionService.hasDocumentSynthesis(planType, status, expiry)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(Map.of("error", "Document Synthesis is not enabled for your subscription plan."));
        }

        if (pdfProcessingService == null || longFormSynthesisService == null) {
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                    .body(Map.of("error", "Document synthesis service is temporarily unavailable."));
        }

        int reservedChars = 0;
        try {
            TtsRequest request = new TtsRequest();
            request.setSourceFileName(file.getOriginalFilename());
            request.setTitle(title != null && !title.isBlank() ? title : file.getOriginalFilename());
            request.setVoiceId(voiceId);
            request.setOutputFormat(outputFormat);
            request.setElevenLabs(isElevenLabs);
            request.setSarvam(isSarvam);
            request.setLanguageCode(languageCode);
            request.setVoiceStyle(voiceStyle);

            PlanType effectivePlan = validateLongFormEntitlement(userId, planType, status, expiry, request);
            com.speakit.tts.dto.DocumentAnalysisDto analysis = pdfProcessingService.analyzeAndStage(file, userId, effectivePlan);
            enforceMonthlyQuota(userId, planType, status, expiry, analysis.getCharacterCount());
            reservedChars = analysis.getCharacterCount();
            request.setDocumentToken(analysis.getDocumentToken());

            com.speakit.tts.dto.LongFormJobStatusDto job = longFormSynthesisService.submitJob(userId, effectivePlan, request);
            return ResponseEntity.ok(job);
        } catch (IllegalStateException | com.speakit.tts.exception.SpeechConversionException e) {
            ttsService.refundMonthlyQuota(userId, reservedChars);
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("error", e.getMessage()));
        } catch (IllegalArgumentException e) {
            ttsService.refundMonthlyQuota(userId, reservedChars);
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        } catch (RuntimeException e) {
            ttsService.refundMonthlyQuota(userId, reservedChars);
            log.error("Failed to submit document synthesis job for user {}", userId, e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("error", "Failed to submit document job. Please try again later."));
        }
    }

    @RateLimited(action = RateLimitAction.TTS)
    @PostMapping("/jobs")
    public ResponseEntity<?> submitLongFormJob(
            @Valid @RequestBody TtsRequest request,
            HttpServletRequest httpRequest,
            Principal principal) {
        Long userId = resolveUserId(httpRequest, principal);
        PlanType planType = (PlanType) httpRequest.getAttribute("planType");
        SubscriptionStatus status = (SubscriptionStatus) httpRequest.getAttribute("subscriptionStatus");
        LocalDateTime expiry = (LocalDateTime) httpRequest.getAttribute("planExpiry");

        if (userId == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }

        if (!subscriptionService.hasDocumentSynthesis(planType, status, expiry)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(Map.of("error", "Long-Form Synthesis is not enabled for your subscription plan."));
        }

        if (longFormSynthesisService == null) {
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                    .body(Map.of("error", "Long-form synthesis service is temporarily unavailable."));
        }

        int reservedChars = 0;
        try {
            PlanType effectivePlan = validateLongFormEntitlement(userId, planType, status, expiry, request);
            int requestedChars = resolveLongFormRequestedChars(userId, request);
            enforceMonthlyQuota(userId, planType, status, expiry, requestedChars);
            reservedChars = requestedChars;
            com.speakit.tts.dto.LongFormJobStatusDto job = longFormSynthesisService.submitJob(userId, effectivePlan, request);
            return ResponseEntity.ok(job);
        } catch (IllegalStateException | com.speakit.tts.exception.SpeechConversionException e) {
            ttsService.refundMonthlyQuota(userId, reservedChars);
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("error", e.getMessage()));
        } catch (IllegalArgumentException e) {
            ttsService.refundMonthlyQuota(userId, reservedChars);
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        } catch (RuntimeException e) {
            ttsService.refundMonthlyQuota(userId, reservedChars);
            log.error("Failed to submit long-form job for user {}", userId, e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("error", "Failed to submit long-form job. Please try again later."));
        }
    }

    private int resolveLongFormRequestedChars(Long userId, TtsRequest request) {
        if (request.getDocumentToken() != null && !request.getDocumentToken().isBlank()) {
            if (pdfProcessingService == null) {
                throw new IllegalArgumentException("Document processing service is temporarily unavailable.");
            }
            var staged = pdfProcessingService.claimStagedDocument(request.getDocumentToken(), userId);
            if (staged == null) {
                throw new IllegalArgumentException("Invalid or expired document token. Please re-upload your document.");
            }
            return staged.text() != null ? staged.text().length() : 0;
        }
        return (request.getText() != null) ? request.getText().trim().length() : 0;
    }

    /**
     * Validates voice/provider entitlement and daily synthesis limits for long-form jobs,
     * returning the resolved effective plan (falling back to FREE when expired/inactive).
     */
    private PlanType validateLongFormEntitlement(Long userId, PlanType planType, SubscriptionStatus status, LocalDateTime expiry, TtsRequest request) {
        PlanType effectivePlan = subscriptionService.getEffectivePlan(planType, status, expiry);
        String voiceId = request.getVoiceId() != null ? Sanitizer.sanitize(request.getVoiceId()) : "Joanna";

        boolean usesElevenLabs = request.isElevenLabs() ||
                (elevenLabsService != null && voiceId != null && elevenLabsService.getAvailableVoices().stream().anyMatch(v -> voiceId.equals(v.get("id"))));
        if (usesElevenLabs) {
            if (!subscriptionService.canUseElevenLabs(planType, status, expiry)) {
                throw new IllegalStateException("International AI voices require an active Pro Plus subscription.");
            }
        } else {
            boolean usesSarvam = request.isSarvam() ||
                    (voiceId != null && (voiceId.toLowerCase().contains("bulbul") || voiceId.toLowerCase().contains("sarvam")));
            if (usesSarvam) {
                if (!subscriptionService.canUseSarvam(planType, status, expiry)) {
                    throw new IllegalStateException("Indian AI voices require an active Pro subscription.");
                }
            } else {
                pollyService.getBestEngineForVoice(voiceId, effectivePlan);
            }
        }

        try {
            subscriptionService.validateSynthesisLimit(userId, planType, status, expiry);
        } catch (RuntimeException e) {
            throw new IllegalStateException(e.getMessage(), e);
        }
        return effectivePlan;
    }

    private void enforceMonthlyQuota(Long userId, PlanType planType, SubscriptionStatus status, LocalDateTime expiry, int requestedChars) {
        ttsService.consumeMonthlyQuota(userId, requestedChars, planType, status, expiry);
    }

    @GetMapping("/jobs/{jobId}")
    public ResponseEntity<com.speakit.tts.dto.LongFormJobStatusDto> getLongFormJobStatus(
            @PathVariable String jobId,
            HttpServletRequest httpRequest,
            Principal principal) {
        Long userId = resolveUserId(httpRequest, principal);
        com.speakit.tts.dto.LongFormJobStatusDto job = longFormSynthesisService.getJobStatus(jobId, userId);
        if (job == null) {
            return ResponseEntity.notFound().build();
        }
        return ResponseEntity.ok(job);
    }

    private MediaType getMediaType(String format) {
        if (format == null) return MediaType.APPLICATION_OCTET_STREAM;
        return switch (format.toLowerCase()) {
            case "mp3" -> MediaType.parseMediaType("audio/mpeg");
            case "ogg", "ogg_vorbis" -> MediaType.parseMediaType("audio/ogg");
            case "pcm" -> MediaType.parseMediaType("audio/wave");
            default -> MediaType.APPLICATION_OCTET_STREAM;
        };
    }
}
