package com.speakit.shared.util;

import java.util.regex.Pattern;

/**
 * Shared PII and secret scrubbing utility for application logs and Sentry telemetry.
 */
public final class PiiScrubber {

    private static final Pattern EMAIL_PATTERN = Pattern.compile(
            "[a-zA-Z0-9_+&*-]+(?:\\.[a-zA-Z0-9_+&*-]+)*@(?:[a-zA-Z0-9-]+\\.)+[a-zA-Z]{2,7}"
    );

    private static final Pattern SENSITIVE_JSON_PATTERN = Pattern.compile(
            "(?i)\"(password|otp|token|jwt|secret|key|authorization|credential)\"\\s*:\\s*\"[^\"]+\""
    );

    private static final Pattern SENSITIVE_QUERY_PATTERN = Pattern.compile(
            "(?i)(password|otp|token|jwt|secret|key|authorization|credential)=[^&\\s]+"
    );

    private static final Pattern SENSITIVE_KEY_NAME_PATTERN = Pattern.compile(
            "(?i)(password|otp|token|jwt|secret|key|authorization|credential)"
    );

    private PiiScrubber() {}

    public static String scrub(String input) {
        if (input == null || input.isBlank()) {
            return input;
        }
        String scrubbed = EMAIL_PATTERN.matcher(input).replaceAll("[EMAIL_REDACTED]");
        scrubbed = SENSITIVE_JSON_PATTERN.matcher(scrubbed).replaceAll("\"$1\":\"[REDACTED]\"");
        scrubbed = SENSITIVE_QUERY_PATTERN.matcher(scrubbed).replaceAll("$1=[REDACTED]");
        return scrubbed;
    }

    public static boolean isSensitiveKey(String key) {
        return key != null && SENSITIVE_KEY_NAME_PATTERN.matcher(key).find();
    }
}
