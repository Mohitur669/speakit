package com.speakit.billing.service;

import com.speakit.billing.entity.PlanType;
import com.speakit.billing.entity.SubscriptionStatus;
import com.speakit.parameter.service.SystemParameterService;
import com.speakit.tts.repository.TtsHistoryRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.lenient;

@ExtendWith(MockitoExtension.class)
class SubscriptionServiceExpiryTest {

    @Mock
    private SystemParameterService systemParameterService;

    @Mock
    private TtsHistoryRepository ttsHistoryRepository;

    private SubscriptionService subscriptionService;

    @BeforeEach
    void setUp() {
        subscriptionService = new SubscriptionService(systemParameterService, ttsHistoryRepository);
        lenient().when(systemParameterService.getPlanFeatureParameter(anyString(), anyString()))
                .thenAnswer(inv -> inv.getArgument(1));
    }

    @Test
    void activePaidPlanWithFutureExpiryGrantsPremiumAccess() {
        LocalDateTime future = LocalDateTime.now().plusDays(15);
        assertTrue(subscriptionService.hasActivePremiumAccess(PlanType.PRO_PLUS, SubscriptionStatus.ACTIVE, future));
        assertEquals(PlanType.PRO_PLUS, subscriptionService.getEffectivePlan(PlanType.PRO_PLUS, SubscriptionStatus.ACTIVE, future));
        assertTrue(subscriptionService.canUseElevenLabs(PlanType.PRO_PLUS, SubscriptionStatus.ACTIVE, future));
        assertTrue(subscriptionService.canUseSarvam(PlanType.PRO_PLUS, SubscriptionStatus.ACTIVE, future));
        assertTrue(subscriptionService.hasSpeechToText(PlanType.PRO_PLUS, SubscriptionStatus.ACTIVE, future));
        assertTrue(subscriptionService.hasLiveRecording(PlanType.PRO_PLUS, SubscriptionStatus.ACTIVE, future));
    }

    @Test
    void expiredTimestampRevokesAllPaidFeaturesAndFallsBackToFree() {
        LocalDateTime past = LocalDateTime.now().minusSeconds(5);

        assertFalse(subscriptionService.hasActivePremiumAccess(PlanType.PRO_PLUS, SubscriptionStatus.ACTIVE, past));
        assertEquals(PlanType.FREE, subscriptionService.getEffectivePlan(PlanType.PRO_PLUS, SubscriptionStatus.ACTIVE, past));

        assertFalse(subscriptionService.canUseElevenLabs(PlanType.PRO_PLUS, SubscriptionStatus.ACTIVE, past));
        assertFalse(subscriptionService.canUseSarvam(PlanType.PRO_PLUS, SubscriptionStatus.ACTIVE, past));
        assertFalse(subscriptionService.hasSpeechToText(PlanType.PRO_PLUS, SubscriptionStatus.ACTIVE, past));
        assertFalse(subscriptionService.hasLiveRecording(PlanType.PRO_PLUS, SubscriptionStatus.ACTIVE, past));
        assertEquals(0, subscriptionService.getSttDailyLimit(PlanType.PRO_PLUS, SubscriptionStatus.ACTIVE, past));

        assertEquals(100, subscriptionService.getMaxCharacters(PlanType.PRO_PLUS, SubscriptionStatus.ACTIVE, past));
        assertEquals(5, subscriptionService.getDailySynthesisLimit(PlanType.PRO_PLUS, SubscriptionStatus.ACTIVE, past));
        assertEquals(0L, subscriptionService.getSttUploadLimitBytes(PlanType.PRO_PLUS, SubscriptionStatus.ACTIVE, past));
        assertEquals(0, subscriptionService.getSttMaxDurationMinutes(PlanType.PRO_PLUS, SubscriptionStatus.ACTIVE, past));
        assertEquals(5L * 1024 * 1024, subscriptionService.getPdfMaxFileSizeBytes(PlanType.PRO_PLUS, SubscriptionStatus.ACTIVE, past));
        assertEquals(5, subscriptionService.getPdfMaxPages(PlanType.PRO_PLUS, SubscriptionStatus.ACTIVE, past));
        assertEquals(2500, subscriptionService.getPdfMaxWords(PlanType.PRO_PLUS, SubscriptionStatus.ACTIVE, past));
    }

    @ParameterizedTest
    @EnumSource(value = SubscriptionStatus.class, names = {"CREATED", "PAST_DUE", "CANCELLED", "EXPIRED", "SUSPENDED", "PAYMENT_PENDING", "PENDING"})
    void nonActiveStatusesRevokePremiumAccessEvenWithFutureExpiry(SubscriptionStatus status) {
        LocalDateTime future = LocalDateTime.now().plusDays(15);

        assertFalse(subscriptionService.hasActivePremiumAccess(PlanType.ENTERPRISE, status, future));
        assertEquals(PlanType.FREE, subscriptionService.getEffectivePlan(PlanType.ENTERPRISE, status, future));
        assertFalse(subscriptionService.canUseElevenLabs(PlanType.ENTERPRISE, status, future));
        assertFalse(subscriptionService.canUseSarvam(PlanType.ENTERPRISE, status, future));
        assertFalse(subscriptionService.hasSpeechToText(PlanType.ENTERPRISE, status, future));
        assertFalse(subscriptionService.hasLiveRecording(PlanType.ENTERPRISE, status, future));
    }
}
