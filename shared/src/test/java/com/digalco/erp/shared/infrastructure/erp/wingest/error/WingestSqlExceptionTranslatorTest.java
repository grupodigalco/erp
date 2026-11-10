package com.digalco.erp.shared.infrastructure.erp.wingest.error;

import com.digalco.erp.shared.application.ports.TechnicalError;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.DataRetrievalFailureException;
import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.dao.QueryTimeoutException;
import org.springframework.jdbc.CannotGetJdbcConnectionException;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.TransactionStatus;
import org.springframework.transaction.annotation.EnableTransactionManagement;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.SimpleTransactionStatus;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.sql.SQLException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;

@DisplayName("WingestSqlExceptionTranslator (canonical classification of Wingest SQL failures)")
class WingestSqlExceptionTranslatorTest {

    @Nested
    @DisplayName("classify (pure classification)")
    class Classify {

        @Test
        @DisplayName("a foreign key violation is classified as an integrity violation")
        void foreignKeyViolation_isClassifiedAsIntegrityViolation() {
            DataAccessException ex = new DataIntegrityViolationException(
                    "constraint violation", new SQLException("FOREIGN KEY constraint failed", "23000", 547));

            TechnicalError.PersistenceFailure error = WingestSqlExceptionTranslator.classify(ex);

            assertThat(error.message()).contains("integrity_violation");
        }

        @Test
        @DisplayName("a SQL Server constraint error code refines the classification of an otherwise generic failure")
        void sqlServerConstraintErrorCode_refinesTheClassification() {
            DataAccessException ex = new DataRetrievalFailureException(
                    "boom", new SQLException("The INSERT statement conflicted with the FOREIGN KEY constraint", "23000", 547));

            TechnicalError.PersistenceFailure error = WingestSqlExceptionTranslator.classify(ex);

            assertThat(error.message()).contains("integrity_violation");
        }

        @Test
        @DisplayName("a query timeout is classified as a timeout")
        void queryTimeout_isClassifiedAsTimeout() {
            DataAccessException ex = new QueryTimeoutException(
                    "lock timeout", new SQLException("Timeout expired", "HYT00", 1222));

            TechnicalError.PersistenceFailure error = WingestSqlExceptionTranslator.classify(ex);

            assertThat(error.message()).contains("timeout");
        }

        @Test
        @DisplayName("a deadlock is classified as a timeout")
        void deadlock_isClassifiedAsTimeout() {
            DataAccessException ex = new PessimisticLockingFailureException(
                    "deadlock", new SQLException("Transaction was deadlocked", "40001", 1205));

            TechnicalError.PersistenceFailure error = WingestSqlExceptionTranslator.classify(ex);

            assertThat(error.message()).contains("timeout");
        }

        @Test
        @DisplayName("a connection failure is classified as a connectivity failure")
        void connectionFailure_isClassifiedAsConnectivityFailure() {
            DataAccessException ex = new CannotGetJdbcConnectionException(
                    "connection refused", new SQLException("The connection was refused", "08001", 11001));

            TechnicalError.PersistenceFailure error = WingestSqlExceptionTranslator.classify(ex);

            assertThat(error.message()).contains("connectivity");
        }

        @Test
        @DisplayName("a data access resource failure is classified as a connectivity failure")
        void resourceFailure_isClassifiedAsConnectivityFailure() {
            DataAccessException ex = new DataAccessResourceFailureException("db down");

            TechnicalError.PersistenceFailure error = WingestSqlExceptionTranslator.classify(ex);

            assertThat(error.message()).contains("connectivity");
        }

        @Test
        @DisplayName("an unclassifiable data access failure falls back to the generic persistence failure")
        void unclassifiableFailure_fallsBackToGenericPersistenceFailure() {
            DataAccessException ex = new DataRetrievalFailureException("boom");

            TechnicalError.PersistenceFailure error = WingestSqlExceptionTranslator.classify(ex);

            assertThat(error.message()).contains("persistence_failure");
        }

        @Test
        @DisplayName("the message carries the root cause text")
        void message_carriesTheRootCauseText() {
            DataAccessException ex = new DataIntegrityViolationException("constraint violation", new SQLException(
                    "The INSERT statement conflicted with the FOREIGN KEY constraint 'FK_x'", "23000", 547));

            TechnicalError.PersistenceFailure error = WingestSqlExceptionTranslator.classify(ex);

            assertThat(error.message())
                    .contains("The INSERT statement conflicted with the FOREIGN KEY constraint 'FK_x'");
        }
    }

    @Nested
    @DisplayName("handle (classification + logging + rollback-only)")
    class Handle {

        @Test
        @DisplayName("outside a transaction it does not throw and returns the classified error")
        void outsideATransaction_doesNotThrow() {
            DataAccessException ex = new DataAccessResourceFailureException("db down");

            assertThatCode(() -> WingestSqlExceptionTranslator.handle("customer.save", ex))
                    .doesNotThrowAnyException();

            TechnicalError.PersistenceFailure error =
                    WingestSqlExceptionTranslator.handle("customer.save", ex);
            assertThat(error.message()).contains("connectivity");
        }

        @Test
        @DisplayName("inside an active transaction it marks the transaction rollback-only")
        void insideAnActiveTransaction_marksTheTransactionRollbackOnly() {
            try (AnnotationConfigApplicationContext context = new AnnotationConfigApplicationContext()) {
                context.register(TransactionHarnessConfiguration.class);
                context.refresh();

                TransactionProbe probe = context.getBean(TransactionProbe.class);
                RecordingTransactionManager transactionManager = context.getBean(RecordingTransactionManager.class);

                probe.capture(new DataAccessResourceFailureException("db down"));

                assertThat(transactionManager.lastStatus()).isNotNull();
                assertThat(transactionManager.lastStatus().isRollbackOnly()).isTrue();
            }
        }
    }

    @Configuration
    @EnableTransactionManagement
    static class TransactionHarnessConfiguration {

        @Bean
        RecordingTransactionManager recordingTransactionManager() {
            return new RecordingTransactionManager();
        }

        @Bean
        TransactionProbe transactionProbe() {
            return new TransactionProbe();
        }
    }

    public static class TransactionProbe {

        @Transactional
        public TechnicalError.PersistenceFailure capture(DataAccessException ex) {
            return WingestSqlExceptionTranslator.handle("test.operation", ex);
        }
    }

    static class RecordingTransactionManager implements PlatformTransactionManager {

        private TransactionStatus lastStatus;

        @Override
        public TransactionStatus getTransaction(TransactionDefinition definition) {
            TransactionSynchronizationManager.setActualTransactionActive(true);
            lastStatus = new SimpleTransactionStatus(true);
            return lastStatus;
        }

        @Override
        public void commit(TransactionStatus transactionStatus) {
            TransactionSynchronizationManager.setActualTransactionActive(false);
        }

        @Override
        public void rollback(TransactionStatus transactionStatus) {
            TransactionSynchronizationManager.setActualTransactionActive(false);
        }

        TransactionStatus lastStatus() {
            return lastStatus;
        }
    }
}
