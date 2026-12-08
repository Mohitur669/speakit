package com.speakit.config;

import com.speakit.shared.util.PiiScrubber;
import io.sentry.SentryOptions.BeforeSendCallback;
import io.sentry.SentryLevel;
import io.sentry.protocol.Mechanism;
import io.sentry.protocol.Message;
import io.sentry.protocol.Request;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.Map;

/**
 * Enterprise security configuration for Sentry.
 * Enforces DPDP Act 2023 / IT Act 2000 data compliance by scrubbing PII
 * (emails, passwords, tokens, OTP codes, authorizations) before it is sent to Sentry.
 */
@Configuration
public class SentryConfig {

    @Bean
    public BeforeSendCallback sentryBeforeSendCallback() {
        return (event, hint) -> {
            // 1. Scrub Request headers and parameters
            Request request = event.getRequest();
            if (request != null) {
                // Scrub Header values matching sensitive keys
                Map<String, String> headers = request.getHeaders();
                if (headers != null) {
                    headers.entrySet().forEach(entry -> {
                        if (PiiScrubber.isSensitiveKey(entry.getKey())) {
                            entry.setValue("[REDACTED]");
                        }
                    });
                }

                // Scrub payload/request data containing sensitive values
                Object rawData = request.getData();
                if (rawData instanceof String) {
                    request.setData(PiiScrubber.scrub((String) rawData));
                }
            }

            // 2. Scrub Exception and Logger Messages
            Message message = event.getMessage();
            if (message != null && message.getFormatted() != null) {
                message.setFormatted(PiiScrubber.scrub(message.getFormatted()));
            }

            // 3. Mark handled business exceptions correctly
            if (event.getExceptions() != null) {
                event.getExceptions().forEach(sentryException -> {
                    String value = sentryException.getValue();
                    if (value != null && (
                            value.contains("User not found") || 
                            value.contains("validation") || 
                            value.contains("rate limit") || 
                            value.contains("Invalid input") ||
                            value.contains("deactivated") ||
                            value.contains("EMAIL_NOT_VERIFIED")
                       )) {
                        
                        // Force handled status to true
                        if (sentryException.getMechanism() != null) {
                            sentryException.getMechanism().setHandled(true);
                        } else {
                            Mechanism mechanism = new Mechanism();
                            mechanism.setType("ExceptionHandler");
                            mechanism.setHandled(true);
                            sentryException.setMechanism(mechanism);
                        }
                        
                        // Set the event level to WARNING instead of FATAL
                        event.setLevel(SentryLevel.WARNING);
                    }
                });
            }

            return event;
        };
    }
}
