package com.speakit.billing.controller;
import com.speakit.billing.entity.Payment;

import com.razorpay.RazorpayException;
import com.speakit.billing.dto.AppleVerificationRequest;
import com.speakit.billing.dto.PaymentOrderRequest;
import com.speakit.billing.dto.PaymentOrderResponse;
import com.speakit.billing.dto.PaymentVerificationRequest;
import com.speakit.billing.dto.PaymentHistoryDto;
import com.speakit.billing.dto.ProrationQuoteResponse;
import com.speakit.billing.dto.PlanDowngradeRequest;
import com.speakit.billing.entity.PlanType;
import com.speakit.user.entity.User;
import com.speakit.user.service.UserService;
import com.speakit.billing.repository.PaymentRepository;
import com.speakit.billing.repository.SubscriptionRepository;
import com.speakit.billing.service.RazorpayService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;
import org.springframework.data.web.PagedModel;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import com.speakit.billing.service.SubscriptionManagementService;

@RestController
@RequestMapping("/api/v1/payments")
@RequiredArgsConstructor
@Slf4j
public class PaymentController {

    private final RazorpayService razorpayService;
    private final UserService userService;
    private final PaymentRepository paymentRepository;
    private final SubscriptionRepository subscriptionRepository;
    private final SubscriptionManagementService subscriptionManagementService;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.speakit.notification.service.EmailService emailService;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.speakit.billing.service.PaymentReceiptPdfService paymentReceiptPdfService;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.speakit.billing.repository.PaymentReceiptAuditRepository paymentReceiptAuditRepository;

    @org.springframework.beans.factory.annotation.Value("${apple.storekit.sandbox-mode-enabled:false}")
    private boolean sandboxModeEnabled;

    void setSandboxModeEnabled(boolean sandboxModeEnabled) {
        this.sandboxModeEnabled = sandboxModeEnabled;
    }

    private @Nullable Long requireUserId(HttpServletRequest request) {
        Object userId = request.getAttribute("userId");
        return userId instanceof Long id ? id : null;
    }

    @GetMapping("/proration-quote")
    public ResponseEntity<ProrationQuoteResponse> getProrationQuote(
            @RequestParam String targetPlan,
            @RequestParam(required = false, defaultValue = "INR") String currency,
            HttpServletRequest httpRequest) {

        Long userId = requireUserId(httpRequest);
        if (userId == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        User user = userService.getUserById(userId);
        PlanType plan = PlanType.valueOf(targetPlan.toUpperCase());
        ProrationQuoteResponse quote = subscriptionManagementService.calculateProrationQuote(user, plan, currency);
        return ResponseEntity.ok(quote);
    }

    @PostMapping("/create-order")
    public ResponseEntity<PaymentOrderResponse> createOrder(
            @RequestBody PaymentOrderRequest request,
            HttpServletRequest httpRequest) throws RazorpayException {

        Long userId = requireUserId(httpRequest);
        if (userId == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        User user = userService.getUserById(userId);

        PaymentOrderResponse response = razorpayService.createOrder(request, user);
        return ResponseEntity.ok(response);
    }

    @PostMapping("/verify")
    public ResponseEntity<String> verifyPayment(
            @RequestBody PaymentVerificationRequest request,
            HttpServletRequest httpRequest) {

        Long userId = requireUserId(httpRequest);
        if (userId == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        User user = userService.getUserById(userId);

        boolean isValid = razorpayService.verifyPayment(request, user);
        if (isValid) {
            return ResponseEntity.ok("Payment verified and subscription activated");
        } else {
            return ResponseEntity.badRequest().body("Invalid payment signature");
        }
    }

    @PostMapping("/downgrade-free")
    public ResponseEntity<String> downgradeToFree(HttpServletRequest httpRequest) {
        Long userId = requireUserId(httpRequest);
        if (userId == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        User user = userService.getUserById(userId);
        PlanType prevPlan = user.getPlanType();
        subscriptionManagementService.demoteUserToFree(user);
        subscriptionManagementService.recordDowngradeAudit(user, prevPlan, PlanType.FREE, "INTERNAL");
        return ResponseEntity.ok("Downgraded to Free tier successfully");
    }

    @PostMapping("/downgrade")
    public ResponseEntity<String> downgradePlan(
            @RequestParam(required = false) PlanType targetPlan,
            @RequestBody(required = false) PlanDowngradeRequest body,
            HttpServletRequest httpRequest) {
        Long userId = requireUserId(httpRequest);
        if (userId == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        PlanType plan = targetPlan != null ? targetPlan : (body != null ? body.getTargetPlan() : null);
        if (plan == null) {
            return ResponseEntity.badRequest().body("targetPlan is required");
        }
        User user = userService.getUserById(userId);
        PlanType prevPlan = user.getPlanType();
        if (plan == PlanType.FREE) {
            subscriptionManagementService.demoteUserToFree(user);
            subscriptionManagementService.recordDowngradeAudit(user, prevPlan, PlanType.FREE, "INTERNAL");
            return ResponseEntity.ok("Downgraded to Free tier successfully");
        } else if (plan.isLowerThan(prevPlan)) {
            subscriptionManagementService.scheduleDowngrade(user, plan);
            subscriptionManagementService.recordDowngradeAudit(user, prevPlan, plan, null);
            return ResponseEntity.ok("Downgrade to " + plan.name() + " scheduled for period end");
        } else {
            return ResponseEntity.badRequest().body("Target plan is not a downgrade");
        }
    }

    @PostMapping("/cancel")
    public ResponseEntity<String> cancelSubscription(HttpServletRequest httpRequest) {
        Long userId = requireUserId(httpRequest);
        if (userId == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        User user = userService.getUserById(userId);
        subscriptionManagementService.cancelSubscription(user);
        subscriptionManagementService.recordCancellationAudit(user, null);
        return ResponseEntity.ok("Subscription scheduled for cancellation at period end");
    }

    @GetMapping("/history")
    public ResponseEntity<PagedModel<PaymentHistoryDto>> getPaymentHistory(
            HttpServletRequest request,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        Long userId = requireUserId(request);
        if (userId == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }

        Page<PaymentHistoryDto> historyPage = paymentRepository
                .findByUserIdOrderByCreatedAtDesc(userId, com.speakit.shared.util.PaginationUtils.boundedPageRequest(page, size))
                .map(payment -> {
                    com.speakit.billing.entity.PlanType resolvedPlan = payment.getPlanType();
                    if (resolvedPlan == null && payment.getSubscription() != null) {
                        resolvedPlan = payment.getSubscription().getPlanType();
                    }
                    String rawPlan = resolvedPlan != null ? resolvedPlan.name() : "N/A";
                    String normalPlan = switch (rawPlan) {
                        case "PRO" -> "Pro";
                        case "PRO_PLUS" -> "Pro Plus";
                        case "ENTERPRISE" -> "Enterprise";
                        case "FREE" -> "Free";
                        default -> rawPlan;
                    };
                    boolean isApple = "APPLE_STOREKIT".equalsIgnoreCase(payment.getPaymentProvider())
                            || (payment.getRazorpayOrderId() != null && payment.getRazorpayOrderId().startsWith("apple_"));
                    String provider = isApple ? "APPLE_STOREKIT" : (payment.getPaymentProvider() != null ? payment.getPaymentProvider() : "RAZORPAY");
                    String method = isApple ? "In-App Purchase (Apple ID)" : (payment.getPaymentMethod() != null ? payment.getPaymentMethod() : "Razorpay");
                    String txId = isApple
                            ? (payment.getRazorpayPaymentId() != null ? payment.getRazorpayPaymentId() : payment.getRazorpayOrderId().replace("apple_", ""))
                            : (payment.getRazorpayPaymentId() != null ? payment.getRazorpayPaymentId() : payment.getRazorpayOrderId());
                    String note = (payment.getNotes() != null && !payment.getNotes().isBlank())
                            ? payment.getNotes()
                            : (isApple ? "Invoices for App Store purchases are sent to your Apple ID email. You can view your purchase history in your Apple account settings." : null);

                    return PaymentHistoryDto.builder()
                            .id(payment.getId())
                            .planName(normalPlan)
                            .amount(payment.getAmount())
                            .currency(payment.getCurrency())
                            .status(payment.getStatus().name())
                            .razorpayOrderId(payment.getRazorpayOrderId())
                            .paymentProvider(provider)
                            .paymentMethod(method)
                            .transactionId(txId)
                            .invoiceNote(note)
                            .createdAt(payment.getCreatedAt())
                            .build();
                });

        return ResponseEntity.ok(new PagedModel<>(historyPage));
    }

    /**
     * POST /api/v1/payments/apple/verify
     *
     * Called by the iOS app after a successful StoreKit 2 purchase.
     * Maps the Apple productId to the internal PlanType and immediately upgrades
     * the user's plan in the database.
     * Also records an informational transaction in the payments table for Billing History audit.
     *
     * Note: Full Apple JWS receipt verification (App Store Server API) requires a
     * paid Apple Developer account. For StoreKit local/sandbox testing we trust the
     * productId directly. When a paid account is active, add JWS token validation here.
     */
    @PostMapping("/apple/verify")
    public ResponseEntity<String> verifyApplePurchase(
            @Valid @RequestBody AppleVerificationRequest request,
            HttpServletRequest httpRequest) {

        Long userId = requireUserId(httpRequest);
        if (userId == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }

        // Security Guard: Prevent unverified StoreKit upgrades in production when App Store Server API is unconfigured.
        if (!sandboxModeEnabled) {
            log.warn("Apple StoreKit unverified upgrade attempt rejected in production for userId: {}", userId);
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body("Apple StoreKit sandbox verification is disabled in production. App Store Server API JWS receipt validation is required.");
        }

        // Map StoreKit productId → internal PlanType
        PlanType newPlan = switch (request.getProductId() != null ? request.getProductId() : "") {
            case "com.speakit.pro"     -> PlanType.PRO;
            case "com.speakit.proplus" -> PlanType.PRO_PLUS;
            default -> null;
        };

        if (newPlan == null) {
            log.warn("Apple verification: unknown productId for userId {}", userId);
            return ResponseEntity.badRequest().body("Unknown product ID");
        }

        User user = userService.getUserById(userId);
        String currency = (request.getCurrency() != null && !request.getCurrency().isBlank()) ? request.getCurrency() : "INR";
        ProrationQuoteResponse quote = subscriptionManagementService.calculateProrationQuote(user, newPlan, currency);

        // Use the Apple transactionId as the gateway subscription ID for audit trail
        String gatewayRef = "apple_" + request.getTransactionId();
        subscriptionManagementService.upgradeUser(user, newPlan, gatewayRef);

        // Record informational payment history record for Apple StoreKit purchase
        try {
            String baseAppleOrderId = "apple_" + request.getTransactionId();
            String appleOrderId = paymentRepository.findByRazorpayOrderId(baseAppleOrderId).isEmpty()
                    ? baseAppleOrderId
                    : baseAppleOrderId + "_" + System.currentTimeMillis();

            java.math.BigDecimal amount = request.getAmount();
            if (amount == null || amount.compareTo(java.math.BigDecimal.ZERO) <= 0) {
                amount = (quote != null && quote.getAmountToPay() != null)
                        ? quote.getAmountToPay()
                        : (newPlan == PlanType.PRO_PLUS ? java.math.BigDecimal.valueOf(1499.00) : java.math.BigDecimal.valueOf(799.00));
            }

            com.speakit.billing.entity.Subscription activeSub = subscriptionRepository
                    .findFirstByUserAndStatusOrderByIdDesc(user, com.speakit.billing.entity.SubscriptionStatus.ACTIVE)
                    .orElse(null);

            String note = (quote != null && quote.isUpgrade())
                    ? quote.getDescription()
                    : "Apple StoreKit purchase for " + newPlan.name() + " plan. Invoices are sent to your Apple ID email.";

            Payment applePayment = Payment.builder()
                    .user(user)
                    .subscription(activeSub)
                    .planType(newPlan)
                    .razorpayOrderId(appleOrderId)
                    .razorpayPaymentId(request.getTransactionId())
                    .amount(amount)
                    .currency(currency)
                    .paymentProvider("APPLE_STOREKIT")
                    .paymentMethod("In-App Purchase (Apple ID)")
                    .notes(note)
                    .status(com.speakit.billing.entity.PaymentStatus.SUCCESS)
                    .build();

            paymentRepository.save(applePayment);
            log.info("Recorded Apple StoreKit payment in billing history: userId={} txId={} orderId={} amount={} {} note={}",
                    userId, request.getTransactionId(), appleOrderId, amount, currency, note);
        } catch (Exception e) {
            log.error("Failed to record Apple StoreKit payment history for userId={}: {}", userId, e.getMessage(), e);
        }

        log.info("Apple StoreKit purchase verified: userId={} productId={} plan={} transactionId={}",
                userId, request.getProductId(), newPlan, request.getTransactionId());

        return ResponseEntity.ok("Apple purchase verified and plan updated to " + newPlan.name());
    }

    @PostMapping("/{id}/email-receipt")
    public ResponseEntity<java.util.Map<String, String>> emailPaymentReceipt(
            @PathVariable Long id,
            HttpServletRequest request
    ) {
        Long userId = requireUserId(request);
        if (userId == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        User user = userService.getUserById(userId);
        if (user.getEmail() == null || user.getEmail().isBlank()) {
            return ResponseEntity.badRequest().body(java.util.Map.of("message", "No registered email address on account."));
        }

        Payment payment = paymentRepository.findById(id).orElse(null);
        if (payment == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(java.util.Map.of("message", "Payment record not found."));
        }
        if (payment.getUser() == null || !payment.getUser().getId().equals(userId)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(java.util.Map.of("message", "Access denied."));
        }
        if (emailService == null) {
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(java.util.Map.of("message", "Email service unavailable."));
        }

        PlanType resolvedPlan = payment.getPlanType();
        if (resolvedPlan == null && payment.getSubscription() != null) {
            resolvedPlan = payment.getSubscription().getPlanType();
        }
        String rawPlan = resolvedPlan != null ? resolvedPlan.name() : "N/A";
        String normalPlan = switch (rawPlan) {
            case "PRO" -> "Pro";
            case "PRO_PLUS" -> "Pro Plus";
            case "ENTERPRISE" -> "Enterprise";
            case "FREE" -> "Free";
            default -> rawPlan;
        };
        boolean isApple = "APPLE_STOREKIT".equalsIgnoreCase(payment.getPaymentProvider())
                || (payment.getRazorpayOrderId() != null && payment.getRazorpayOrderId().startsWith("apple_"));
        String method = isApple
                ? "Apple StoreKit 2"
                : (payment.getPaymentMethod() != null ? payment.getPaymentMethod() : "Razorpay Gateway");
        String txRef = payment.getRazorpayPaymentId() != null && !payment.getRazorpayPaymentId().isBlank()
                ? payment.getRazorpayPaymentId()
                : payment.getRazorpayOrderId();
        String recipientName = (user.getFullName() != null && !user.getFullName().isBlank())
                ? user.getFullName()
                : user.getUsername();
        String amountFormatted = payment.getCurrency() + " " + payment.getAmount().stripTrailingZeros().toPlainString();
        String issuedDate = payment.getCreatedAt() != null ? payment.getCreatedAt().toString() : java.time.Instant.now().toString();

        byte[] pdfBytes = null;
        String pdfFilename = null;
        if (paymentReceiptPdfService != null) {
            try {
                pdfBytes = paymentReceiptPdfService.generateReceiptPdf(payment, user);
                String safeRef = (txRef != null ? txRef : String.valueOf(id)).replaceAll("[^a-zA-Z0-9._-]", "_");
                pdfFilename = "speakit-receipt-" + safeRef + ".pdf";
            } catch (java.io.IOException e) {
                log.warn("Could not generate PDF attachment for receipt email (payment {}): {}", id, e.getMessage());
            }
        }

        emailService.sendPaymentReceiptEmail(
                user.getEmail(),
                recipientName,
                normalPlan,
                amountFormatted,
                method,
                payment.getStatus().name(),
                payment.getRazorpayOrderId(),
                txRef != null ? txRef : "N/A",
                issuedDate,
                pdfBytes,
                pdfFilename
        );

        recordReceiptAudit(payment, user, "EMAIL_RECEIPT", user.getEmail(), "SUCCESS", null, request);
        return ResponseEntity.ok(java.util.Map.of("message", "Receipt sent to " + user.getEmail()));
    }

    @GetMapping("/{id}/receipt-pdf")
    public ResponseEntity<byte[]> downloadPaymentReceiptPdf(
            @PathVariable Long id,
            @RequestParam(defaultValue = "false") boolean inline,
            HttpServletRequest request
    ) {
        Long userId = requireUserId(request);
        if (userId == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        Payment payment = paymentRepository.findById(id).orElse(null);
        if (payment == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).build();
        }
        if (payment.getUser() == null || !payment.getUser().getId().equals(userId)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }
        if (paymentReceiptPdfService == null) {
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).build();
        }

        User user = userService.getUserById(userId);
        String actionType = inline ? "VIEW_PDF" : "DOWNLOAD_PDF";
        try {
            byte[] pdfBytes = paymentReceiptPdfService.generateReceiptPdf(payment, user);
            String txRef = payment.getRazorpayPaymentId() != null && !payment.getRazorpayPaymentId().isBlank()
                    ? payment.getRazorpayPaymentId()
                    : (payment.getRazorpayOrderId() != null ? payment.getRazorpayOrderId() : String.valueOf(id));
            String safeRef = txRef.replaceAll("[^a-zA-Z0-9._-]", "_");
            String disposition = (inline ? "inline" : "attachment") + "; filename=\"speakit-receipt-" + safeRef + ".pdf\"";

            recordReceiptAudit(payment, user, actionType, null, "SUCCESS", null, request);
            return ResponseEntity.ok()
                    .contentType(org.springframework.http.MediaType.APPLICATION_PDF)
                    .header(org.springframework.http.HttpHeaders.CONTENT_DISPOSITION, disposition)
                    .body(pdfBytes);
        } catch (java.io.IOException e) {
            log.error("Failed to generate PDF receipt for payment {} (user {}): {}", id, userId, e.getMessage());
            recordReceiptAudit(payment, user, actionType, null, "FAILED", e.getMessage(), request);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }

    private void recordReceiptAudit(
            Payment payment,
            User user,
            String actionType,
            String recipientEmail,
            String status,
            String errorMessage,
            HttpServletRequest request) {
        if (paymentReceiptAuditRepository == null) return;
        try {
            String forwardedFor = request != null ? request.getHeader("X-Forwarded-For") : null;
            String ipAddress = (forwardedFor != null && !forwardedFor.isBlank())
                    ? forwardedFor.split(",")[0].trim()
                    : (request != null ? request.getRemoteAddr() : null);
            String userAgent = request != null ? request.getHeader("User-Agent") : null;
            if (userAgent != null && userAgent.length() > 500) {
                userAgent = userAgent.substring(0, 500);
            }
            String safeError = errorMessage != null && errorMessage.length() > 1000
                    ? errorMessage.substring(0, 1000)
                    : errorMessage;

            paymentReceiptAuditRepository.save(com.speakit.billing.entity.PaymentReceiptAudit.builder()
                    .payment(payment)
                    .user(user)
                    .actionType(actionType)
                    .recipientEmail(recipientEmail)
                    .status(status)
                    .ipAddress(ipAddress != null && ipAddress.length() > 64 ? ipAddress.substring(0, 64) : ipAddress)
                    .userAgent(userAgent)
                    .errorMessage(safeError)
                    .build());
        } catch (Exception ex) {
            log.warn("Failed to persist payment receipt audit ({} for payment {}): {}",
                    actionType, payment != null ? payment.getId() : null, ex.getMessage());
        }
    }
}
