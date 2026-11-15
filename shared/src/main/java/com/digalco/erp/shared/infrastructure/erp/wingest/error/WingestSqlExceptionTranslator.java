package com.digalco.erp.shared.infrastructure.erp.wingest.error;

import com.digalco.erp.shared.application.ports.TechnicalError;
import com.digalco.erp.shared.domain.exception.TechnicalFailureException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.TransientDataAccessException;
import org.springframework.transaction.NoTransactionException;
import org.springframework.transaction.interceptor.TransactionAspectSupport;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.sql.SQLException;

public final class WingestSqlExceptionTranslator {

    private static final Logger log = LoggerFactory.getLogger(WingestSqlExceptionTranslator.class);

    private static final int SQL_SERVER_CONSTRAINT_VIOLATION = 547;
    private static final int SQL_SERVER_DEADLOCK = 1205;
    private static final int SQL_SERVER_LOCK_TIMEOUT = 1222;
    private static final int SQL_SERVER_CANNOT_OPEN_DATABASE = 4060;
    private static final int SQL_SERVER_DATABASE_NOT_AVAILABLE = 40613;
    private static final int SQL_SERVER_CONNECTION_REFUSED = 11001;

    private WingestSqlExceptionTranslator() {
    }

    public static TechnicalError.PersistenceFailure classify(DataAccessException ex) {
        FailureCategory category = categoryOf(ex);
        return new TechnicalError.PersistenceFailure(category.label() + ": " + rootCauseMessage(ex));
    }

    public static TechnicalError.PersistenceFailure handle(String operation, DataAccessException ex) {
        FailureCategory category = categoryOf(ex);
        String causeMessage = rootCauseMessage(ex);
        log.error("wingestPersistenceFailure operation={} category={} cause={}",
                operation, category.label(), causeMessage, ex);
        markRollbackOnly();
        return new TechnicalError.PersistenceFailure(category.label() + ": " + causeMessage);
    }

    // A persistence invariant broken without a SQL exception (the reload after
    // an UPSERT finds no row) still belongs to the persistence_failure category:
    // there is no exception to classify.
    public static TechnicalError.PersistenceFailure persistenceFailure(String operation, String causeMessage) {
        return persistenceFailureOf(operation, causeMessage);
    }

    // The same failure surfaced as an exception, for the modules whose error idiom is the
    // canonical exception taxonomy (ADR-058) instead of the sealed Result.
    public static TechnicalFailureException technicalFailure(String operation, String causeMessage) {
        return new TechnicalFailureException(persistenceFailureOf(operation, causeMessage).message());
    }

    private static TechnicalError.PersistenceFailure persistenceFailureOf(String operation, String causeMessage) {
        log.error("wingestPersistenceFailure operation={} category={} cause={}",
                operation, FailureCategory.PERSISTENCE_FAILURE.label(), causeMessage);
        markRollbackOnly();
        return new TechnicalError.PersistenceFailure(
                FailureCategory.PERSISTENCE_FAILURE.label() + ": " + causeMessage);
    }

    public static TechnicalFailureException technicalFailure(String operation, DataAccessException ex) {
        return new TechnicalFailureException(handle(operation, ex).message());
    }

    private static FailureCategory categoryOf(DataAccessException ex) {
        if (ex instanceof DataIntegrityViolationException) {
            return FailureCategory.INTEGRITY_VIOLATION;
        }
        if (ex instanceof TransientDataAccessException) {
            return FailureCategory.TIMEOUT;
        }
        if (ex instanceof DataAccessResourceFailureException) {
            return FailureCategory.CONNECTIVITY;
        }
        FailureCategory refined = refineBySqlServerErrorCode(sqlServerErrorCode(ex));
        return refined != null ? refined : FailureCategory.PERSISTENCE_FAILURE;
    }

    private static FailureCategory refineBySqlServerErrorCode(Integer errorCode) {
        if (errorCode == null) {
            return null;
        }
        return switch (errorCode) {
            case SQL_SERVER_CONSTRAINT_VIOLATION -> FailureCategory.INTEGRITY_VIOLATION;
            case SQL_SERVER_DEADLOCK, SQL_SERVER_LOCK_TIMEOUT -> FailureCategory.TIMEOUT;
            case SQL_SERVER_CANNOT_OPEN_DATABASE, SQL_SERVER_DATABASE_NOT_AVAILABLE,
                 SQL_SERVER_CONNECTION_REFUSED -> FailureCategory.CONNECTIVITY;
            default -> null;
        };
    }

    private static Integer sqlServerErrorCode(DataAccessException ex) {
        Throwable cause = ex.getMostSpecificCause();
        if (cause instanceof SQLException sqlException) {
            return sqlException.getErrorCode();
        }
        return null;
    }

    private static String rootCauseMessage(DataAccessException ex) {
        Throwable cause = ex.getMostSpecificCause();
        String message = cause.getMessage();
        return (message == null || message.isBlank()) ? cause.getClass().getSimpleName() : message;
    }

    // A captured failure must not commit a partial write: the transaction is marked
    // rollback-only. The aspect status is the only rollback-only handle Spring
    // exposes, and it only exists inside an advised transaction.
    private static void markRollbackOnly() {
        if (!TransactionSynchronizationManager.isActualTransactionActive()) {
            return;
        }
        try {
            TransactionAspectSupport.currentTransactionStatus().setRollbackOnly();
        } catch (NoTransactionException ex) {
            log.debug("markRollbackOnly skipped reason=noAdvisedTransactionStatus", ex);
        }
    }

    private enum FailureCategory {

        INTEGRITY_VIOLATION("integrity_violation"),
        TIMEOUT("timeout"),
        CONNECTIVITY("connectivity"),
        PERSISTENCE_FAILURE("persistence_failure");

        private final String label;

        FailureCategory(String label) {
            this.label = label;
        }

        String label() {
            return label;
        }
    }
}
