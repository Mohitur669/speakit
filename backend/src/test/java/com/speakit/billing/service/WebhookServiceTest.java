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
import java.nio.charset.StandardCharsets;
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
}
