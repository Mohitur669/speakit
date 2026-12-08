package com.speakit.tts.service;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.speakit.parameter.service.SystemParameterService;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;

import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.client.RestClient;

import java.net.ServerSocket;
import java.net.Socket;
import java.net.http.HttpClient;
import java.time.Duration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class KeepAliveServiceTest {

    @Test
    void keepAlive_whenDisabledDynamically_emitsNoInfoOrHigherLogs() {
        SystemParameterService paramService = mock(SystemParameterService.class);
        when(paramService.isFeatureEnabled("KEEP_ALIVE_ENABLED", true)).thenReturn(false);

        Logger logger = (Logger) LoggerFactory.getLogger(KeepAliveService.class);
        ListAppender<ILoggingEvent> appender = new ListAppender<>();
        appender.start();
        logger.addAppender(appender);

        try {
            new KeepAliveService(paramService).keepAlive();
            assertTrue(
                    appender.list.stream().noneMatch(event -> event.getLevel().isGreaterOrEqual(Level.INFO)),
                    "Disabled keep-alive tick must not emit INFO-level log bloat"
            );
        } finally {
            logger.detachAppender(appender);
            appender.stop();
        }
    }

    @Test
    void keepAlive_configuresFiveSecondConnectAndReadTimeouts() {
        KeepAliveService service = new KeepAliveService(mock(SystemParameterService.class));
        Object client = ReflectionTestUtils.getField(service, "restClient");
        Object requestFactory = ReflectionTestUtils.getField(client, "clientRequestFactory");
        JdkClientHttpRequestFactory jdkFactory = assertInstanceOf(JdkClientHttpRequestFactory.class, requestFactory);
        assertEquals(Duration.ofSeconds(5), ReflectionTestUtils.getField(jdkFactory, "readTimeout"));
        HttpClient httpClient = assertInstanceOf(HttpClient.class, ReflectionTestUtils.getField(jdkFactory, "httpClient"));
        assertEquals(Duration.ofSeconds(5), httpClient.connectTimeout().orElse(null));
    }

    @Test
    void keepAlive_whenServerHangs_abortsOnReadTimeoutWithoutBlockingScheduler() throws Exception {
        try (ServerSocket server = new ServerSocket(0)) {
            Thread acceptOnce = new Thread(() -> {
                try (Socket ignored = server.accept()) {
                    Thread.sleep(5_000);
                } catch (Exception ignored) {
                }
            });
            acceptOnce.setDaemon(true);
            acceptOnce.start();

            SystemParameterService paramService = mock(SystemParameterService.class);
            when(paramService.isFeatureEnabled("KEEP_ALIVE_ENABLED", true)).thenReturn(true);
            when(paramService.getParameter("SELF_PING_URL", null)).thenReturn("http://127.0.0.1:" + server.getLocalPort());

            KeepAliveService service = new KeepAliveService(paramService);
            RestClient shortTimeoutClient = KeepAliveService.createTimeoutRestClient(Duration.ofMillis(200));
            ReflectionTestUtils.setField(service, "restClient", shortTimeoutClient);

            assertTimeoutPreemptively(Duration.ofSeconds(2), service::keepAlive);
        }
    }
}
