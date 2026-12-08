package com.speakit.billing.service;
import com.speakit.billing.entity.PlanType;
import com.speakit.billing.entity.SubscriptionStatus;
import com.speakit.billing.entity.Subscription;
import com.speakit.user.entity.User;

import com.speakit.billing.dto.ProrationQuoteResponse;
import com.speakit.billing.entity.Payment;
import com.speakit.billing.entity.PaymentStatus;
import com.speakit.billing.repository.PaymentRepository;
import com.speakit.parameter.service.SystemParameterService;
import com.speakit.shared.exception.BusinessException;
import com.speakit.billing.repository.SubscriptionRepository;
import com.speakit.user.repository.UserRepository;
import com.speakit.user.service.UserSessionCacheService;
import com.razorpay.RazorpayClient;
import com.razorpay.RazorpayException;
import org.json.JSONObject;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;

/**
 * Production-grade service for managing subscription lifecycles.
 * Handles upgrades, downgrades, cancellations, and renewals.
 */
@Service
@Slf4j
public class SubscriptionManagementService {

    private final UserRepository userRepository;
    private final SubscriptionRepository subscriptionRepository;
    private final RazorpayClient razorpayClient;
    private final PaymentRepository paymentRepository;
    private final SystemParameterService systemParameterService;
    private final UserSessionCacheService userSessionCacheService;

    @Autowired
    public SubscriptionManagementService(
            UserRepository userRepository,
            SubscriptionRepository subscriptionRepository,
            @Autowired(required = false) RazorpayClient razorpayClient,
            PaymentRepository paymentRepository,
            SystemParameterService systemParameterService,
            @Autowired(required = false) UserSessionCacheService userSessionCacheService
    ) {
        this.userRepository = userRepository;
        this.subscriptionRepository = subscriptionRepository;
        this.razorpayClient = razorpayClient;
        this.paymentRepository = paymentRepository;
        this.systemParameterService = systemParameterService;
        this.userSessionCacheService = userSessionCacheService;
    }

    private void evictUserSession(User user) {
        if (userSessionCacheService != null && user != null && user.getUsername() != null) {
            userSessionCacheService.evictSession(user.getUsername());
        }
    }

    /**
     * Changes a user's plan.
     * UPGRADE: Higher rank, immediate activation.
     * DOWNGRADE: Lower rank, schedule at period end.
     */
    @Transactional
    public void changePlan(User user, PlanType newPlan, String gatewaySubscriptionId) {
        PlanType currentPlan = user.getPlanType();
        
        if (newPlan == currentPlan) {
            log.info("User {} already on plan {}", user.getUsername(), newPlan);
            return;
        }

        if (newPlan.isHigherThan(currentPlan)) {
            // Immediate Upgrade
            upgradeUser(user, newPlan, gatewaySubscriptionId);
        } else {
            // Schedule Downgrade
            scheduleDowngrade(user, newPlan);
        }
    }

    /**
     * Extends an active same-tier paid subscription by one billing month upon renewal webhook.
     */
    @Transactional
    public void renewSubscription(User user, Subscription subscription, String gatewaySubscriptionId) {
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime baseExpiry = (user.getPlanExpiry() != null && user.getPlanExpiry().isAfter(now))
                ? user.getPlanExpiry()
                : now;
        LocalDateTime newExpiry = baseExpiry.plusMonths(1);
        PlanType renewedPlan = (subscription != null && subscription.getPlanType() != null)
                ? subscription.getPlanType()
                : user.getPlanType();

        user.setPlanType(renewedPlan);
        user.setSubscriptionStatus(SubscriptionStatus.ACTIVE);
        user.setPlanExpiry(newExpiry);
        userRepository.save(user);

        if (subscription != null) {
            subscription.setPlanType(renewedPlan);
            subscription.setStatus(SubscriptionStatus.ACTIVE);
            if (gatewaySubscriptionId != null && !gatewaySubscriptionId.isBlank()) {
                subscription.setRazorpaySubscriptionId(gatewaySubscriptionId);
            }
            subscription.setCurrentPeriodStart(now);
            subscription.setCurrentPeriodEnd(newExpiry);
            subscription.setNextBillingDate(newExpiry);
            subscription.setCancelAtPeriodEnd(false);
            subscriptionRepository.save(subscription);
        }
        evictUserSession(user);
    }

    /**
     * Upgrades a user to a new plan immediately.
     */
    @Transactional
    public void upgradeUser(User user, PlanType newPlan, String gatewaySubscriptionId) {
        log.info("Upgrading user: {} from {} to plan: {}", user.getUsername(), user.getPlanType(), newPlan);

        // 1. Update User Entity (Immediate Benefit)
        user.setPlanType(newPlan);
        user.setPendingPlanType(null);
        user.setSubscriptionStatus(SubscriptionStatus.ACTIVE);
        user.setPlanExpiry(LocalDateTime.now().plusMonths(1)); 
        userRepository.save(user);

        // 2. Manage Subscription Record
        Subscription subscription = null;
        if (gatewaySubscriptionId != null && !gatewaySubscriptionId.trim().isEmpty()) {
            subscription = subscriptionRepository.findByRazorpaySubscriptionId(gatewaySubscriptionId).orElse(null);
        }
        
        if (subscription == null) {
            subscription = subscriptionRepository.findFirstByUserAndStatusOrderByIdDesc(user, SubscriptionStatus.ACTIVE)
                    .orElse(Subscription.builder()
                            .user(user)
                            .build());
        }

        subscription.setPlanType(newPlan);
        subscription.setStatus(SubscriptionStatus.ACTIVE);
        subscription.setRazorpaySubscriptionId(gatewaySubscriptionId);
        subscription.setCurrentPeriodStart(LocalDateTime.now());
        subscription.setCurrentPeriodEnd(user.getPlanExpiry());
        subscription.setNextBillingDate(subscription.getCurrentPeriodEnd());
        subscription.setCancelAtPeriodEnd(false); 
        
        subscriptionRepository.save(subscription);
        evictUserSession(user);
    }

    /**
     * Schedules a downgrade for a user.
     * Per Industry Standards: Access remains until the current period ends.
     */
    @Transactional
    public void scheduleDowngrade(User user, PlanType lowerPlan) {
        log.info("Scheduling downgrade for user: {} to plan: {} at period end", user.getUsername(), lowerPlan);

        Subscription activeSub = subscriptionRepository.findFirstByUserAndStatusOrderByIdDesc(user, SubscriptionStatus.ACTIVE)
                .orElse(null);

        if (activeSub != null) {
            scheduleRazorpayCycleEndCancel(user, activeSub);
            activeSub.setCancelAtPeriodEnd(true);
            subscriptionRepository.save(activeSub);
        }

        user.setPendingPlanType(lowerPlan);
        userRepository.save(user);
        evictUserSession(user);
    }

    @org.springframework.scheduling.annotation.Scheduled(fixedRate = 300_000)
    @Transactional
    public void applyPendingDowngrades() {
        applyPendingDowngrades(LocalDateTime.now());
    }

    @Transactional
    public void applyPendingDowngrades(LocalDateTime now) {
        for (User user : userRepository.findUsersWithDuePendingDowngrade(now)) {
            PlanType target = user.getPendingPlanType();
            if (target == null) {
                continue;
            }
            log.info("Applying due scheduled downgrade for user {}: {} -> {}", user.getUsername(), user.getPlanType(), target);
            if (target == PlanType.FREE) {
                subscriptionRepository.findFirstByUserAndStatusOrderByIdDesc(user, SubscriptionStatus.ACTIVE)
                        .ifPresent(sub -> {
                            sub.setStatus(SubscriptionStatus.CANCELLED);
                            sub.setCancelledAt(now);
                            subscriptionRepository.save(sub);
                        });
                demoteUserToFree(user);
                continue;
            }

            Subscription activeSub = subscriptionRepository
                    .findFirstByUserAndStatusOrderByIdDesc(user, SubscriptionStatus.ACTIVE)
                    .orElse(null);

            user.setPlanType(target);
            user.setPendingPlanType(null);
            if (activeSub != null && !isExternalRazorpayScheduledCancel(activeSub)) {
                LocalDateTime nextExpiry = now.plusMonths(1);
                activeSub.setPlanType(target);
                activeSub.setStatus(SubscriptionStatus.ACTIVE);
                activeSub.setCancelAtPeriodEnd(false);
                activeSub.setCurrentPeriodStart(now);
                activeSub.setCurrentPeriodEnd(nextExpiry);
                activeSub.setNextBillingDate(nextExpiry);
                subscriptionRepository.save(activeSub);

                user.setSubscriptionStatus(SubscriptionStatus.ACTIVE);
                user.setPlanExpiry(nextExpiry);
            } else {
                // No active underlying subscription remains to bill the downgraded tier; require checkout rather than granting a free month
                user.setSubscriptionStatus(SubscriptionStatus.PAYMENT_PENDING);
                user.setPlanExpiry(null);
            }
            userRepository.save(user);
            evictUserSession(user);
        }
    }

    private boolean isExternalRazorpayScheduledCancel(Subscription sub) {
        String subId = sub.getRazorpaySubscriptionId();
        return subId != null && subId.startsWith("sub_") && !subId.startsWith("sub_sim_")
                && Boolean.TRUE.equals(sub.getCancelAtPeriodEnd());
    }

    /**
     * Cancels a subscription at the end of the current period.
     */
    @Transactional
    public void cancelSubscription(User user) {
        log.info("Cancelling subscription for user: {}", user.getUsername());

        Subscription activeSub = subscriptionRepository.findFirstByUserAndStatusOrderByIdDesc(user, SubscriptionStatus.ACTIVE)
                .orElseThrow(() -> new BusinessException("No active subscription found to cancel"));

        scheduleRazorpayCycleEndCancel(user, activeSub);

        activeSub.setCancelAtPeriodEnd(true);
        activeSub.setCancelledAt(LocalDateTime.now());
        
        subscriptionRepository.save(activeSub);
        evictUserSession(user);
    }

    private void scheduleRazorpayCycleEndCancel(User user, Subscription activeSub) {
        String activeSubId = activeSub.getRazorpaySubscriptionId();
        if (razorpayClient != null && activeSubId != null
                && activeSubId.startsWith("sub_") && !activeSubId.startsWith("sub_sim_")
                && (activeSub.getCancelAtPeriodEnd() == null || !activeSub.getCancelAtPeriodEnd())) {
            try {
                JSONObject cancelRequest = new JSONObject();
                cancelRequest.put("cancel_at_cycle_end", true);
                razorpayClient.subscriptions.cancel(activeSubId, cancelRequest);
                log.info("Successfully scheduled cycle-end cancellation in Razorpay for subscription {} of user {}", activeSubId, user.getUsername());
            } catch (RazorpayException e) {
                log.warn("Notice: Razorpay subscription {} already cancelled or cannot be cancelled: {}", activeSubId, e.getMessage());
            }
        }
    }

    /**
     * Handles webhook-based remote cancellations from Razorpay.
     * Ensures we only demote the user if they do not have a separate active subscription.
     */
    @Transactional
    public void handleSubscriptionCancelled(String razorpaySubscriptionId) {
        subscriptionRepository.findByRazorpaySubscriptionId(razorpaySubscriptionId).ifPresent(sub -> {
            // 1. Mark subscription as CANCELLED in DB
            sub.setStatus(SubscriptionStatus.CANCELLED);
            sub.setCancelledAt(LocalDateTime.now());
            subscriptionRepository.save(sub);
            
            // 2. Preserve pending paid downgrade or switch active replacement subscription cleanly
            User user = sub.getUser();
            subscriptionRepository.findFirstByUserAndStatusOrderByIdDesc(user, SubscriptionStatus.ACTIVE)
                .ifPresentOrElse(activeSub -> {
                    if (activeSub.getRazorpaySubscriptionId() == null || activeSub.getRazorpaySubscriptionId().equals(razorpaySubscriptionId)) {
                        applyCancelledFallback(user);
                    } else if (user.getPendingPlanType() != null && user.getPendingPlanType() != PlanType.FREE) {
                        LocalDateTime now = LocalDateTime.now();
                        PlanType target = user.getPendingPlanType();
                        LocalDateTime nextExpiry = activeSub.getCurrentPeriodEnd() != null && activeSub.getCurrentPeriodEnd().isAfter(now)
                                ? activeSub.getCurrentPeriodEnd()
                                : now.plusMonths(1);
                        activeSub.setPlanType(target);
                        activeSub.setCancelAtPeriodEnd(false);
                        subscriptionRepository.save(activeSub);
                        user.setPlanType(target);
                        user.setPendingPlanType(null);
                        user.setSubscriptionStatus(SubscriptionStatus.ACTIVE);
                        user.setPlanExpiry(nextExpiry);
                        userRepository.save(user);
                        evictUserSession(user);
                    }
                }, () -> applyCancelledFallback(user));
        });
    }

    private void applyCancelledFallback(User user) {
        PlanType pending = user.getPendingPlanType();
        if (pending != null && pending != PlanType.FREE) {
            user.setPlanType(pending);
            user.setPendingPlanType(null);
            user.setSubscriptionStatus(SubscriptionStatus.PAYMENT_PENDING);
            user.setPlanExpiry(null);
            userRepository.save(user);
            evictUserSession(user);
            return;
        }
        if (user.getSubscriptionStatus() == SubscriptionStatus.PAYMENT_PENDING && user.getPlanType() != PlanType.FREE) {
            evictUserSession(user);
            return;
        }
        demoteUserToFree(user);
    }

    /**
     * Demotes a user back to the FREE tier.
     */
    @Transactional
    public void demoteUserToFree(User user) {
        log.info("Demoting user {} to FREE plan due to subscription cancellation/expiration", user.getUsername());
        user.setPlanType(PlanType.FREE);
        user.setPendingPlanType(null);
        user.setSubscriptionStatus(SubscriptionStatus.ACTIVE);
        user.setPlanExpiry(null);
        userRepository.save(user);
        evictUserSession(user);
    }

    /**
     * Reactivates a cancelled subscription before it expires.
     */
    @Transactional
    public void reactivateSubscription(User user) {
        log.info("Reactivating subscription for user: {}", user.getUsername());

        Subscription sub = subscriptionRepository.findFirstByUserAndStatusOrderByIdDesc(user, SubscriptionStatus.ACTIVE)
                .orElseThrow(() -> new BusinessException("No active (but cancelled) subscription found"));

        if (sub.getCancelAtPeriodEnd() == null || !sub.getCancelAtPeriodEnd()) {
            log.info("Subscription already active and set to renew.");
            return;
        }

        sub.setCancelAtPeriodEnd(false);
        sub.setCancelledAt(null);
        
        subscriptionRepository.save(sub);
        evictUserSession(user);
    }

    /**
     * Calculates proration quotation for an upgrade or plan modification.
     * Computes unused credit of current subscription based on remaining cycle days.
     */
    public ProrationQuoteResponse calculateProrationQuote(User user, PlanType targetPlan, String currency) {
        PlanType currentPlan = user.getPlanType() != null ? user.getPlanType() : PlanType.FREE;
        String cur = (currency != null && !currency.isBlank()) ? currency.toUpperCase() : "INR";
        boolean isUsd = "USD".equalsIgnoreCase(cur);

        BigDecimal currentPlanPrice = resolvePlanPrice(currentPlan, isUsd);
        BigDecimal targetPlanPrice = resolvePlanPrice(targetPlan, isUsd);

        LocalDateTime now = LocalDateTime.now();
        LocalDateTime expiry = user.getPlanExpiry();
        long remainingDays = 0;
        long totalDays = 30;

        if (currentPlan != PlanType.FREE && expiry != null && expiry.isAfter(now)) {
            remainingDays = Math.max(0, Math.min(30, ChronoUnit.DAYS.between(now, expiry) + 1));
        }

        BigDecimal unusedCredit = BigDecimal.ZERO;
        if (remainingDays > 0 && currentPlanPrice.compareTo(BigDecimal.ZERO) > 0) {
            BigDecimal dailyRate = currentPlanPrice.divide(BigDecimal.valueOf(30), 4, RoundingMode.HALF_UP);
            unusedCredit = dailyRate.multiply(BigDecimal.valueOf(remainingDays)).setScale(2, RoundingMode.HALF_UP);
        }

        boolean isUpgrade = targetPlan.isHigherThan(currentPlan);
        BigDecimal amountToPay;
        String description;

        if (targetPlan == PlanType.FREE) {
            amountToPay = BigDecimal.ZERO;
            description = "Downgrade to Free tier. No additional payment required.";
        } else if (isUpgrade) {
            BigDecimal minCharge = isUsd ? BigDecimal.valueOf(0.50) : BigDecimal.valueOf(1.00);
            amountToPay = targetPlanPrice.subtract(unusedCredit).max(minCharge).setScale(2, RoundingMode.HALF_UP);
            String symbol = isUsd ? "$" : "₹";
            description = String.format("Upgrade from %s to %s with %s%.2f credit applied for %d remaining days.",
                    currentPlan.name(), targetPlan.name(), symbol, unusedCredit, remainingDays);
        } else if (targetPlan == currentPlan) {
            amountToPay = targetPlanPrice;
            description = String.format("Renewal for %s plan.", targetPlan.name());
        } else {
            // Downgrade to lower tier
            amountToPay = BigDecimal.ZERO;
            description = String.format("Downgrade from %s to %s will take effect at current period end.",
                    currentPlan.name(), targetPlan.name());
        }

        return ProrationQuoteResponse.builder()
                .currentPlan(currentPlan)
                .targetPlan(targetPlan)
                .currentPlanPrice(currentPlanPrice)
                .targetPlanPrice(targetPlanPrice)
                .remainingDays(remainingDays)
                .totalDays(totalDays)
                .unusedCredit(unusedCredit)
                .amountToPay(amountToPay)
                .currency(cur)
                .isUpgrade(isUpgrade)
                .description(description)
                .build();
    }

    public BigDecimal resolvePlanPrice(PlanType plan, boolean isUsd) {
        if (plan == null || plan == PlanType.FREE) {
            return BigDecimal.ZERO;
        }
        if (isUsd) {
            if (plan == PlanType.PRO) {
                return systemParameterService.getLivePrice("IOS_PRO_PLAN_PRICE", BigDecimal.valueOf(9.99));
            } else if (plan == PlanType.PRO_PLUS) {
                return systemParameterService.getLivePrice("IOS_PRO_PLUS_PLAN_PRICE", BigDecimal.valueOf(19.99));
            }
            return BigDecimal.ZERO;
        } else {
            if (plan == PlanType.PRO) {
                return systemParameterService.getLivePrice("PRO_PLAN_PRICE_INR", BigDecimal.valueOf(799.00));
            } else if (plan == PlanType.PRO_PLUS) {
                return systemParameterService.getLivePrice("PRO_PLUS_PLAN_PRICE_INR", BigDecimal.valueOf(1499.00));
            }
            return BigDecimal.ZERO;
        }
    }

    /**
     * Records a downgrade event in the payments audit table.
     */
    @Transactional
    public Payment recordDowngradeAudit(User user, PlanType previousPlan, PlanType targetPlan, String provider) {
        Subscription activeSub = subscriptionRepository.findFirstByUserAndStatusOrderByIdDesc(user, SubscriptionStatus.ACTIVE).orElse(null);
        String downgradeOrderId = "dwn_" + targetPlan.name().toLowerCase() + "_" + System.currentTimeMillis() + "_" + java.util.UUID.randomUUID().toString().substring(0, 8);
        String prevName = previousPlan != null ? previousPlan.name() : "PAID";
        String note = targetPlan == PlanType.FREE
                ? "Plan downgraded from " + prevName + " to Free tier. Quota reset to standard limits."
                : "Plan downgraded from " + prevName + " to " + targetPlan.name() + " tier.";

        Payment payment = Payment.builder()
                .user(user)
                .subscription(activeSub)
                .planType(targetPlan)
                .razorpayOrderId(downgradeOrderId)
                .amount(BigDecimal.ZERO)
                .currency("INR")
                .paymentProvider(resolveGatewayProvider(provider, activeSub, "INTERNAL"))
                .paymentMethod("Plan Downgrade")
                .status(PaymentStatus.SUCCESS)
                .notes(note)
                .invoiceNumber("DWN-" + (System.currentTimeMillis() % 1000000))
                .build();

        log.info("Recorded downgrade audit in billing history: user={} prevPlan={} targetPlan={} orderId={}",
                user.getUsername(), prevName, targetPlan.name(), downgradeOrderId);
        return paymentRepository.save(payment);
    }

    private String resolveGatewayProvider(String explicitProvider, Subscription activeSub, String defaultProvider) {
        if (explicitProvider != null && !explicitProvider.isBlank()) {
            return explicitProvider;
        }
        if (activeSub != null && activeSub.getRazorpaySubscriptionId() != null) {
            String subId = activeSub.getRazorpaySubscriptionId();
            if (subId.startsWith("apple_")) {
                return "APPLE_STOREKIT";
            }
            if (subId.startsWith("sub_")) {
                return "RAZORPAY";
            }
        }
        return defaultProvider;
    }

    /**
     * Records a cancellation event in the payments audit table.
     */
    @Transactional
    public Payment recordCancellationAudit(User user, String provider) {
        Subscription activeSub = subscriptionRepository.findFirstByUserAndStatusOrderByIdDesc(user, SubscriptionStatus.ACTIVE).orElse(null);
        String cancelOrderId = "cancel_" + System.currentTimeMillis() + "_" + java.util.UUID.randomUUID().toString().substring(0, 8);
        String expiryStr = user.getPlanExpiry() != null ? user.getPlanExpiry().toString() : "period end";
        String note = "Subscription auto-renewal cancelled. Plan benefits remain active until " + expiryStr + ".";

        String finalProvider = resolveGatewayProvider(provider, activeSub, "RAZORPAY");

        Payment payment = Payment.builder()
                .user(user)
                .subscription(activeSub)
                .planType(user.getPlanType())
                .razorpayOrderId(cancelOrderId)
                .amount(BigDecimal.ZERO)
                .currency("INR")
                .paymentProvider(finalProvider)
                .paymentMethod("Subscription Cancellation")
                .status(PaymentStatus.SUCCESS)
                .notes(note)
                .invoiceNumber("CAN-" + (System.currentTimeMillis() % 1000000))
                .build();

        log.info("Recorded cancellation audit in billing history: user={} plan={} orderId={}",
                user.getUsername(), user.getPlanType(), cancelOrderId);
        return paymentRepository.save(payment);
    }
}
