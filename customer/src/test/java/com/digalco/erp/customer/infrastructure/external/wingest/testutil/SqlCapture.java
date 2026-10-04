package com.digalco.erp.customer.infrastructure.external.wingest.testutil;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import org.slf4j.LoggerFactory;

import java.util.List;

public final class SqlCapture {

    private final ListAppender<ILoggingEvent> appender;
    private final int previousListSize;

    private SqlCapture(ListAppender<ILoggingEvent> appender, int previousListSize) {
        this.appender = appender;
        this.previousListSize = previousListSize;
    }

    public static SqlCapture start() {
        Logger logger = (Logger) LoggerFactory.getLogger("org.hibernate.SQL");
        @SuppressWarnings("unchecked")
        ListAppender<ILoggingEvent> appender =
                (ListAppender<ILoggingEvent>) logger.getAppender("SQL_LIST");
        if (appender == null) {
            throw new IllegalStateException(
                "SQL_LIST appender not found on org.hibernate.SQL — check logback-test.xml");
        }
        int previousSize = appender.list.size();
        return new SqlCapture(appender, previousSize);
    }

    public List<String> stop() {
        List<String> all = appender.list.stream()
                .map(ILoggingEvent::getFormattedMessage)
                .toList();
        return all.subList(previousListSize, all.size());
    }
}