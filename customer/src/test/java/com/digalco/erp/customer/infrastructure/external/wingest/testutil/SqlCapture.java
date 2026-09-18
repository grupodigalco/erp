package com.digalco.erp.customer.infrastructure.external.wingest.testutil;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import org.slf4j.LoggerFactory;

import java.util.List;

/**
 * Test utility that captures Hibernate SQL output during a test method.
 * Backed by the {@code SQL_LIST} {@link ListAppender} attached to the
 * {@code org.hibernate.SQL} logger in {@code logback-test.xml}.
 *
 * <p>Usage:
 * <pre>
 *   SqlCapture capture = SqlCapture.start();
 *   // ... code that triggers SQL ...
 *   List&lt;String> sql = capture.stop();
 *   assertThat(sql).anyMatch(s -> s.contains("INSERT INTO"));
 * </pre>
 */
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