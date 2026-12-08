package com.speakit.contact.controller;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.speakit.shared.aspect.RateLimitAction;
import com.speakit.shared.aspect.RateLimited;
import com.speakit.contact.dto.ContactRequest;
import com.speakit.contact.service.ContactService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.Duration;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/contact")
@lombok.extern.slf4j.Slf4j
public class ContactController {

    private final ContactService contactService;

    public ContactController(ContactService contactService) {
        this.contactService = contactService;
    }

    // Bounded, auto-expiring Replay Protection Cache (RequestID -> Present)
    private static final long REPLAY_WINDOW_MS = 300000; // 5 minutes
    private final Cache<String, Boolean> requestIds = Caffeine.newBuilder()
            .expireAfterWrite(Duration.ofMillis(REPLAY_WINDOW_MS))
            .maximumSize(5_000)
            .build();

    /**
     * Handles public contact form submissions.
     *
     * Security:
     * - Write-Only Sink: POST only.
     * - Defense-in-Depth: Multi-layered rate limiting (IP + Email).
     * - Replay Protection: Validates X-Request-ID header.
     * - Bot Protection: Honeypot field and Fingerprinting.
     */
    @RateLimited(action = RateLimitAction.PUBLIC)
    @PostMapping
    public ResponseEntity<Map<String, String>> submitContact(
            @Valid @RequestBody ContactRequest request,
            @RequestHeader(value = "X-Request-ID", required = false) String headerRequestId,
            HttpServletRequest httpRequest) {
        String requestId = (headerRequestId != null && !headerRequestId.isEmpty())
                ? headerRequestId
                : UUID.randomUUID().toString();

        // 1. Replay Protection (Atomic, bounded Caffeine cache)
        if (requestIds.asMap().putIfAbsent(requestId, Boolean.TRUE) != null) {
            // Replay detected, return success but don't process (Idempotency)
            log.warn("Replay detected for RequestId: {}. Blocking duplicate execution.", requestId);
            return ResponseEntity.ok(Map.of("message", "Your message has been received."));
        }

        // 2. Process
        String ipAddress = com.speakit.shared.util.IpUtil.getClientIp(httpRequest);
        contactService.handleSubmission(request, ipAddress, requestId);

        return ResponseEntity.ok(Map.of("message", "Your message has been received."));
    }
}
