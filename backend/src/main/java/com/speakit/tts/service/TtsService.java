package com.speakit.tts.service;

import com.speakit.billing.service.SubscriptionService;
import org.jspecify.annotations.Nullable;

import com.speakit.tts.dto.TtsRequest;
import com.speakit.billing.entity.PlanType;
import com.speakit.billing.entity.SubscriptionStatus;
import com.speakit.stt.entity.SpeechToTextRequest;
import com.speakit.stt.repository.SpeechToTextRequestRepository;
import com.speakit.tts.entity.TtsHistory;
import com.speakit.tts.repository.TtsHistoryRepository;
import com.speakit.user.repository.UserRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
@Slf4j
public class TtsService {

    private final SubscriptionService subscriptionService;
    private final TtsHistoryRepository ttsHistoryRepository;
    private final UserRepository userRepository;

    @Autowired(required = false)
    private SpeechToTextRequestRepository speechToTextRequestRepository;

    public TtsService(
            SubscriptionService subscriptionService,
            TtsHistoryRepository ttsHistoryRepository,
            UserRepository userRepository) {
        this.subscriptionService = subscriptionService;
        this.ttsHistoryRepository = ttsHistoryRepository;
        this.userRepository = userRepository;
    }

    @Transactional
    public void recordHistory(Long userId, String voiceId, String voiceName, String voiceType, String format, int charCount, String text) {
        recordHistory(userId, voiceId, voiceName, voiceType, format, charCount, text, null, null, true);
    }

    @Transactional
    public @Nullable TtsHistory recordHistory(Long userId, String voiceId, String voiceName, String voiceType, String format, int charCount, String text, String audioUrl, String storageKey) {
        return recordHistory(userId, voiceId, voiceName, voiceType, format, charCount, text, audioUrl, storageKey, true);
    }

    @Transactional
    public @Nullable TtsHistory recordHistory(Long userId, String voiceId, String voiceName, String voiceType, String format, int charCount, String text, String audioUrl, String storageKey, boolean incrementLedger) {
        try {
            if (userId != null) {
                String snippet = (text != null && text.length() > 100) ? text.substring(0, 100) : (text != null ? text : "");
                TtsHistory history = TtsHistory.builder()
                        .user(userRepository.getReferenceById(userId))
                        .voiceId(voiceId != null ? voiceId : "unknown")
                        .voiceName(voiceName)
                        .voiceType(voiceType != null ? voiceType : "STANDARD")
                        .outputFormat(format != null ? format : "mp3")
                        .characterCount(charCount)
                        .textSnippet(snippet)
                        .fullText(text)
                        .audioUrl(audioUrl)
                        .storageKey(storageKey)
                        .build();
                TtsHistory saved = ttsHistoryRepository.save(history);

                // Atomically increment the usage ledger when not already reserved at pre-flight
                if (incrementLedger && charCount > 0) {
                    userRepository.incrementTtsCharsUsed(userId, charCount, LocalDate.now().withDayOfMonth(1));
                }

                return saved;
            }
        } catch (Exception e) {
            log.warn("Failed to record TTS history, proceeding anyway", e);
        }
        return null;
    }

    public void validatePlanAccess(PlanType planType, SubscriptionStatus status, LocalDateTime expiry, TtsRequest request, Long userId) {
        if (request.isElevenLabs() && !subscriptionService.canUseElevenLabs(planType, status, expiry)) {
            throw new RuntimeException("International AI voices require a Pro Plus subscription.");
        }

        if (request.isSarvam() && !subscriptionService.canUseSarvam(planType, status, expiry)) {
            throw new RuntimeException("Indian AI voices require a PRO subscription.");
        }

        subscriptionService.validateSynthesisLimit(userId, planType, status, expiry);

        if (userId != null) {
            int requestedChars = (request != null && request.getText() != null) ? request.getText().trim().length() : 0;
            consumeMonthlyQuota(userId, requestedChars, planType, status, expiry);
        }
    }

    /**
     * Atomically reserves monthly TTS character quota in PostgreSQL before calling paid providers.
     */
    public void consumeMonthlyQuota(Long userId, int requestedChars, PlanType planType, SubscriptionStatus status, LocalDateTime expiry) {
        if (userId == null) {
            return;
        }
        LocalDate currentMonth = LocalDate.now().withDayOfMonth(1);
        LocalDateTime monthStart = currentMonth.atStartOfDay();
        if (requestedChars <= 0) {
            long usedChars = sumCharactersUsed(userId, monthStart);
            subscriptionService.validateMonthlyCharacterQuota(usedChars, 0, planType, status, expiry);
            return;
        }

        PlanType effectivePlan = subscriptionService.getEffectivePlan(planType, status, expiry);
        int monthlyLimit = subscriptionService.getMonthlyCharacterLimit(effectivePlan);
        int updated = userRepository.tryConsumeTtsChars(userId, requestedChars, monthlyLimit, currentMonth);
        if (updated == 0) {
            long usedChars = sumCharactersUsed(userId, monthStart);
            subscriptionService.validateMonthlyCharacterQuota(usedChars, requestedChars, planType, status, expiry);
            if (userRepository.findUsageLedgerById(userId).isPresent()) {
                long remaining = Math.max(0L, monthlyLimit - usedChars);
                throw new IllegalStateException("Monthly character limit of " + monthlyLimit
                        + " characters exceeded (" + usedChars + " used, " + remaining + " remaining). Please upgrade your plan.");
            }
        }
    }

    public long countRecentHistory(Long userId, LocalDateTime since) {
        return ttsHistoryRepository.countRecentByUserId(userId, since);
    }

    /**
     * Returns the total characters consumed by the user this billing month.
     *
     * <p>Reads from the write-forward usage ledger columns on the users table —
     * NOT from history rows — so deleting history entries never affects this value.
     * Auto-resets to 0 when a new calendar month is detected (via usageMonth comparison).
     */
    public long sumCharactersUsed(Long userId, LocalDateTime since) {
        LocalDate currentMonth = LocalDate.now().withDayOfMonth(1);

        return userRepository.findUsageLedgerById(userId)
                .map(ledger -> {
                    // If the stored month is behind the current month, the counters
                    // belong to the previous month — treat them as 0 for this month.
                    if (ledger.getUsageMonth().isBefore(currentMonth)) {
                        return 0L;
                    }
                    return ledger.getTtsChars() + ledger.getSttChars();
                })
                .orElse(0L);
    }

    public com.speakit.tts.dto.UsageAnalyticsDto getUsageAnalytics(Long userId, PlanType planType) {
        return getUsageAnalytics(userId, planType, SubscriptionStatus.ACTIVE, null);
    }

    public com.speakit.tts.dto.UsageAnalyticsDto getUsageAnalytics(Long userId, PlanType planType, @Nullable LocalDateTime planExpiry) {
        return getUsageAnalytics(userId, planType, SubscriptionStatus.ACTIVE, planExpiry);
    }

    public com.speakit.tts.dto.UsageAnalyticsDto getUsageAnalytics(Long userId, PlanType planType, @Nullable SubscriptionStatus status, @Nullable LocalDateTime planExpiry) {
        LocalDate today = LocalDate.now();
        int daysInMonth = today.lengthOfMonth();
        int dayOfMonth = today.getDayOfMonth();

        SubscriptionStatus effectiveStatus = status != null ? status : SubscriptionStatus.ACTIVE;
        boolean hasActivePaid = planType != null
                && planType != PlanType.FREE
                && (effectiveStatus == SubscriptionStatus.ACTIVE || effectiveStatus == SubscriptionStatus.TRIAL)
                && (planExpiry == null || planExpiry.isAfter(LocalDateTime.now()));
        PlanType effectivePlan = hasActivePaid ? planType : PlanType.FREE;

        int daysElapsed;
        int daysRemainingInCycle;

        // Only compute subscription cycle elapsed/remaining days when the paid plan is actively valid
        if (hasActivePaid && planExpiry != null && !planExpiry.toLocalDate().isBefore(today)) {
            LocalDate expiryDate = planExpiry.toLocalDate();
            long diffDays = java.time.temporal.ChronoUnit.DAYS.between(today, expiryDate);
            daysRemainingInCycle = Math.max(0, (int) diffDays);
            int cycleDuration = 30;
            daysElapsed = Math.max(1, Math.min(cycleDuration, cycleDuration - daysRemainingInCycle));
        } else {
            daysRemainingInCycle = Math.max(0, daysInMonth - dayOfMonth);
            daysElapsed = Math.max(1, dayOfMonth);
        }

        LocalDate currentMonth = today.withDayOfMonth(1);
        LocalDateTime monthStart = currentMonth.atStartOfDay();
        long charactersUsed = sumCharactersUsed(userId, monthStart);
        long monthlyLimit = subscriptionService.getMonthlyCharacterLimit(effectivePlan);
        long charactersRemaining = Math.max(0, monthlyLimit - charactersUsed);
        double usagePercentage = monthlyLimit > 0 ? ((double) charactersUsed / monthlyLimit) : 0.0;

        double burnRatePerDay = (double) charactersUsed / daysElapsed;
        double projectedDaysRemaining = burnRatePerDay > 0
                ? (charactersRemaining / burnRatePerDay)
                : daysRemainingInCycle;

        List<com.speakit.tts.dto.UsageAnalyticsDto.DailyUsageDto> dailyUsage = computeDailyUsage(userId, monthStart);

        return com.speakit.tts.dto.UsageAnalyticsDto.builder()
                .plan(effectivePlan.name())
                .monthlyLimit(monthlyLimit)
                .charactersUsed(charactersUsed)
                .charactersRemaining(charactersRemaining)
                .usagePercentage(Math.round(usagePercentage * 1000.0) / 10.0)
                .burnRatePerDay(Math.round(burnRatePerDay * 10.0) / 10.0)
                .projectedDaysRemaining(Math.round(projectedDaysRemaining * 10.0) / 10.0)
                .daysRemainingInMonth(daysRemainingInCycle)
                .dailyUsage(dailyUsage)
                .build();
    }

    private List<com.speakit.tts.dto.UsageAnalyticsDto.DailyUsageDto> computeDailyUsage(Long userId, LocalDateTime since) {
        if (userId == null) {
            return List.of();
        }
        Map<LocalDate, long[]> perDayTotals = new LinkedHashMap<>();
        List<TtsHistory> ttsItems = ttsHistoryRepository.findByUserIdAndCreatedAtGreaterThanEqualOrderByCreatedAtDesc(userId, since);
        if (ttsItems != null) {
            for (TtsHistory item : ttsItems) {
                if (item.getCreatedAt() == null) continue;
                LocalDate day = item.getCreatedAt().toLocalDate();
                long[] acc = perDayTotals.computeIfAbsent(day, k -> new long[2]);
                acc[0] += Math.max(0, item.getCharacterCount());
                acc[1] += 1;
            }
        }
        if (speechToTextRequestRepository != null) {
            List<SpeechToTextRequest> sttItems = speechToTextRequestRepository.findByUserIdAndCreatedAtGreaterThanEqualOrderByCreatedAtDesc(userId, since);
            if (sttItems != null) {
                for (SpeechToTextRequest item : sttItems) {
                    if (item.getCreatedAt() == null) continue;
                    LocalDate day = item.getCreatedAt().toLocalDate();
                    long[] acc = perDayTotals.computeIfAbsent(day, k -> new long[2]);
                    acc[0] += item.getTranscriptLength() != null ? Math.max(0, item.getTranscriptLength()) : 0;
                    acc[1] += 1;
                }
            }
        }
        return perDayTotals.entrySet().stream()
                .sorted(Map.Entry.<LocalDate, long[]>comparingByKey(Comparator.reverseOrder()))
                .map(e -> com.speakit.tts.dto.UsageAnalyticsDto.DailyUsageDto.builder()
                        .date(e.getKey().toString())
                        .charactersUsed(e.getValue()[0])
                        .requestsCount((int) e.getValue()[1])
                        .build())
                .toList();
    }
}
