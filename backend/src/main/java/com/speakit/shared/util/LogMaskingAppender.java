package com.speakit.shared.util;

import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.Appender;
import ch.qos.logback.core.AppenderBase;
import ch.qos.logback.core.spi.AppenderAttachable;
import ch.qos.logback.core.spi.AppenderAttachableImpl;

import java.util.Iterator;

/**
 * Logback Appender wrapper that intercepts logging events,
 * redacts any sensitive fields in the message string, and
 * delegates the wrapped event to child appenders.
 */
public class LogMaskingAppender extends AppenderBase<ILoggingEvent> implements AppenderAttachable<ILoggingEvent> {

    private final AppenderAttachableImpl<ILoggingEvent> aai = new AppenderAttachableImpl<>();

    @Override
    public void start() {
        super.start();
    }

    @Override
    public void stop() {
        aai.detachAndStopAllAppenders();
        super.stop();
    }

    @Override
    protected void append(ILoggingEvent event) {
        if (event == null) return;

        String originalMsg = event.getMessage();
        String originalFormattedMsg = event.getFormattedMessage();

        String maskedMsg = PiiScrubber.scrub(originalMsg);
        String maskedFormattedMsg = PiiScrubber.scrub(originalFormattedMsg);

        MaskedLoggingEvent maskedEvent = new MaskedLoggingEvent(event, maskedMsg, maskedFormattedMsg);
        aai.appendLoopOnAppenders(maskedEvent);
    }

    @Override
    public void addAppender(Appender<ILoggingEvent> newAppender) {
        aai.addAppender(newAppender);
    }

    @Override
    public Iterator<Appender<ILoggingEvent>> iteratorForAppenders() {
        return aai.iteratorForAppenders();
    }

    @Override
    public Appender<ILoggingEvent> getAppender(String name) {
        return aai.getAppender(name);
    }

    @Override
    public boolean isAttached(Appender<ILoggingEvent> appender) {
        return aai.isAttached(appender);
    }

    @Override
    public void detachAndStopAllAppenders() {
        aai.detachAndStopAllAppenders();
    }

    @Override
    public boolean detachAppender(Appender<ILoggingEvent> appender) {
        return aai.detachAppender(appender);
    }

    @Override
    public boolean detachAppender(String name) {
        return aai.detachAppender(name);
    }
}
