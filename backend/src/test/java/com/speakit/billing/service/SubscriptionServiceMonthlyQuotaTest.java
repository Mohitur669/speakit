package com.speakit.billing.service;

import com.speakit.billing.entity.PlanType;
import com.speakit.billing.entity.SubscriptionStatus;
import com.speakit.parameter.service.SystemParameterService;
import com.speakit.tts.repository.TtsHistoryRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.lenient;

@ExtendWith(MockitoExtension.class)
class SubscriptionServiceMonthlyQuotaTest {

    @Mock
    private SystemParameterService systemParameterService;

    @Mock
    private TtsHistoryRepository ttsHistoryRepository;

    private SubscriptionService subscriptionService;

    @BeforeEach
    void setUp() {
        subscriptionService = new SubscriptionService(systemParameterService, ttsHistoryRepository);
        lenient().when(systemParameterService.getPlanFeatureParameter("MONTHLY_FREE_CHARACTERS", "3000")).thenReturn("3000");
        lenient().when(systemParameterService.getPlanFeatureParameter("MONTHLY_PRO_PLUS_CHARACTERS", "10000")).thenReturn("15000");
    }

    @Test
    void validateMonthlyCharacterQuota_allowsRequestWithinMonthlyLimit() {
        assertDoesNotThrow(() -> subscriptionService.validateMonthlyCharacterQuota(
                14_500L, 500, PlanType.PRO_PLUS, SubscriptionStatus.ACTIVE, LocalDateTime.now().plusDays(10)
        ));
    }

    @Test
    void validateMonthlyCharacterQuota_throwsWhenMonthlyLimitAlreadyExceeded() {
        RuntimeException ex = assertThrows(RuntimeException.class, () ->
                subscriptionService.validateMonthlyCharacterQuota(
                        82_428L, 100, PlanType.PRO_PLUS, SubscriptionStatus.ACTIVE, LocalDateTime.now().plusDays(10)
                )
        );
        assertTrue(ex.getMessage().contains("15000"));
    }

    @Test
    void validateMonthlyCharacterQuota_throwsWhenRequestWouldExceedRemainingQuota() {
        RuntimeException ex = assertThrows(RuntimeException.class, () ->
                subscriptionService.validateMonthlyCharacterQuota(
                        14_950L, 100, PlanType.PRO_PLUS, SubscriptionStatus.ACTIVE, LocalDateTime.now().plusDays(10)
                )
        );
        assertTrue(ex.getMessage().toLowerCase().contains("monthly character"));
    }

    @Test
    void validateMonthlyCharacterQuota_enforcesFreeLimitWhenPaidPlanIsExpired() {
        assertThrows(RuntimeException.class, () ->
                subscriptionService.validateMonthlyCharacterQuota(
                        3_100L, 50, PlanType.PRO_PLUS, SubscriptionStatus.ACTIVE, LocalDateTime.now().minusDays(1)
                )
        );
    }
}
