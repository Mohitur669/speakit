package com.speakit.billing.service;
import com.speakit.billing.entity.PlanType;
import com.speakit.billing.entity.WebhookEventStatus;
import com.speakit.billing.entity.SubscriptionStatus;
import com.speakit.billing.entity.PaymentStatus;
import com.speakit.billing.entity.WebhookEvent;
import com.speakit.billing.entity.Payment;
import com.speakit.billing.entity.Subscription;
import com.speakit.user.entity.User;

import com.razorpay.Utils;
import com.speakit.billing.repository.PaymentRepository;
import com.speakit.billing.repository.SubscriptionRepository;
import com.speakit.billing.repository.WebhookEventRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.json.JSONObject;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

/**
 * Service for handling incoming webhooks from Razorpay.
 * Robust implementation with idempotency and audit tracking.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class WebhookService {

    private final WebhookEventRepository webhookEventRepository;
    private final PaymentRepository paymentRepository;
    private final SubscriptionRepository subscriptionRepository;
    private final SubscriptionManagementService subscriptionManagementService;
    
    @Value("${razorpay.webhook.secret:}")
    private String webhookSecret;

    @Transactional
    public void processWebhook(String payload, String signature) throws Exception {
        processWebhook(payload, signature, null);
    }

    /**
     * Entry point for all Razorpay webhook events.
     * Validates signature before persisting anything and ensures exactly-once processing.
     */
    @Transactional
    public void processWebhook(String payload, String signature, String headerEventId) throws Exception {
        // 1. Verify secret & HMAC signature BEFORE parsing or touching the database
        if (webhookSecret == null || webhookSecret.isBlank()) {
            log.error("CRITICAL: Razorpay Webhook Secret is not configured!");
            throw new IllegalStateException("Razorpay Webhook Secret is not configured. Webhook processing aborted.");
        }
        if (signature == null || signature.isBlank()) {
            throw new SecurityException("Missing Webhook Signature");
        }

        boolean isValid = false;
        try {
            isValid = Utils.verifyWebhookSignature(payload, signature, webhookSecret.trim());
        } catch (Exception e) {
            log.error("Signature verification error for incoming webhook", e);
        }
        if (!isValid) {
            log.error("Unauthorized Webhook signature received");
            throw new SecurityException("Invalid Signature");
        }

        // 2. Parse verified payload and derive a deterministic eventId
        JSONObject json = new JSONObject(payload);
        String eventId = resolveEventId(json, payload, headerEventId);

        // 3. Idempotency Check (handle concurrent duplicate event inserts safely)
        WebhookEvent event = webhookEventRepository.findByEventId(eventId).orElse(null);
        if (event != null) {
            if (event.getStatus() == WebhookEventStatus.PROCESSED) {
                log.info("Duplicate Webhook event {} received, skipping", eventId);
                return;
            }
        } else {
            try {
                event = WebhookEvent.builder()
                        .eventId(eventId)
                        .payload(payload)
                        .status(WebhookEventStatus.RECEIVED)
                        .build();
                webhookEventRepository.saveAndFlush(event);
            } catch (DataIntegrityViolationException ex) {
                WebhookEvent existing = webhookEventRepository.findByEventId(eventId).orElse(null);
                if (existing != null && existing.getStatus() == WebhookEventStatus.PROCESSED) {
                    log.info("Concurrent duplicate Webhook event {} already processed, skipping", eventId);
                    return;
                }
                if (existing == null) {
                    log.info("Concurrent duplicate Webhook event {} insertion raced; skipping", eventId);
                    return;
                }
                event = existing;
            }
        }

        // 4. Process Event (Transactionally; let exceptions propagate so controller returns non-200)
        String eventType = json.getString("event");
        log.info("Processing Razorpay event: {}", eventType);

        switch (eventType) {
            case "subscription.charged":
                handleSubscriptionCharged(json);
                break;
            case "subscription.activated":
                handleSubscriptionActivated(json);
                break;
            case "subscription.cancelled":
                handleSubscriptionCancelled(json);
                break;
            case "order.paid":
                handleOrderPaid(json);
                break;
            case "payment.captured":
                handlePaymentCaptured(json);
                break;
            case "payment.failed":
                handlePaymentFailed(json);
                break;
            default:
                log.info("Webhook event type ignored: {}", eventType);
        }
        event.setStatus(WebhookEventStatus.PROCESSED);
        webhookEventRepository.save(event);
    }

    private String resolveEventId(JSONObject json, String payload, String headerEventId) throws Exception {
        String bodyId = json.optString("id", "").trim();
        if (!bodyId.isEmpty()) {
            return bodyId;
        }
        if (headerEventId != null && !headerEventId.isBlank()) {
            return headerEventId.trim();
        }
        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        byte[] hash = digest.digest(payload.getBytes(StandardCharsets.UTF_8));
        StringBuilder hex = new StringBuilder("evt_");
        for (byte b : hash) {
            hex.append(String.format("%02x", b));
        }
        return hex.toString();
    }

    private void handleOrderPaid(JSONObject json) {
        JSONObject orderEntity = json.getJSONObject("payload").getJSONObject("order").getJSONObject("entity");
        String orderId = orderEntity.getString("id");
        processSuccessPayment(orderId, null);
    }

    private void handlePaymentCaptured(JSONObject json) {
        JSONObject paymentEntity = json.getJSONObject("payload").getJSONObject("payment").getJSONObject("entity");
        String orderId = paymentEntity.getString("order_id");
        String paymentId = paymentEntity.getString("id");
        processSuccessPayment(orderId, paymentId);
    }

    /**
     * Atomic activation of subscription from successful payment.
     */
    private void processSuccessPayment(String orderId, String paymentId) {
        paymentRepository.findByRazorpayOrderId(orderId).ifPresent(payment -> {
            if (payment.getStatus() != PaymentStatus.SUCCESS) {
                if (paymentId != null) {
                    payment.setRazorpayPaymentId(paymentId);
                }
                payment.setStatus(PaymentStatus.SUCCESS);
                paymentRepository.save(payment);

                User user = payment.getUser();
                PlanType plan = payment.getPlanType() != null 
                        ? payment.getPlanType()
                        : java.util.Optional.ofNullable(payment.getSubscription())
                                .map(Subscription::getPlanType)
                                .orElse(PlanType.PRO_PLUS);
                
                subscriptionManagementService.changePlan(user, plan, null);
                
                log.info("Webhook: Activated plan ({}) for user {}", plan, user.getUsername());
            }
        });
    }

    private void handlePaymentFailed(JSONObject json) {
        JSONObject paymentEntity = json.getJSONObject("payload").getJSONObject("payment").getJSONObject("entity");
        String orderId = paymentEntity.getString("order_id");
        
        paymentRepository.findByRazorpayOrderId(orderId).ifPresent(payment -> {
            if (payment.getStatus() == PaymentStatus.SUCCESS) {
                log.warn("Webhook: Ignoring payment.failed for already succeeded order {}", orderId);
                return;
            }
            payment.setStatus(PaymentStatus.FAILED);
            paymentRepository.save(payment);
            
            if (payment.getSubscription() != null) {
                payment.getSubscription().setStatus(SubscriptionStatus.PAYMENT_PENDING);
                subscriptionRepository.save(payment.getSubscription());
            }
            log.warn("Webhook: Payment failed for order {}", orderId);
        });
    }

    private void handleSubscriptionCancelled(JSONObject json) {
        JSONObject subEntity = json.getJSONObject("payload").getJSONObject("subscription").getJSONObject("entity");
        String subId = subEntity.getString("id");

        subscriptionManagementService.handleSubscriptionCancelled(subId);
        log.info("Webhook: Subscription {} cancelled remotely", subId);
    }

    private void handleSubscriptionCharged(JSONObject json) {
        JSONObject payload = json.getJSONObject("payload");
        JSONObject subEntity = payload.getJSONObject("subscription").getJSONObject("entity");
        JSONObject paymentEntity = payload.getJSONObject("payment").getJSONObject("entity");
        
        String subscriptionId = subEntity.getString("id");
        String paymentId = paymentEntity.getString("id");
        String orderId = paymentEntity.getString("order_id");
        BigDecimal amount = BigDecimal.valueOf(paymentEntity.getLong("amount")).movePointLeft(2);
        String currency = paymentEntity.getString("currency");
        
        subscriptionRepository.findByRazorpaySubscriptionId(subscriptionId).ifPresent(sub -> {
            Payment payment = paymentRepository.findByRazorpayOrderId(orderId)
                    .orElseGet(() -> {
                        return paymentRepository.findByRazorpayOrderId(subscriptionId)
                                .orElseGet(() -> Payment.builder()
                                        .user(sub.getUser())
                                        .subscription(sub)
                                        .planType(sub.getPlanType())
                                        .paymentProvider("RAZORPAY")
                                        .razorpayOrderId(orderId)
                                        .amount(amount)
                                        .currency(currency)
                                        .status(PaymentStatus.PENDING)
                                        .build());
                    });
            
            if (payment.getStatus() != PaymentStatus.SUCCESS) {
                if (payment.getPlanType() == null) {
                    payment.setPlanType(sub.getPlanType());
                }
                if (payment.getPaymentProvider() == null || payment.getPaymentProvider().isBlank()) {
                    payment.setPaymentProvider("RAZORPAY");
                }
                payment.setRazorpayOrderId(orderId);
                payment.setRazorpayPaymentId(paymentId);
                payment.setStatus(PaymentStatus.SUCCESS);
                paymentRepository.save(payment);
                
                User user = sub.getUser();
                PlanType plan = sub.getPlanType();
                if (plan != null && plan == user.getPlanType()) {
                    subscriptionManagementService.renewSubscription(user, sub, subscriptionId);
                } else {
                    subscriptionManagementService.changePlan(user, plan, subscriptionId);
                }
                log.info("Webhook subscription.charged: Activated/Renewed plan ({}) for user {}", plan, user.getUsername());
            }
        });
    }

    private void handleSubscriptionActivated(JSONObject json) {
        JSONObject subEntity = json.getJSONObject("payload").getJSONObject("subscription").getJSONObject("entity");
        String subscriptionId = subEntity.getString("id");
        
        subscriptionRepository.findByRazorpaySubscriptionId(subscriptionId).ifPresent(sub -> {
            sub.setStatus(SubscriptionStatus.ACTIVE);
            subscriptionRepository.save(sub);
            
            User user = sub.getUser();
            subscriptionManagementService.changePlan(user, sub.getPlanType(), subscriptionId);
            log.info("Webhook subscription.activated: Subscription {} active for user {}", subscriptionId, user.getUsername());
        });
    }
}
