package com.speakit.tts.service;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.speakit.parameter.service.SystemParameterService;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;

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
}
