package com.speakit.billing.service;

import com.razorpay.Utils;
import com.speakit.billing.controller.WebhookController;
import com.speakit.billing.entity.Payment;
import com.speakit.billing.entity.PaymentStatus;
import com.speakit.billing.entity.PlanType;
import com.speakit.billing.entity.WebhookEvent;
import com.speakit.billing.entity.WebhookEventStatus;
import com.speakit.billing.repository.PaymentRepository;
import com.speakit.billing.repository.SubscriptionRepository;
import com.speakit.billing.repository.WebhookEventRepository;
import com.speakit.user.entity.User;
import jakarta.servlet.http.HttpServletRequest;
import org.json.JSONObject;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.ResponseEntity;
import org.springframework.test.util.ReflectionTestUtils;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class WebhookServiceTest {

    private static final String TEST_SECRET = "whsec_test_secret_12345";

    @Mock
    private WebhookEventRepository webhookEventRepository;

    @Mock
    private PaymentRepository paymentRepository;

    @Mock
    private SubscriptionRepository subscriptionRepository;

    @Mock
    private SubscriptionManagementService subscriptionManagementService;

    @InjectMocks
    private WebhookService webhookService;

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(webhookService, "webhookSecret", TEST_SECRET);
    }

    private String signPayload(String payload) throws Exception {
        Mac sha256 = Mac.getInstance("HmacSHA256");
        sha256.init(new SecretKeySpec(TEST_SECRET.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
        byte[] hash = sha256.doFinal(payload.getBytes(StandardCharsets.UTF_8));
        StringBuilder hex = new StringBuilder();
        for (byte b : hash) {
            hex.append(String.format("%02x", b));
        }
        return hex.toString();
    }

    @Test
    void processWebhook_unconfiguredSecret_throwsWithoutWritingDb() {
        ReflectionTestUtils.setField(webhookService, "webhookSecret", "");
        String payload = new JSONObject().put("id", "evt_123").put("event", "subscription.charged").toString();

        assertThrows(IllegalStateException.class, () ->
                webhookService.processWebhook(payload, "sig_123")
        );

        verify(webhookEventRepository, never()).save(any(WebhookEvent.class));
        verify(webhookEventRepository, never()).findByEventId(any());
    }

    @Test
    void processWebhook_invalidSignature_throwsWithoutWritingDb() {
        String payload = new JSONObject().put("id", "evt_bad").put("event", "order.paid").toString();

        assertThrows(Exception.class, () ->
                webhookService.processWebhook(payload, "invalid_signature")
        );

        verify(webhookEventRepository, never()).save(any(WebhookEvent.class));
        verify(webhookEventRepository, never()).findByEventId(any());
    }

    @Test
    void processWebhook_processingFailure_propagatesAndControllerReturnsNon200() throws Exception {
        String payload = new JSONObject()
                .put("id", "evt_fail")
                .put("event", "order.paid")
                .put("payload", new JSONObject().put("order", new JSONObject()
                        .put("entity", new JSONObject().put("id", "order_999"))))
                .toString();
        String sig = signPayload(payload);

        User user = User.builder().id(1L).username("alice").planType(PlanType.FREE).build();
        Payment payment = Payment.builder().id(5L).user(user).planType(PlanType.PRO)
                .razorpayOrderId("order_999").status(PaymentStatus.PENDING).build();

        when(webhookEventRepository.findByEventId("evt_fail")).thenReturn(Optional.empty());
        when(paymentRepository.findByRazorpayOrderId("order_999")).thenReturn(Optional.of(payment));
        doThrow(new RuntimeException("DB connection lost"))
                .when(subscriptionManagementService).changePlan(any(), any(), any());

        assertThrows(RuntimeException.class, () -> webhookService.processWebhook(payload, sig));

        // Reset payment status as @Transactional rollback would in production, then verify controller returns non-200
        payment.setStatus(PaymentStatus.PENDING);
        WebhookController controller = new WebhookController(webhookService);
        ResponseEntity<Map<String, String>> response = controller.handleRazorpayWebhook(
                payload, sig, mock(HttpServletRequest.class));
        assertTrue(response.getStatusCode().is4xxClientError() || response.getStatusCode().is5xxServerError(),
                "Controller must return non-200 so Razorpay retries");
    }

    @Test
    void processWebhook_missingId_usesHeaderEventIdWhenPresent() throws Exception {
        String payload = new JSONObject()
                .put("event", "payment.failed")
                .put("payload", new JSONObject().put("payment", new JSONObject()
                        .put("entity", new JSONObject().put("order_id", "order_hdr"))))
                .toString();
        String sig = signPayload(payload);

        HttpServletRequest req = mock(HttpServletRequest.class);
        when(req.getHeader("X-Razorpay-Event-Id")).thenReturn("evt_from_header_42");
        when(webhookEventRepository.findByEventId("evt_from_header_42")).thenReturn(Optional.empty());
        when(paymentRepository.findByRazorpayOrderId("order_hdr")).thenReturn(Optional.empty());

        WebhookController controller = new WebhookController(webhookService);
        ResponseEntity<Map<String, String>> response = controller.handleRazorpayWebhook(payload, sig, req);

        assertEquals(200, response.getStatusCode().value());
        ArgumentCaptor<WebhookEvent> captor = ArgumentCaptor.forClass(WebhookEvent.class);
        verify(webhookEventRepository, atLeastOnce()).save(captor.capture());
        assertEquals("evt_from_header_42", captor.getValue().getEventId());
    }

    @Test
    void processWebhook_missingId_usesDistinctDeterministicIdsAndDeduplicatesRetries() throws Exception {
        String payloadA = new JSONObject()
                .put("event", "payment.failed")
                .put("payload", new JSONObject().put("payment", new JSONObject()
                        .put("entity", new JSONObject().put("order_id", "order_A"))))
                .toString();
        String payloadB = new JSONObject()
                .put("event", "payment.failed")
                .put("payload", new JSONObject().put("payment", new JSONObject()
                        .put("entity", new JSONObject().put("order_id", "order_B"))))
                .toString();

        when(webhookEventRepository.findByEventId(any())).thenReturn(Optional.empty());
        when(paymentRepository.findByRazorpayOrderId(any())).thenReturn(Optional.empty());

        webhookService.processWebhook(payloadA, signPayload(payloadA));
        webhookService.processWebhook(payloadB, signPayload(payloadB));

        ArgumentCaptor<WebhookEvent> captor = ArgumentCaptor.forClass(WebhookEvent.class);
        verify(webhookEventRepository, atLeast(2)).save(captor.capture());

        String idA = captor.getAllValues().stream()
                .filter(e -> payloadA.equals(e.getPayload()))
                .map(WebhookEvent::getEventId)
                .findFirst().orElseThrow();
        String idB = captor.getAllValues().stream()
                .filter(e -> payloadB.equals(e.getPayload()))
                .map(WebhookEvent::getEventId)
                .findFirst().orElseThrow();

        assertNotEquals(idA, idB, "Different payloads missing 'id' must produce distinct eventIds");

        // Retry of payloadA when already PROCESSED should deduplicate using the exact same deterministic eventId
        reset(webhookEventRepository, paymentRepository);
        when(webhookEventRepository.findByEventId(idA)).thenReturn(Optional.of(
                WebhookEvent.builder().id(10L).eventId(idA).status(WebhookEventStatus.PROCESSED).build()
        ));

        webhookService.processWebhook(payloadA, signPayload(payloadA));

        verify(webhookEventRepository, never()).save(any());
        verify(paymentRepository, never()).findByRazorpayOrderId(any());
    }

    @Test
    void handleSubscriptionCharged_month2SamePlanRenewal_extendsPlanExpiryAndPopulatesPaymentFields() throws Exception {
        LocalDateTime initialExpiry = LocalDateTime.now().plusDays(1);
        User user = User.builder()
                .id(42L)
                .username("monthly_pro")
                .planType(PlanType.PRO)
                .subscriptionStatus(com.speakit.billing.entity.SubscriptionStatus.ACTIVE)
                .planExpiry(initialExpiry)
                .build();
        com.speakit.billing.entity.Subscription sub = com.speakit.billing.entity.Subscription.builder()
                .id(9L)
                .user(user)
                .planType(PlanType.PRO)
                .status(com.speakit.billing.entity.SubscriptionStatus.ACTIVE)
                .razorpaySubscriptionId("sub_live_month1")
                .currentPeriodEnd(initialExpiry)
                .build();

        SubscriptionManagementService realSubMgmt = new SubscriptionManagementService(
                mock(com.speakit.user.repository.UserRepository.class),
                subscriptionRepository,
                null,
                paymentRepository,
                mock(com.speakit.parameter.service.SystemParameterService.class),
                null
        );
        WebhookService serviceWithRealMgmt = new WebhookService(
                webhookEventRepository,
                paymentRepository,
                subscriptionRepository,
                realSubMgmt
        );
        ReflectionTestUtils.setField(serviceWithRealMgmt, "webhookSecret", TEST_SECRET);

        String payload = new JSONObject()
                .put("id", "evt_renewal_month2")
                .put("event", "subscription.charged")
                .put("payload", new JSONObject()
                        .put("subscription", new JSONObject().put("entity", new JSONObject().put("id", "sub_live_month1")))
                        .put("payment", new JSONObject().put("entity", new JSONObject()
                                .put("id", "pay_month2_001")
                                .put("order_id", "order_month2_001")
                                .put("amount", 79950)
                                .put("currency", "INR"))))
                .toString();

        when(webhookEventRepository.findByEventId("evt_renewal_month2")).thenReturn(Optional.empty());
        when(subscriptionRepository.findByRazorpaySubscriptionId("sub_live_month1")).thenReturn(Optional.of(sub));
        when(paymentRepository.findByRazorpayOrderId("order_month2_001")).thenReturn(Optional.empty());
        when(paymentRepository.findByRazorpayOrderId("sub_live_month1")).thenReturn(Optional.empty());

        serviceWithRealMgmt.processWebhook(payload, signPayload(payload));

        assertTrue(user.getPlanExpiry().isAfter(initialExpiry.plusDays(25)),
                "Month-2 renewal must extend user.planExpiry by one month, was: " + user.getPlanExpiry());
        assertTrue(sub.getCurrentPeriodEnd().isAfter(initialExpiry.plusDays(25)),
                "Month-2 renewal must extend subscription.currentPeriodEnd by one month");
        assertEquals(com.speakit.billing.entity.SubscriptionStatus.ACTIVE, sub.getStatus());

        ArgumentCaptor<Payment> paymentCaptor = ArgumentCaptor.forClass(Payment.class);
        verify(paymentRepository).save(paymentCaptor.capture());
        Payment saved = paymentCaptor.getValue();
        assertEquals(PlanType.PRO, saved.getPlanType());
        assertEquals("RAZORPAY", saved.getPaymentProvider());
        assertEquals(new BigDecimal("799.50"), saved.getAmount());
    }

    @Test
    void handlePaymentFailed_whenPaymentAlreadySucceeded_doesNotClobberSuccessOrDowngradeSub() throws Exception {
        User user = User.builder().id(88L).username("paid_user").planType(PlanType.PRO).build();
        com.speakit.billing.entity.Subscription sub = com.speakit.billing.entity.Subscription.builder()
                .id(12L)
                .user(user)
                .planType(PlanType.PRO)
                .status(com.speakit.billing.entity.SubscriptionStatus.ACTIVE)
                .build();
        Payment payment = Payment.builder()
                .id(77L)
                .user(user)
                .subscription(sub)
                .razorpayOrderId("order_already_paid")
                .status(PaymentStatus.SUCCESS)
                .build();

        String payload = new JSONObject()
                .put("id", "evt_late_failed")
                .put("event", "payment.failed")
                .put("payload", new JSONObject().put("payment", new JSONObject()
                        .put("entity", new JSONObject().put("order_id", "order_already_paid"))))
                .toString();

        when(webhookEventRepository.findByEventId("evt_late_failed")).thenReturn(Optional.empty());
        when(paymentRepository.findByRazorpayOrderId("order_already_paid")).thenReturn(Optional.of(payment));

        webhookService.processWebhook(payload, signPayload(payload));

        assertEquals(PaymentStatus.SUCCESS, payment.getStatus(), "Late payment.failed must never overwrite SUCCESS");
        assertEquals(com.speakit.billing.entity.SubscriptionStatus.ACTIVE, sub.getStatus(),
                "Late payment.failed must not demote active subscription of succeeded payment");
        verify(subscriptionRepository, never()).save(any());
    }

    @Test
    void processWebhook_concurrentDuplicateInsert_handlesDataIntegrityViolationWithout500() throws Exception {
        String payload = new JSONObject()
                .put("id", "evt_race_dup")
                .put("event", "payment.failed")
                .put("payload", new JSONObject().put("payment", new JSONObject()
                        .put("entity", new JSONObject().put("order_id", "order_race"))))
                .toString();
        String sig = signPayload(payload);

        WebhookEvent existingProcessed = WebhookEvent.builder()
                .id(99L)
                .eventId("evt_race_dup")
                .status(WebhookEventStatus.PROCESSED)
                .build();

        when(webhookEventRepository.findByEventId("evt_race_dup"))
                .thenReturn(Optional.empty())
                .thenReturn(Optional.of(existingProcessed));
        when(webhookEventRepository.saveAndFlush(any(WebhookEvent.class)))
                .thenThrow(new org.springframework.dao.DataIntegrityViolationException("duplicate key uk_webhook_event_id"));

        webhookService.processWebhook(payload, sig);

        verify(paymentRepository, never()).findByRazorpayOrderId(anyString());
    }
}
