package com.speakit.tts.service;
import com.speakit.billing.entity.PlanType;
import org.jspecify.annotations.Nullable;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.speakit.tts.exception.SpeechConversionException;
import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.core.ResponseInputStream;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.polly.PollyClient;
import software.amazon.awssdk.services.polly.model.*;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

/**
 * Manages integration with AWS Polly for high-performance text-to-speech synthesis.
 * 
 * Handles:
 * - Initialization of the AWS Polly Client using externalized credentials
 * - In-memory caching of available voices to reduce external API latency
 * - Enforcement of Standard vs. Neural engine constraints based on user subscription
 * - Streaming audio data back to the caller efficiently
 */
@Service
@Slf4j
public class PollyService implements SpeechProvider {

    @Value("${aws.accessKeyId}")
    private String accessKeyId;

    @Value("${aws.secretKey}")
    private String secretKey;

    @Value("${aws.region}")
    private String region;

    private static final String VOICES_CACHE_KEY = "voices";

    private PollyClient pollyClient;
    private final Cache<String, List<Voice>> voiceCache = Caffeine.newBuilder()
            .expireAfterWrite(24, TimeUnit.HOURS)
            .maximumSize(1)
            .build();
    private volatile List<Voice> lastKnownVoices = List.of();

    /**
     * Initializes the PollyClient upon service creation using injected AWS credentials.
     */
    @PostConstruct
    public void init() {
        pollyClient = PollyClient.builder()
                .region(Region.of(region))
                .credentialsProvider(StaticCredentialsProvider.create(
                        AwsBasicCredentials.create(accessKeyId, secretKey)
                ))
                .build();
    }

    @Override
    public boolean supports(String engineName) {
        return "polly".equalsIgnoreCase(engineName);
    }

    @Override
    public InputStream synthesizeSpeech(String text, String voiceId, String outputFormat, @Nullable Map<String, Object> additionalParams) {
        PlanType planType = null;
        if (additionalParams != null && additionalParams.get("planType") instanceof PlanType pt) {
            planType = pt;
        }

        // Use provided engine if present, otherwise negotiate
        Engine engine = (additionalParams != null && additionalParams.containsKey("engine")) 
                ? (Engine) additionalParams.get("engine") 
                : getBestEngineForVoice(voiceId, planType);
        
        log.info("Speech Synthesis: Using {} engine for voice={}", engine, voiceId);
        return synthesize(text, voiceId, outputFormat, engine);
    }

    /**
     * Legacy/Helper method for simple synthesis.
     * Negotiates the best available engine (Neural/Standard).
     */
    public InputStream synthesizeSpeech(String text, String voiceId, String outputFormat) {
        return synthesizeSpeech(text, voiceId, outputFormat, null);
    }

    /**
     * Centralized logic to determine the best available engine for a voice.
     * Prioritizes NEURAL for quality, but falls back to STANDARD if the user's
     * plan does not support high-cost engines.
     */
    public Engine getBestEngineForVoice(String voiceId, @Nullable PlanType planType) {
        List<Voice> voices = getRawAvailableVoices();
        Voice voice = voices.stream()
                .filter(v -> v.id().toString().equalsIgnoreCase(voiceId) || v.name().equalsIgnoreCase(voiceId))
                .findFirst()
                .orElse(null);

        // Security check: Only PRO/PRO_PLUS/ENTERPRISE users can use NEURAL
        boolean isExplicitFreePlan = (planType == PlanType.FREE);
        boolean isPremiumPlan = planType != null && (
                planType == PlanType.PRO || 
                planType == PlanType.PRO_PLUS || 
                planType == PlanType.ENTERPRISE
        );

        if (voice != null) {
            // Check if the voice supports standard engine. If not, it requires a premium plan.
            if (!voice.supportedEngines().contains(Engine.STANDARD)) {
                if (isExplicitFreePlan) {
                    throw new SpeechConversionException("Voice '" + voiceId + "' requires a premium subscription (Neural engine only).");
                }
                return Engine.NEURAL;
            }
            
            // If the voice supports neural and user has premium plan, use neural for best quality
            if (isPremiumPlan && voice.supportedEngines().contains(Engine.NEURAL)) {
                return Engine.NEURAL;
            }
        }

        return Engine.STANDARD;
    }

    /**
     * Internal method that executes the physical request to the AWS Polly API.
     */
    private InputStream synthesize(String text, String voiceId, String outputFormat, Engine engine) {
        VoiceId pollyVoiceId = VoiceId.fromValue(voiceId);
        if (pollyVoiceId == null || pollyVoiceId == VoiceId.UNKNOWN_TO_SDK_VERSION) {
            // Check case-insensitive match against available voices
            List<Voice> voices = getRawAvailableVoices();
            Voice matched = voices.stream()
                    .filter(v -> v.id().toString().equalsIgnoreCase(voiceId) || v.name().equalsIgnoreCase(voiceId))
                    .findFirst()
                    .orElse(null);
            if (matched != null) {
                pollyVoiceId = matched.id();
            } else {
                throw new IllegalArgumentException("Unknown or unsupported Polly voice: " + voiceId);
            }
        }

        SynthesizeSpeechRequest request = SynthesizeSpeechRequest.builder()
                .text(text)
                .voiceId(pollyVoiceId)
                .outputFormat(OutputFormat.fromValue(outputFormat))
                .engine(engine)
                .build();

        try {
            ResponseInputStream<SynthesizeSpeechResponse> responseStream =
                    pollyClient.synthesizeSpeech(request);

            SynthesizeSpeechResponse response = responseStream.response();

            if (response == null || response.requestCharacters() == null) {
                throw new SpeechConversionException("Invalid Polly response for voice=" + voiceId);
            }

            return responseStream;

        } catch (Exception e) {
            log.error("Polly synthesis failed [voice={}, engine={}]", voiceId, engine, e);
            throw new SpeechConversionException("Polly synthesis failed [voice=" + voiceId + ", engine=" + engine + "]");
        }
    }

    /**
     * Retrieves the list of supported voices from AWS Polly.
     * Implements a time-based cache to avoid rate limits and reduce latency.
     * 
     * @return A list of Voice objects representing the available options
     */
    @Override
    public List<Map<String, Object>> getAvailableVoices() {
        return getAvailableVoices(null);
    }

    /**
     * Overloaded method to retrieve voices matching plan access.
     * Non-premium plans filter out neural-only voices.
     */
    public List<Map<String, Object>> getAvailableVoices(@Nullable PlanType planType) {
        List<Voice> rawVoices = getRawAvailableVoices();
        
        boolean isPremiumPlan = planType != null && (
                planType == PlanType.PRO || 
                planType == PlanType.PRO_PLUS || 
                planType == PlanType.ENTERPRISE
        );
        
        List<Voice> filteredVoices;
        if (!isPremiumPlan) {
            filteredVoices = rawVoices.stream()
                    .filter(v -> v.supportedEngines().contains(Engine.STANDARD))
                    .toList();
        } else {
            filteredVoices = rawVoices;
        }
        
        return mapVoices(filteredVoices);
    }

    private List<Map<String, Object>> mapVoices(List<Voice> voices) {
        List<Map<String, Object>> mappedVoices = new ArrayList<>();
        for (Voice v : voices) {
            Map<String, Object> map = new HashMap<>();
            map.put("id", v.id().toString());
            map.put("name", v.name());
            map.put("gender", v.genderAsString());
            map.put("languageCode", v.languageCodeAsString());
            map.put("languageName", v.languageName());
            map.put("engine", v.supportedEngines().contains(Engine.NEURAL) ? "neural" : "standard");
            map.put("isNeural", v.supportedEngines().contains(Engine.NEURAL));
            map.put("isStandard", v.supportedEngines().contains(Engine.STANDARD));
            map.put("isElevenLabs", false);
            map.put("isSarvam", false);
            mappedVoices.add(map);
        }
        return mappedVoices;
    }

    public List<Voice> getRawAvailableVoices() {
        List<Voice> voices = voiceCache.get(VOICES_CACHE_KEY, key -> {
            try {
                DescribeVoicesRequest request = DescribeVoicesRequest.builder().build();
                List<Voice> fetched = pollyClient.describeVoices(request).voices();
                lastKnownVoices = fetched != null ? fetched : List.of();
                log.info("Polly voices cache updated. Found {} voices.", lastKnownVoices.size());
                return lastKnownVoices;
            } catch (Exception e) {
                log.error("Failed to fetch voices from Polly", e);
                return null;
            }
        });
        return voices != null ? voices : lastKnownVoices;
    }
}
