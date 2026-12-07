package com.speakit.shared.util;

import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.AppenderBase;
import com.speakit.config.SentryConfig;
import io.sentry.Hint;
import io.sentry.SentryEvent;
import io.sentry.protocol.Message;
import io.sentry.protocol.Request;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ConsolidationInvariantsTest {

    private static final Path MAIN_JAVA = Path.of("src/main/java");

    @Test
    void unusedLogMaskingConverterIsDeletedAndPiiRegexesLiveInSinglePlace() throws Exception {
        assertFalse(Files.exists(MAIN_JAVA.resolve("com/speakit/shared/util/LogMaskingConverter.java")),
                "Unused LogMaskingConverter.java must be deleted");

        String appenderSrc = Files.readString(MAIN_JAVA.resolve("com/speakit/shared/util/LogMaskingAppender.java"));
        String sentrySrc = Files.readString(MAIN_JAVA.resolve("com/speakit/config/SentryConfig.java"));

        assertFalse(appenderSrc.contains("Pattern.compile"),
                "LogMaskingAppender must delegate regex scrubbing instead of defining its own Pattern");
        assertFalse(sentrySrc.contains("Pattern.compile"),
                "SentryConfig must delegate regex scrubbing instead of defining its own Pattern");
        assertFalse(sentrySrc.contains("replaceAll("),
                "SentryConfig must delegate string redaction to shared PiiScrubber");
    }

    @Test
    void s3ClientBuilderAndCycleEndCancellationAreDefinedInSingleSharedHelperEach() throws Exception {
        List<Path> s3BuilderFiles;
        try (var stream = Files.walk(MAIN_JAVA)) {
            s3BuilderFiles = stream
                    .filter(p -> p.toString().endsWith(".java"))
                    .filter(p -> {
                        try {
                            return Files.readString(p).contains("S3Client.builder()");
                        } catch (Exception e) {
                            return false;
                        }
                    })
                    .toList();
        }
        assertEquals(1, s3BuilderFiles.size(),
                "S3Client.builder() must live in exactly one shared helper, found: " + s3BuilderFiles);

        String subMgmtSrc = Files.readString(MAIN_JAVA.resolve("com/speakit/billing/service/SubscriptionManagementService.java"));
        int cancelCount = subMgmtSrc.split("cancel_at_cycle_end", -1).length - 1;
        assertEquals(1, cancelCount,
                "SubscriptionManagementService must consolidate Razorpay cycle-end cancellation into one helper");
    }

    @Test
    void logMaskingAppenderAndSentryCallbackMaskSensitiveData() throws Exception {
        LogMaskingAppender appender = new LogMaskingAppender();
        List<ILoggingEvent> captured = new ArrayList<>();
        AppenderBase<ILoggingEvent> sink = new AppenderBase<>() {
            @Override
            protected void append(ILoggingEvent eventObject) {
                captured.add(eventObject);
            }
        };
        sink.start();
        appender.addAppender(sink);
        appender.start();

        ILoggingEvent rawEvent = mock(ILoggingEvent.class);
        when(rawEvent.getMessage()).thenReturn("User alice@example.com token=abc123 {\"password\":\"s3cr3t\"}");
        when(rawEvent.getFormattedMessage()).thenReturn("User alice@example.com token=abc123 {\"password\":\"s3cr3t\"}");

        appender.doAppend(rawEvent);
        assertEquals(1, captured.size());
        String masked = captured.get(0).getFormattedMessage();
        assertFalse(masked.contains("alice@example.com"));
        assertFalse(masked.contains("abc123"));
        assertFalse(masked.contains("s3cr3t"));

        SentryConfig config = new SentryConfig();
        SentryEvent sentryEvent = new SentryEvent();
        Message msg = new Message();
        msg.setFormatted("Failed for bob@example.com otp=999999");
        sentryEvent.setMessage(msg);
        Request req = new Request();
        Map<String, String> headers = new HashMap<>();
        headers.put("Authorization", "Bearer topsecret");
        req.setHeaders(headers);
        sentryEvent.setRequest(req);

        SentryEvent processed = config.sentryBeforeSendCallback().execute(sentryEvent, new Hint());
        assertNotNull(processed);
        assertFalse(processed.getMessage().getFormatted().contains("bob@example.com"));
        assertFalse(processed.getMessage().getFormatted().contains("999999"));
        assertEquals("[REDACTED]", processed.getRequest().getHeaders().get("Authorization"));
    }
}
