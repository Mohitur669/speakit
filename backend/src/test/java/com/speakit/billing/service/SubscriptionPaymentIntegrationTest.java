package com.speakit.billing.service;

import com.speakit.billing.dto.PaymentOrderRequest;
import com.speakit.billing.dto.PaymentOrderResponse;
import com.speakit.billing.entity.PlanType;
import com.speakit.billing.entity.Subscription;
import com.speakit.billing.entity.SubscriptionStatus;
import com.speakit.billing.repository.PaymentRepository;
import com.speakit.billing.repository.SubscriptionRepository;
import com.speakit.parameter.service.SystemParameterService;
import com.speakit.user.entity.User;
import com.speakit.user.repository.UserRepository;
import com.speakit.user.repository.UserSessionProjection;
import com.speakit.user.service.UserSessionCacheService;
import com.speakit.billing.config.RazorpayConfig;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SubscriptionPaymentIntegrationTest {

    @Mock
    private PaymentRepository paymentRepository;

    @Mock
    private SubscriptionRepository subscriptionRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private SystemParameterService systemParameterService;

    @Mock
    private RazorpayConfig razorpayConfig;

    private UserSessionCacheService userSessionCacheService;
    private SubscriptionManagementService subscriptionManagementService;
    private RazorpayService razorpayService;
    private User testUser;

    @BeforeEach
    void setUp() {
        userSessionCacheService = new UserSessionCacheService(userRepository);
        subscriptionManagementService = new SubscriptionManagementService(
                userRepository,
                subscriptionRepository,
                null,
                paymentRepository,
                systemParameterService,
                userSessionCacheService
        );

        razorpayService = new RazorpayService(
                null,
                razorpayConfig,
                paymentRepository,
                subscriptionRepository,
                systemParameterService,
                subscriptionManagementService
        );

        testUser = User.builder()
                .id(100L)
                .username("testcoder")
                .email("testcoder@speakit.local")
                .planType(PlanType.FREE)
                .subscriptionStatus(SubscriptionStatus.ACTIVE)
                .build();
    }

    @Test
    void createOrder_generatesSandboxOrderWhenPlanIdEmpty() throws Exception {
        when(systemParameterService.getLivePrice(anyString(), any())).thenReturn(new BigDecimal("499"));
        lenient().when(systemParameterService.getLiveParameter(eq("PRO_PLAN_ID_RAZORPAY"), anyString())).thenReturn("");
        lenient().when(systemParameterService.getParameter(eq("PRO_PLAN_ID_RAZORPAY"), anyString())).thenReturn("");
        lenient().when(systemParameterService.getIntParameter(anyString(), anyInt())).thenReturn(60);
        when(razorpayConfig.getKeyId()).thenReturn("rzp_test_placeholder");

        PaymentOrderRequest request = PaymentOrderRequest.builder()
                .planType("PRO")
                .amount(new BigDecimal("499"))
                .currency("INR")
                .build();

        PaymentOrderResponse response = razorpayService.createOrder(request, testUser);

        assertNotNull(response);
        assertNotNull(response.getSubscriptionId());
        assertTrue(response.getSubscriptionId().startsWith("sub_sim_"));
        assertEquals(49900, response.getAmount());
        assertEquals("INR", response.getCurrency());
    }

    @Test
    void createOrder_doesNotOverwritePreviousPendingSubscriptionPlan() throws Exception {
        // User first creates order for PRO
        when(systemParameterService.getLivePrice(eq("PRO_PLAN_PRICE_INR"), any())).thenReturn(new BigDecimal("1"));
        when(systemParameterService.getLivePrice(eq("PRO_PLUS_PLAN_PRICE_INR"), any())).thenReturn(new BigDecimal("2"));
        lenient().when(systemParameterService.getLiveParameter(anyString(), anyString())).thenReturn("");
        lenient().when(systemParameterService.getParameter(anyString(), anyString())).thenReturn("");
        lenient().when(systemParameterService.getIntParameter(anyString(), anyInt())).thenReturn(60);
        when(razorpayConfig.getKeyId()).thenReturn("rzp_test_placeholder");

        org.mockito.ArgumentCaptor<com.speakit.billing.entity.Payment> paymentCaptor =
                org.mockito.ArgumentCaptor.forClass(com.speakit.billing.entity.Payment.class);

        // 1. Order for PRO
        PaymentOrderRequest proRequest = PaymentOrderRequest.builder()
                .planType("PRO")
                .amount(new BigDecimal("1"))
                .currency("INR")
                .build();
        razorpayService.createOrder(proRequest, testUser);

        // 2. Order for PRO_PLUS without completing the first one
        PaymentOrderRequest proPlusRequest = PaymentOrderRequest.builder()
                .planType("PRO_PLUS")
                .amount(new BigDecimal("2"))
                .currency("INR")
                .build();
        razorpayService.createOrder(proPlusRequest, testUser);

        // Verify both payments were saved with their respective, distinct immutable plan types
        verify(paymentRepository, times(2)).save(paymentCaptor.capture());
        var savedPayments = paymentCaptor.getAllValues();
        assertEquals(2, savedPayments.size());
        assertEquals(PlanType.PRO, savedPayments.get(0).getPlanType());
        assertEquals(PlanType.PRO_PLUS, savedPayments.get(1).getPlanType());
    }

    @Test
    void upgradeUser_calculatesOneMonthValidity() {
        LocalDateTime beforeUpgrade = LocalDateTime.now();

        subscriptionManagementService.upgradeUser(testUser, PlanType.PRO, "sub_sim_test123");

        assertEquals(PlanType.PRO, testUser.getPlanType());
        assertEquals(SubscriptionStatus.ACTIVE, testUser.getSubscriptionStatus());
        assertNotNull(testUser.getPlanExpiry());
        assertTrue(testUser.getPlanExpiry().isAfter(beforeUpgrade.plusDays(27)));
        assertTrue(testUser.getPlanExpiry().isBefore(beforeUpgrade.plusDays(32)));

        verify(userRepository, times(1)).save(testUser);
        verify(subscriptionRepository, times(1)).save(any(Subscription.class));
    }

    @Test
    void demoteUserToFree_clearsPlanExpiry() {
        testUser.setPlanType(PlanType.PRO);
        testUser.setPlanExpiry(LocalDateTime.now().plusDays(20));

        subscriptionManagementService.demoteUserToFree(testUser);

        assertEquals(PlanType.FREE, testUser.getPlanType());
        assertEquals(SubscriptionStatus.ACTIVE, testUser.getSubscriptionStatus());
        assertNull(testUser.getPlanExpiry());

        verify(userRepository, times(1)).save(testUser);
    }

    @Test
    void scheduleDowngrade_preservesPaidPlanUntilPeriodEnd() {
        LocalDateTime expiry = LocalDateTime.now().plusDays(15);
        testUser.setPlanType(PlanType.PRO_PLUS);
        testUser.setSubscriptionStatus(SubscriptionStatus.ACTIVE);
        testUser.setPlanExpiry(expiry);

        Subscription activeSub = Subscription.builder()
                .id(10L)
                .user(testUser)
                .planType(PlanType.PRO_PLUS)
                .status(SubscriptionStatus.ACTIVE)
                .razorpaySubscriptionId("apple_tx_active")
                .cancelAtPeriodEnd(false)
                .build();
        when(subscriptionRepository.findFirstByUserAndStatusOrderByIdDesc(testUser, SubscriptionStatus.ACTIVE))
                .thenReturn(java.util.Optional.of(activeSub));

        subscriptionManagementService.changePlan(testUser, PlanType.PRO, null);

        assertEquals(PlanType.PRO_PLUS, testUser.getPlanType(),
                "Paid planType must remain active until current period ends");
        assertEquals(PlanType.PRO, testUser.getPendingPlanType(),
                "Target plan must be stored as pendingPlanType until expiry");
        assertEquals(PlanType.PRO_PLUS, activeSub.getPlanType(),
                "Active subscription planType must remain unchanged until period end");
        assertTrue(Boolean.TRUE.equals(activeSub.getCancelAtPeriodEnd()));

        // Before expiry passes, scheduled job does not downgrade
        when(userRepository.findUsersWithDuePendingDowngrade(expiry.minusDays(1)))
                .thenReturn(java.util.List.of());
        subscriptionManagementService.applyPendingDowngrades(expiry.minusDays(1));
        assertEquals(PlanType.PRO_PLUS, testUser.getPlanType());
        assertEquals(PlanType.PRO, testUser.getPendingPlanType());

        // Once planExpiry passes, scheduled job applies the pending downgrade
        when(userRepository.findUsersWithDuePendingDowngrade(expiry.plusSeconds(1)))
                .thenReturn(java.util.List.of(testUser));
        subscriptionManagementService.applyPendingDowngrades(expiry.plusSeconds(1));
        assertEquals(PlanType.PRO, testUser.getPlanType());
        assertNull(testUser.getPendingPlanType());
    }

    @Test
    void upgradeAndCancel_evictUserSessionCacheImmediately() {
        UserSessionProjection freeProj = mock(UserSessionProjection.class);
        when(freeProj.getPlanType()).thenReturn(PlanType.FREE);
        UserSessionProjection proPlusProj = mock(UserSessionProjection.class);
        when(proPlusProj.getPlanType()).thenReturn(PlanType.PRO_PLUS);

        when(userRepository.findSessionAndPlanByUsername("testcoder"))
                .thenReturn(java.util.Optional.of(freeProj))
                .thenReturn(java.util.Optional.of(proPlusProj));

        // Populate 60s cache with FREE
        assertEquals(PlanType.FREE, userSessionCacheService.getUserSession("testcoder").orElseThrow().getPlanType());
        assertEquals(PlanType.FREE, userSessionCacheService.getUserSession("testcoder").orElseThrow().getPlanType());

        when(subscriptionRepository.findFirstByUserAndStatusOrderByIdDesc(testUser, SubscriptionStatus.ACTIVE))
                .thenReturn(java.util.Optional.empty());
        subscriptionManagementService.upgradeUser(testUser, PlanType.PRO_PLUS, "sub_123");

        // Must reflect PRO_PLUS immediately (without waiting 60s TTL)
        assertEquals(PlanType.PRO_PLUS, userSessionCacheService.getUserSession("testcoder").orElseThrow().getPlanType());
    }

    @Test
    void scheduledCleanupStalePendingPayments_marksStalePaymentsAsFailed() {
        when(paymentRepository.markStalePendingPaymentsAsFailed(any(LocalDateTime.class))).thenReturn(3);

        razorpayService.cleanupStalePendingPayments();

        verify(paymentRepository, times(1)).markStalePendingPaymentsAsFailed(any(LocalDateTime.class));
    }

    @Test
    void scheduledDowngrade_withActiveSubscription_switchesSubscriptionToTargetPlanWithoutUnbilledGap() {
        LocalDateTime expiry = LocalDateTime.now().plusDays(15);
        testUser.setPlanType(PlanType.PRO_PLUS);
        testUser.setSubscriptionStatus(SubscriptionStatus.ACTIVE);
        testUser.setPlanExpiry(expiry);

        Subscription activeSub = Subscription.builder()
                .id(20L)
                .user(testUser)
                .planType(PlanType.PRO_PLUS)
                .status(SubscriptionStatus.ACTIVE)
                .razorpaySubscriptionId("apple_tx_downgrade")
                .cancelAtPeriodEnd(false)
                .build();
        when(subscriptionRepository.findFirstByUserAndStatusOrderByIdDesc(testUser, SubscriptionStatus.ACTIVE))
                .thenReturn(java.util.Optional.of(activeSub));

        subscriptionManagementService.scheduleDowngrade(testUser, PlanType.PRO);

        when(userRepository.findUsersWithDuePendingDowngrade(expiry.plusSeconds(1)))
                .thenReturn(java.util.List.of(testUser));
        subscriptionManagementService.applyPendingDowngrades(expiry.plusSeconds(1));

        assertEquals(PlanType.PRO, testUser.getPlanType());
        assertEquals(SubscriptionStatus.ACTIVE, testUser.getSubscriptionStatus());
        assertEquals(PlanType.PRO, activeSub.getPlanType(), "Underlying active subscription must switch to PRO");
        assertEquals(SubscriptionStatus.ACTIVE, activeSub.getStatus());
        assertFalse(Boolean.TRUE.equals(activeSub.getCancelAtPeriodEnd()));
    }

    @Test
    void handleSubscriptionCancelled_withPendingPaidDowngrade_doesNotWipeToFreeOrGrantUnbilledActiveMonth() {
        testUser.setPlanType(PlanType.PRO_PLUS);
        testUser.setPendingPlanType(PlanType.PRO);
        testUser.setSubscriptionStatus(SubscriptionStatus.ACTIVE);
        testUser.setPlanExpiry(LocalDateTime.now().plusDays(5));

        Subscription cancelledSub = Subscription.builder()
                .id(21L)
                .user(testUser)
                .planType(PlanType.PRO_PLUS)
                .status(SubscriptionStatus.ACTIVE)
                .razorpaySubscriptionId("sub_live_old_proplus")
                .build();
        when(subscriptionRepository.findByRazorpaySubscriptionId("sub_live_old_proplus"))
                .thenReturn(java.util.Optional.of(cancelledSub));
        when(subscriptionRepository.findFirstByUserAndStatusOrderByIdDesc(testUser, SubscriptionStatus.ACTIVE))
                .thenReturn(java.util.Optional.empty());

        subscriptionManagementService.handleSubscriptionCancelled("sub_live_old_proplus");

        assertEquals(PlanType.PRO, testUser.getPlanType(), "Scheduled PRO downgrade must not be wiped to FREE");
        assertEquals(SubscriptionStatus.PAYMENT_PENDING, testUser.getSubscriptionStatus(),
                "Must not grant an unbilled ACTIVE month when no replacement subscription exists");
        assertNull(testUser.getPlanExpiry());
        assertNull(testUser.getPendingPlanType());
    }

    @Test
    void scheduledApplyPendingDowngrades_hasScheduledTriggerAndProcessesDueUsers() throws NoSuchMethodException {
        org.springframework.scheduling.annotation.Scheduled scheduled =
                SubscriptionManagementService.class.getMethod("applyPendingDowngrades")
                        .getAnnotation(org.springframework.scheduling.annotation.Scheduled.class);
        assertNotNull(scheduled, "applyPendingDowngrades() must stay annotated with @Scheduled");
        assertTrue(scheduled.fixedRate() > 0 || !scheduled.cron().isBlank());

        testUser.setPlanType(PlanType.PRO_PLUS);
        testUser.setPendingPlanType(PlanType.FREE);
        testUser.setSubscriptionStatus(SubscriptionStatus.ACTIVE);
        when(userRepository.findUsersWithDuePendingDowngrade(any(LocalDateTime.class)))
                .thenReturn(java.util.List.of(testUser));
        when(subscriptionRepository.findFirstByUserAndStatusOrderByIdDesc(testUser, SubscriptionStatus.ACTIVE))
                .thenReturn(java.util.Optional.empty());

        subscriptionManagementService.applyPendingDowngrades();

        verify(userRepository, times(1)).findUsersWithDuePendingDowngrade(any(LocalDateTime.class));
        assertEquals(PlanType.FREE, testUser.getPlanType());
        assertNull(testUser.getPendingPlanType());
    }
}
