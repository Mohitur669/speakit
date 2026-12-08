package com.speakit.billing.service;

import com.speakit.parameter.service.SystemParameterService;

import com.speakit.billing.entity.PlanType;
import com.speakit.billing.entity.SubscriptionStatus;
import com.speakit.shared.exception.BusinessException;
import com.speakit.tts.repository.TtsHistoryRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;

/**
 * Centralizes all subscription-related business rules and feature entitlements.
 * Decouples controllers from specific plan-to-feature mapping logic.
 */
@Service
@RequiredArgsConstructor
public class SubscriptionService {

    private final SystemParameterService systemParameterService;
    private final TtsHistoryRepository ttsHistoryRepository;

    /**
     * Checks if a user has an active entitlement for a premium plan.
     * Considers both the subscription status and potential expiry.
     */
    public boolean hasActivePremiumAccess(PlanType planType, SubscriptionStatus status, LocalDateTime expiry) {
        if (planType == null || planType == PlanType.FREE)
            return false;

        // Block access for any non-active status (EXPIRED, SUSPENDED, CANCELLED, PAST_DUE, PAYMENT_PENDING, etc.)
        if (status != null && status != SubscriptionStatus.ACTIVE && status != SubscriptionStatus.TRIAL) {
            return false;
        }

        // Final safety check against physical expiry date (expired if expiry <= now)
        if (expiry != null && !expiry.isAfter(LocalDateTime.now())) {
            return false;
        }

        return true;
    }

    /**
     * Resolves the effective active plan (falling back to FREE when paid access has expired or been suspended).
     */
    public PlanType getEffectivePlan(PlanType planType, SubscriptionStatus status, LocalDateTime expiry) {
        return hasActivePremiumAccess(planType, status, expiry) ? planType : PlanType.FREE;
    }

    /**
     * Validates that the user's current billing-month character usage (plus the incoming request length)
     * stays within the active tier's monthly character quota.
     */
    public void validateMonthlyCharacterQuota(long usedChars,
                                              int requestedChars,
                                              PlanType planType,
                                              SubscriptionStatus status,
                                              LocalDateTime expiry) {
        PlanType effectivePlan = getEffectivePlan(planType, status, expiry);
        int monthlyLimit = getMonthlyCharacterLimit(effectivePlan);
        if (monthlyLimit <= 0) {
            return;
        }
        long sanitizedUsed = Math.max(0L, usedChars);
        long incoming = Math.max(0L, requestedChars);
        if (sanitizedUsed >= monthlyLimit || (incoming > 0 && sanitizedUsed + incoming > monthlyLimit)) {
            long remaining = Math.max(0L, monthlyLimit - sanitizedUsed);
            throw new IllegalStateException("Monthly character limit of " + monthlyLimit
                    + " characters exceeded (" + sanitizedUsed + " used, " + remaining + " remaining). Please upgrade your plan.");
        }
    }

    /**
     * Determines the maximum character limit for a given plan and its status.
     */
    public int getMaxCharacters(PlanType planType, SubscriptionStatus status, LocalDateTime expiry) {
        // Fallback to FREE limits if subscription is inactive or expired
        if (!hasActivePremiumAccess(planType, status, expiry)) {
            return Integer.parseInt(systemParameterService.getPlanFeatureParameter("MAX_FREE_CHARACTERS", "100"));
        }

        if (PlanType.PRO == planType) {
            return Integer.parseInt(systemParameterService.getPlanFeatureParameter("MAX_PRO_CHARACTERS", "200"));
        } else if (PlanType.PRO_PLUS == planType) {
            return Integer.parseInt(systemParameterService.getPlanFeatureParameter("MAX_PRO_PLUS_CHARACTERS", "500"));
        } else if (PlanType.ENTERPRISE == planType) {
            return Integer.parseInt(systemParameterService.getPlanFeatureParameter("MAX_ENTERPRISE_CHARACTERS", "2000"));
        }
        return Integer.parseInt(systemParameterService.getPlanFeatureParameter("MAX_FREE_CHARACTERS", "100"));
    }

    /**
     * Returns the monthly character quota for a given plan.
     */
    public int getMonthlyCharacterLimit(PlanType planType) {
        if (planType == null)
            return 3000;
        return switch (planType) {
            case FREE -> Integer.parseInt(systemParameterService.getPlanFeatureParameter("MONTHLY_FREE_CHARACTERS", "3000"));
            case PRO -> Integer.parseInt(systemParameterService.getPlanFeatureParameter("MONTHLY_PRO_CHARACTERS", "5000"));
            case PRO_PLUS ->
                Integer.parseInt(systemParameterService.getPlanFeatureParameter("MONTHLY_PRO_PLUS_CHARACTERS", "10000"));
            case ENTERPRISE ->
                Integer.parseInt(systemParameterService.getPlanFeatureParameter("MONTHLY_ENTERPRISE_CHARACTERS", "1000000"));
        };
    }

    /**
     * Checks if the user's plan permits access to ElevenLabs AI voices.
     */
    public boolean canUseElevenLabs(PlanType planType, SubscriptionStatus status, LocalDateTime expiry) {
        if (!hasActivePremiumAccess(planType, status, expiry))
            return false;

        // Also check global ElevenLabs feature flag from live parameters
        boolean elevenLabsEnabled = Boolean
                .parseBoolean(systemParameterService.getPlanFeatureParameter("ELEVENLABS_ENABLED", "true"));
        if (!elevenLabsEnabled)
            return false;

        return PlanType.PRO_PLUS == planType || PlanType.ENTERPRISE == planType;
    }

    /**
     * Checks if the user's plan permits access to Sarvam AI Indian voices.
     */
    public boolean canUseSarvam(PlanType planType, SubscriptionStatus status, LocalDateTime expiry) {
        if (!hasActivePremiumAccess(planType, status, expiry))
            return false;

        // Also check global Sarvam feature flag from live parameters
        boolean sarvamEnabled = Boolean.parseBoolean(systemParameterService.getPlanFeatureParameter("SARVAM_ENABLED", "true"));
        if (!sarvamEnabled)
            return false;

        return PlanType.PRO == planType || PlanType.PRO_PLUS == planType || PlanType.ENTERPRISE == planType;
    }

    /**
     * Checks if the user's plan permits access to Speech-to-Text (STT) features.
     * Restricted to PRO and above.
     */
    public boolean hasSpeechToText(PlanType planType, SubscriptionStatus status, LocalDateTime expiry) {
        if (!hasActivePremiumAccess(planType, status, expiry))
            return false;

        // Also check global STT feature flag from live parameters
        boolean sttEnabled = Boolean.parseBoolean(systemParameterService.getPlanFeatureParameter("STT_ENABLED", "true"));
        if (!sttEnabled)
            return false;

        return planType == PlanType.PRO || planType == PlanType.PRO_PLUS || planType == PlanType.ENTERPRISE;
    }

    /**
     * Checks if the user's plan permits access to the Live Voice Recording feature.
     * Restricted to PRO_PLUS and ENTERPRISE.
     */
    public boolean hasLiveRecording(PlanType planType, SubscriptionStatus status, LocalDateTime expiry) {
        if (!hasSpeechToText(planType, status, expiry))
            return false;

        boolean liveRecordingEnabled = Boolean
                .parseBoolean(systemParameterService.getPlanFeatureParameter("LIVE_RECORDING_ENABLED", "true"));
        if (!liveRecordingEnabled)
            return false;

        return planType == PlanType.PRO_PLUS || planType == PlanType.ENTERPRISE;
    }

    /**
     * Returns the maximum allowed audio file size for STT in bytes after enforcing active subscription status/expiry.
     */
    public long getSttUploadLimitBytes(PlanType planType, SubscriptionStatus status, LocalDateTime expiry) {
        return getSttUploadLimitBytes(getEffectivePlan(planType, status, expiry));
    }

    /**
     * Returns the maximum allowed audio file size for STT in bytes.
     */
    public long getSttUploadLimitBytes(PlanType planType) {
        long limitMb;
        if (planType == PlanType.PRO) {
            limitMb = Long.parseLong(systemParameterService.getPlanFeatureParameter("STT_MAX_FILE_SIZE_MB_PRO", "25"));
        } else if (planType == PlanType.PRO_PLUS) {
            limitMb = Long.parseLong(systemParameterService.getPlanFeatureParameter("STT_MAX_FILE_SIZE_MB_PRO_PLUS", "50"));
        } else if (planType == PlanType.ENTERPRISE) {
            limitMb = Long.parseLong(systemParameterService.getPlanFeatureParameter("STT_MAX_FILE_SIZE_MB_ENTERPRISE", "500"));
        } else {
            return 0;
        }
        return limitMb * 1024 * 1024;
    }

    /**
     * Returns the maximum allowed audio duration for STT in minutes after enforcing active subscription status/expiry.
     */
    public int getSttMaxDurationMinutes(PlanType planType, SubscriptionStatus status, LocalDateTime expiry) {
        return getSttMaxDurationMinutes(getEffectivePlan(planType, status, expiry));
    }

    /**
     * Returns the maximum allowed audio duration for STT in minutes.
     */
    public int getSttMaxDurationMinutes(PlanType planType) {
        if (planType == PlanType.PRO) {
            return Integer.parseInt(systemParameterService.getPlanFeatureParameter("STT_MAX_DURATION_MIN_PRO", "15"));
        } else if (planType == PlanType.PRO_PLUS) {
            return Integer.parseInt(systemParameterService.getPlanFeatureParameter("STT_MAX_DURATION_MIN_PRO_PLUS", "30"));
        } else if (planType == PlanType.ENTERPRISE) {
            return Integer.parseInt(systemParameterService.getPlanFeatureParameter("STT_MAX_DURATION_MIN_ENTERPRISE", "120"));
        }
        return 0;
    }

    /**
     * Retrieves the daily STT quota for a given plan.
     */
    public int getSttDailyLimit(PlanType planType, SubscriptionStatus status, LocalDateTime expiry) {
        if (!hasSpeechToText(planType, status, expiry))
            return 0;

        if (planType == PlanType.PRO) {
            return Integer.parseInt(systemParameterService.getPlanFeatureParameter("STT_DAILY_QUOTA_PRO", "100"));
        } else if (planType == PlanType.PRO_PLUS) {
            return Integer.parseInt(systemParameterService.getPlanFeatureParameter("STT_DAILY_QUOTA_PRO_PLUS", "500"));
        } else if (planType == PlanType.ENTERPRISE) {
            return Integer.parseInt(systemParameterService.getPlanFeatureParameter("STT_DAILY_QUOTA_ENTERPRISE", "5000"));
        }
        return 0;
    }

    /**
     * Retrieves the daily synthesis quota for a given plan.
     * Returns -1 for unlimited plans.
     */
    public int getDailySynthesisLimit(PlanType planType, SubscriptionStatus status, LocalDateTime expiry) {
        // If not active premium, they are effectively FREE
        if (!hasActivePremiumAccess(planType, status, expiry)) {
            return Integer.parseInt(systemParameterService.getPlanFeatureParameter("FREE_PLAN_SYNTHESIZE_LIMIT", "5"));
        }
        // Paid plans have no daily synthesis limit (only character limits per request)
        return -1;
    }

    /**
     * Validates if the user has reached their daily synthesis quota.
     * Only applies to FREE tier users (or users with inactive premium).
     *
     * @throws RuntimeException if the limit is exceeded
     */
    public void validateSynthesisLimit(Long userId, PlanType planType, SubscriptionStatus status,
            LocalDateTime expiry) {
        int limit = getDailySynthesisLimit(planType, status, expiry);
        if (limit > 0 && userId != null) {
            LocalDateTime todayStart = LocalDateTime.now().truncatedTo(ChronoUnit.DAYS);
            long count = ttsHistoryRepository.countRecentByUserId(userId, todayStart);

            if (count >= limit) {
                throw new BusinessException("Daily limit of " + limit
                        + " syntheses reached. Please upgrade to PRO for unlimited generations.");
            }
        }
    }

    /**
     * Checks if the user's plan permits access to Long-Form / Document Synthesis.
     */
    public boolean hasDocumentSynthesis(PlanType planType, SubscriptionStatus status, LocalDateTime expiry) {
        boolean docEnabled = Boolean.parseBoolean(systemParameterService.getPlanFeatureParameter("DOCUMENT_SYNTHESIS_ENABLED", "true"));
        if (!docEnabled) return false;
        // Available across all plans with plan-governed page and word limits
        return true;
    }

    /**
     * Returns the maximum allowed PDF file size in bytes after enforcing active subscription status/expiry.
     */
    public long getPdfMaxFileSizeBytes(PlanType planType, SubscriptionStatus status, LocalDateTime expiry) {
        return getPdfMaxFileSizeBytes(getEffectivePlan(planType, status, expiry));
    }

    /**
     * Returns the maximum allowed PDF file size in bytes for a given plan.
     */
    public long getPdfMaxFileSizeBytes(PlanType planType) {
        if (planType == null) planType = PlanType.FREE;
        long limitMb = switch (planType) {
            case FREE -> Long.parseLong(systemParameterService.getPlanFeatureParameter("PDF_MAX_FILE_SIZE_MB_FREE", "5"));
            case PRO -> Long.parseLong(systemParameterService.getPlanFeatureParameter("PDF_MAX_FILE_SIZE_MB_PRO", "25"));
            case PRO_PLUS -> Long.parseLong(systemParameterService.getPlanFeatureParameter("PDF_MAX_FILE_SIZE_MB_PRO_PLUS", "50"));
            case ENTERPRISE -> Long.parseLong(systemParameterService.getPlanFeatureParameter("PDF_MAX_FILE_SIZE_MB_ENTERPRISE", "200"));
        };
        return limitMb * 1024 * 1024;
    }

    /**
     * Returns the maximum allowed PDF page count after enforcing active subscription status/expiry.
     */
    public int getPdfMaxPages(PlanType planType, SubscriptionStatus status, LocalDateTime expiry) {
        return getPdfMaxPages(getEffectivePlan(planType, status, expiry));
    }

    /**
     * Returns the maximum allowed PDF page count for a given plan.
     */
    public int getPdfMaxPages(PlanType planType) {
        if (planType == null) planType = PlanType.FREE;
        return switch (planType) {
            case FREE -> Integer.parseInt(systemParameterService.getPlanFeatureParameter("PDF_MAX_PAGES_FREE", "5"));
            case PRO -> Integer.parseInt(systemParameterService.getPlanFeatureParameter("PDF_MAX_PAGES_PRO", "50"));
            case PRO_PLUS -> Integer.parseInt(systemParameterService.getPlanFeatureParameter("PDF_MAX_PAGES_PRO_PLUS", "200"));
            case ENTERPRISE -> Integer.parseInt(systemParameterService.getPlanFeatureParameter("PDF_MAX_PAGES_ENTERPRISE", "1000"));
        };
    }

    /**
     * Returns the maximum allowed PDF word count after enforcing active subscription status/expiry.
     */
    public int getPdfMaxWords(PlanType planType, SubscriptionStatus status, LocalDateTime expiry) {
        return getPdfMaxWords(getEffectivePlan(planType, status, expiry));
    }

    /**
     * Returns the maximum allowed PDF word count for a given plan.
     */
    public int getPdfMaxWords(PlanType planType) {
        if (planType == null) planType = PlanType.FREE;
        return switch (planType) {
            case FREE -> Integer.parseInt(systemParameterService.getPlanFeatureParameter("PDF_MAX_WORDS_FREE", "2500"));
            case PRO -> Integer.parseInt(systemParameterService.getPlanFeatureParameter("PDF_MAX_WORDS_PRO", "25000"));
            case PRO_PLUS -> Integer.parseInt(systemParameterService.getPlanFeatureParameter("PDF_MAX_WORDS_PRO_PLUS", "100000"));
            case ENTERPRISE -> Integer.parseInt(systemParameterService.getPlanFeatureParameter("PDF_MAX_WORDS_ENTERPRISE", "500000"));
        };
    }
}
