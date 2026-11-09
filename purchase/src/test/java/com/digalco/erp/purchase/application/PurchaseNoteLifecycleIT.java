package com.digalco.erp.purchase.application;

import com.digalco.erp.catalog.application.usecase.LocateProductUseCaseImpl;
import com.digalco.erp.purchase.application.dto.AuditPurchaseNoteCommand;
import com.digalco.erp.purchase.application.dto.AuditPurchaseNoteLineCommand;
import com.digalco.erp.purchase.application.dto.DeletePurchaseNoteCommand;
import com.digalco.erp.purchase.application.dto.Discrepancy;
import com.digalco.erp.purchase.application.dto.PurchaseNoteAuditReport;
import com.digalco.erp.purchase.application.dto.SyncPurchaseNoteCommand;
import com.digalco.erp.purchase.application.dto.SyncPurchaseNoteLineCommand;
import com.digalco.erp.purchase.application.error.PurchaseNoteDeleteError;
import com.digalco.erp.purchase.application.error.PurchaseNoteSyncError;
import com.digalco.erp.purchase.application.ports.ErpPaymentMethodReferenceGateway;
import com.digalco.erp.purchase.application.ports.ErpProductReferenceGateway;
import com.digalco.erp.purchase.application.ports.ErpProviderReferenceGateway;
import com.digalco.erp.purchase.application.ports.ErpPurchaseNoteAuditGateway;
import com.digalco.erp.purchase.application.ports.ErpPurchaseNoteGateway;
import com.digalco.erp.purchase.application.usecase.AuditPurchaseNoteUseCase;
import com.digalco.erp.purchase.application.usecase.DeletePurchaseNoteUseCase;
import com.digalco.erp.purchase.application.usecase.PurchaseNoteAuditor;
import com.digalco.erp.purchase.application.usecase.SyncPurchaseNoteUseCase;
import com.digalco.erp.purchase.domain.model.vo.PurchaseNoteId;
import com.digalco.erp.purchase.domain.model.vo.PurchaseNoteNumber;
import com.digalco.erp.purchase.infrastructure.erp.wingest.gateway.WingestPurchaseNoteAuditGateway;
import com.digalco.erp.purchase.infrastructure.erp.wingest.gateway.WingestPurchaseNoteGateway;
import com.digalco.erp.purchase.infrastructure.erp.wingest.mapper.PurchaseNoteDefaults;
import com.digalco.erp.purchase.infrastructure.gateway.PaymentMethodReferenceGateway;
import com.digalco.erp.purchase.infrastructure.gateway.ProductReferenceGateway;
import com.digalco.erp.purchase.infrastructure.gateway.ProviderReferenceGateway;
import com.digalco.erp.provider.application.usecase.LocateProviderUseCaseImpl;
import com.digalco.erp.provider.infrastructure.erp.wingest.gateway.WingestProviderGateway;
import com.digalco.erp.shared.application.audit.AuditDiscrepancyCode;
import com.digalco.erp.shared.application.usecase.LocatePaymentMethodUseCaseImpl;
import com.digalco.erp.shared.application.usecase.PostalCodeProjectionResolver;
import com.digalco.erp.shared.domain.valueobjects.fiscal.Exercise;
import com.digalco.erp.shared.infrastructure.erp.wingest.counter.key.DomainCounterKey;
import com.digalco.erp.shared.infrastructure.erp.wingest.counter.key.TechnicalSequenceKey;
import com.digalco.erp.shared.infrastructure.erp.wingest.counter.repository.WingestNewContadorJpaRepository;
import com.digalco.erp.shared.infrastructure.erp.wingest.counter.service.WingestCounterService;
import com.digalco.erp.shared.infrastructure.erp.wingest.paymentmethods.entity.PaymentMethodsEntity;
import com.digalco.erp.shared.infrastructure.erp.wingest.paymentmethods.repository.WingestPaymentMethodGateway;
import com.digalco.erp.shared.result.Result;
import com.digalco.erp.testsupport.mssql.AbstractMssqlIT;
import com.digalco.erp.testsupport.mssql.MssqlSeedScripts;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.boot.persistence.autoconfigure.EntityScan;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.jdbc.core.ConnectionCallback;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

// The whole lifecycle of a purchase note against a real Microsoft SQL Server instance.
//
// The database strategy is the one `sales` already uses: the shared Testcontainers instance of
// test-support (ADR-019), one dedicated database per module (ADR-020) and Hibernate `create-drop`
// over the JPA mapping, so no manual DDL script and no Wingest collation has to be maintained
// here. The master data the guards resolve against is seeded the same way `sales` seeds it: the
// real `articulo` catalogue and the real `proveedo` provider through MssqlSeedScripts, and only
// the `forpag` catalogue of the note through the JPA layer.
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ActiveProfiles("test")
@EntityScan(basePackages = {
        "com.digalco.erp.purchase.infrastructure.erp.wingest.entity",
        "com.digalco.erp.shared.infrastructure.erp.wingest.counter.entity",
        "com.digalco.erp.shared.infrastructure.erp.wingest.paymentmethods.entity",
        "com.digalco.erp.provider.infrastructure.erp.wingest.entity",
        "com.digalco.erp.catalog.infrastructure.erp.wingest.entity"
})
@EnableJpaRepositories(basePackages = {
        "com.digalco.erp.purchase.infrastructure.erp.wingest.repository",
        "com.digalco.erp.shared.infrastructure.erp.wingest.counter.repository",
        "com.digalco.erp.shared.infrastructure.erp.wingest.paymentmethods.repository",
        "com.digalco.erp.provider.infrastructure.erp.wingest.repository",
        "com.digalco.erp.catalog.infrastructure.erp.wingest.repository"
})
@Import({
        WingestPurchaseNoteGateway.class,
        WingestPurchaseNoteAuditGateway.class,
        // The three reference adapters of purchase are vendor neutral (ADR-048): they delegate in the
        // public application API of the module that owns the table.
        ProviderReferenceGateway.class,
        PaymentMethodReferenceGateway.class,
        // The two product reference adapters do not share the simple name any more: the catalog one
        // owns the `articulo` lookup and the purchase one owns the port of the purchase module.
        com.digalco.erp.catalog.infrastructure.erp.wingest.gateway.WingestProductReferenceGateway.class,
        ProductReferenceGateway.class,
        LocateProductUseCaseImpl.class,
        LocateProviderUseCaseImpl.class,
        LocatePaymentMethodUseCaseImpl.class,
        WingestProviderGateway.class,
        WingestPaymentMethodGateway.class,
        WingestCounterService.class,
        PurchaseNoteLifecycleIT.TestBeans.class
})
@DisplayName("PurchaseNoteLifecycleIT (the whole lifecycle of a purchase note against SQL Server)")
class PurchaseNoteLifecycleIT extends AbstractMssqlIT {

    private static final int EXERCISE = 2026;

    // Wingest stores the fiscal year in a two digit column, so the persisted rows carry the two
    // digit form of the exercise Datom sent (ADR-037).
    private static final int STORED_EXERCISE = 26;

    private static final int NOTE_NUMBER = 100;

    // The real Wingest provider 3366 (CHG-Meridian AG), seeded by MssqlSeedScripts.
    private static final int PROVIDER_CODE = 3366;

    private static final String PAYMENT_METHOD_CODE = "C1";

    private static final String CHANNEL = PurchaseNoteDefaults.CHANNEL;

    private static final LocalDate ISSUE_DATE = LocalDate.of(2026, 3, 1);

    // The document key the audit builds: the exercise as the ERP stores it and the number of the
    // note, both zero padded.
    private static final String DOCUMENT_KEY = "26/000100";

    // The real articles of the Wingest catalogue, seeded by MssqlSeedScripts.
    private static final String FIRST_SKU = "HP00156";

    private static final String SECOND_SKU = "AMP00014";

    // The invoice number that turns a purchase note into an invoiced one (ADR-025): NUMFAC > 0.
    private static final int INVOICE_NUMBER = 987;

    @Autowired
    private SyncPurchaseNoteUseCase syncUseCase;

    @Autowired
    private DeletePurchaseNoteUseCase deleteUseCase;

    @Autowired
    private AuditPurchaseNoteUseCase auditUseCase;

    @Autowired
    private WingestNewContadorJpaRepository counterRepository;

    @Autowired
    private TestEntityManager em;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @MockitoBean
    private PostalCodeProjectionResolver postalCodeProjectionResolver;

    @BeforeEach
    void seedTheMasterDataTheGuardsResolveAgainst() {
        // The article catalogue is written by a script on its own connection, outside the test
        // transaction, so its rows survive every test method.
        MssqlSeedScripts.seedWingestArticles();

        // The provider catalogue is written by a script on its own connection, outside the test
        // transaction, so its rows survive every test method.
        MssqlSeedScripts.seedWingestProvider();

        // The payment method of the note is seeded through the JPA layer, inside the test
        // transaction, and it goes last on purpose: the script above reads the `forpag` table
        // on its own connection, and that read blocks while this transaction holds an
        // uncommitted insert on that same table.
        PaymentMethodsEntity forpag = new PaymentMethodsEntity();
        forpag.setForpag(PAYMENT_METHOD_CODE);
        forpag.setDes("Contado");
        forpag.setRecimp(false);
        em.persistAndFlush(forpag);

        em.clear();
    }

    @Nested
    @DisplayName("the database (a real Microsoft SQL Server instance)")
    class Database {

        @Test
        @DisplayName("the integration test runs against a real Microsoft SQL Server instance")
        void theTestRunsAgainstMicrosoftSqlServer() {
            String product = jdbcTemplate.execute((ConnectionCallback<String>) connection ->
                    connection.getMetaData().getDatabaseProductName());

            assertThat(product).isEqualTo("Microsoft SQL Server");
        }
    }

    @Nested
    @DisplayName("the initial synchronization (the creation of the note in the database)")
    class InitialSynchronization {

        @Test
        @DisplayName("the note is persisted in the header table and in the line table")
        void theNoteIsPersistedInTheHeaderTableAndInTheLineTable() {
            Result<PurchaseNoteId, PurchaseNoteSyncError> result = syncUseCase.execute(aSyncCommand());

            assertThat(result).isInstanceOf(Result.Ok.class);

            em.flush();
            em.clear();

            Map<String, Object> header = storedHeader();
            assertThat(header.get("CAN")).as("the channel of the note").isEqualTo(CHANNEL);
            assertThat(intOf(header, "EJEALB"))
                    .as("Wingest stores the fiscal year in a two digit column")
                    .isEqualTo(STORED_EXERCISE);
            assertThat(intOf(header, "NUMALB")).isEqualTo(NOTE_NUMBER);
            assertThat(intOf(header, "CODPRO")).isEqualTo(PROVIDER_CODE);
            assertThat(intOf(header, "SERFAC")).isEqualTo(PurchaseNoteDefaults.SERFAC_MAIN);
            assertThat(header.get("FORPAG"))
                    .as("the payment method resolved from the catalogue is the code of the row")
                    .isEqualTo(PAYMENT_METHOD_CODE);
            assertThat(decimalOf(header, "IMPBAS1")).isEqualByComparingTo("50.000000");
            assertThat(decimalOf(header, "IMPIVA1")).isEqualByComparingTo("10.500000");
            assertThat(decimalOf(header, "TOTFAC")).isEqualByComparingTo("60.500000");
            assertThat(intOf(header, "NUMFAC")).as("the bridge never invoices").isZero();
            assertThat(intOf(header, "EJEFAC")).isZero();
            assertThat(((Timestamp) header.get("FECALB")).toLocalDateTime().toLocalDate())
                    .as("the issue date is stored at the start of the day")
                    .isEqualTo(ISSUE_DATE);

            List<Map<String, Object>> lines = storedLines();
            assertThat(lines).as("the two lines of the note").hasSize(2);
            assertThat(intOf(lines.get(0), "NUMLIN")).isEqualTo(1);
            assertThat(intOf(lines.get(1), "NUMLIN")).isEqualTo(2);
            assertThat(lines.get(0).get("CODART")).isEqualTo(FIRST_SKU);
            assertThat(lines.get(1).get("CODART")).isEqualTo(SECOND_SKU);
            assertThat(decimalOf(lines.get(0), "CANPED")).isEqualByComparingTo("2.000000");
            assertThat(decimalOf(lines.get(0), "CANSER")).isEqualByComparingTo("2.000000");
            assertThat(decimalOf(lines.get(0), "PRE")).isEqualByComparingTo("15.000000");
            assertThat(decimalOf(lines.get(0), "PRECOS")).isEqualByComparingTo("15.000000");
            assertThat(decimalOf(lines.get(0), "SUBTOT")).isEqualByComparingTo("30.000000");
            assertThat(lines.get(0).get("DESMOD")).isEqualTo("raw material");
            assertThat(lines.get(1).get("DESMOD"))
                    .as("a line without description stores an empty text")
                    .isEqualTo("");
        }

        @Test
        @DisplayName("the note allocates the purchase identifier and the line identifiers from the counters")
        void theNoteAllocatesTheIdentifiersFromTheCounters() {
            syncUseCase.execute(aSyncCommand());

            em.flush();
            em.clear();

            assertThat(counterRepository.findById(TechnicalSequenceKey.forPurchaseId().id()).orElseThrow().getNumero())
                    .as("the purchase identifier comes from the IDCOMPRA sequence")
                    .isEqualTo(1L);
            assertThat(counterRepository.findById(TechnicalSequenceKey.forLineId().id()).orElseThrow().getNumero())
                    .as("the two lines reserve a block of two line identifiers")
                    .isEqualTo(2L);
            assertThat(counterRepository.findById(DomainCounterKey.forPurchaseNote(STORED_EXERCISE).id())
                    .orElseThrow().getNumero())
                    .as("the note number sent by Datom advances the purchase note counter")
                    .isEqualTo((long) NOTE_NUMBER);

            List<Map<String, Object>> lines = storedLines();
            assertThat(intOf(lines.get(0), "IDLINEA")).isEqualTo(1);
            assertThat(intOf(lines.get(1), "IDLINEA")).isEqualTo(2);
        }

        @Test
        @DisplayName("the note is rejected when the provider does not exist in the ERP")
        void theNoteIsRejectedWhenTheProviderDoesNotExist() {
            SyncPurchaseNoteCommand command = new SyncPurchaseNoteCommand(
                    EXERCISE, NOTE_NUMBER, CHANNEL, ISSUE_DATE, 999999, PAYMENT_METHOD_CODE,
                    new BigDecimal("50.00"), new BigDecimal("10.50"), new BigDecimal("60.50"),
                    aSyncCommand().lines());

            Result<PurchaseNoteId, PurchaseNoteSyncError> result = syncUseCase.execute(command);

            assertThat(result).isInstanceOf(Result.Error.class);
            assertThat(syncCauseOf(result)).isInstanceOf(PurchaseNoteSyncError.ProviderNotFound.class);
            assertThat(rowCount("albfaccp")).as("no header is left behind").isZero();
            assertThat(rowCount("albfaclp")).as("no line is left behind").isZero();
        }
    }

    @Nested
    @DisplayName("the idempotent synchronization and the reconciliation of the lines by NUMLIN")
    class IdempotentSynchronizationAndLineReconciliation {

        @Test
        @DisplayName("a second synchronization of the same note writes no extra row and reserves no identifier")
        void aSecondSynchronizationWritesNoExtraRowAndReservesNoIdentifier() {
            syncUseCase.execute(aSyncCommand());
            em.flush();
            em.clear();

            List<Map<String, Object>> before = storedLines();

            syncUseCase.execute(aSyncCommand());
            em.flush();
            em.clear();

            List<Map<String, Object>> after = storedLines();
            assertThat(after).as("the note keeps its two lines").hasSize(2);
            assertThat(intOf(after.get(0), "IDRECNO"))
                    .as("the line that survives the reconciliation keeps the identity of its row")
                    .isEqualTo(intOf(before.get(0), "IDRECNO"));
            assertThat(intOf(after.get(0), "IDLINEA"))
                    .as("the line that survives the reconciliation keeps its line identifier")
                    .isEqualTo(intOf(before.get(0), "IDLINEA"));
            assertThat(counterRepository.findById(TechnicalSequenceKey.forLineId().id()).orElseThrow().getNumero())
                    .as("an idempotent synchronization reserves no new line identifier")
                    .isEqualTo(2L);
            assertThat(counterRepository.findById(TechnicalSequenceKey.forPurchaseId().id()).orElseThrow().getNumero())
                    .as("an idempotent synchronization allocates no new purchase identifier")
                    .isEqualTo(1L);
        }

        @Test
        @DisplayName("the modified lines are reconciled by their line number")
        void theModifiedLinesAreReconciledByTheirLineNumber() {
            syncUseCase.execute(aSyncCommand());
            em.flush();
            em.clear();
            List<Map<String, Object>> before = storedLines();
            int survivingIdrecno = intOf(before.get(0), "IDRECNO");
            int survivingIdlinea = intOf(before.get(0), "IDLINEA");
            int droppedIdrecno = intOf(before.get(1), "IDRECNO");

            syncUseCase.execute(aSyncCommandWithModifiedLines());
            em.flush();
            em.clear();

            List<Map<String, Object>> after = storedLines();
            assertThat(after).as("the note carries the two lines of the new payload").hasSize(2);
            assertThat(intOf(after.get(0), "NUMLIN"))
                    .as("the line that survives keeps its line number")
                    .isEqualTo(1);
            assertThat(intOf(after.get(0), "IDRECNO"))
                    .as("the line that survives keeps the identity of its row")
                    .isEqualTo(survivingIdrecno);
            assertThat(intOf(after.get(0), "IDLINEA"))
                    .as("the line that survives keeps its line identifier")
                    .isEqualTo(survivingIdlinea);
            assertThat(intOf(after.get(1), "NUMLIN"))
                    .as("the added line carries its own line number")
                    .isEqualTo(3);
            assertThat(intOf(after.get(1), "IDRECNO"))
                    .as("the added line is a new row, so it carries a new row identity")
                    .isNotEqualTo(droppedIdrecno);
            assertThat(intOf(after.get(1), "IDLINEA"))
                    .as("the added line takes the identifier reserved by the counter")
                    .isEqualTo(3);
            assertThat(counterRepository.findById(TechnicalSequenceKey.forLineId().id()).orElseThrow().getNumero())
                    .as("the added line reserves one more line identifier")
                    .isEqualTo(3L);

            assertThat(rowCountOfLine(2))
                    .as("the line the payload no longer carries is gone")
                    .isZero();
        }

        @Test
        @DisplayName("the header of the note carries the new totals after the reconciliation")
        void theHeaderCarriesTheNewTotalsAfterTheReconciliation() {
            syncUseCase.execute(aSyncCommand());
            em.flush();
            em.clear();

            syncUseCase.execute(aSyncCommandWithModifiedLines());
            em.flush();
            em.clear();

            Map<String, Object> header = storedHeader();
            assertThat(decimalOf(header, "IMPBAS1")).isEqualByComparingTo("45.000000");
            assertThat(decimalOf(header, "IMPIVA1")).isEqualByComparingTo("9.450000");
            assertThat(decimalOf(header, "TOTFAC")).isEqualByComparingTo("54.450000");
        }
    }

    @Nested
    @DisplayName("the billing guard (the rejection of a note that already carries an invoice)")
    class BillingGuard {

        @Test
        @DisplayName("the synchronization of an invoiced note is rejected and the note survives")
        void theSynchronizationOfAnInvoicedNoteIsRejected() {
            syncUseCase.execute(aSyncCommand());
            em.flush();
            em.clear();
            invoiceTheNote();

            Result<PurchaseNoteId, PurchaseNoteSyncError> result = syncUseCase.execute(aSyncCommand());

            assertThat(result).isInstanceOf(Result.Error.class);
            assertThat(syncCauseOf(result)).isEqualTo(new PurchaseNoteSyncError.AlreadyInvoiced(
                    PurchaseNoteId.create(EXERCISE, NOTE_NUMBER)));
            assertThat(rowCount("albfaccp"))
                    .as("the invoiced note survives the rejected synchronization")
                    .isEqualTo(1);
            assertThat(rowCount("albfaclp"))
                    .as("the lines of the invoiced note survive the rejected synchronization")
                    .isEqualTo(2);
        }

        @Test
        @DisplayName("the deletion of an invoiced note is rejected and the note survives")
        void theDeletionOfAnInvoicedNoteIsRejected() {
            syncUseCase.execute(aSyncCommand());
            em.flush();
            em.clear();
            invoiceTheNote();

            Result<Void, PurchaseNoteDeleteError> result = deleteUseCase.execute(aDeleteCommand());

            assertThat(result).isInstanceOf(Result.Error.class);
            assertThat(deleteCauseOf(result)).isInstanceOf(PurchaseNoteDeleteError.AlreadyInvoiced.class);
            assertThat(rowCount("albfaccp"))
                    .as("the invoiced note is never erased")
                    .isEqualTo(1);
            assertThat(rowCount("albfaclp"))
                    .as("the lines of the invoiced note are never erased")
                    .isEqualTo(2);
        }
    }

    @Nested
    @DisplayName("the consistency audit (a read that reports no false discrepancy)")
    class ConsistencyAudit {

        @Test
        @DisplayName("the audit of a bridged note reports no discrepancy")
        void theAuditOfABridgedNoteReportsNoDiscrepancy() {
            syncUseCase.execute(aSyncCommand());
            em.flush();
            em.clear();

            PurchaseNoteAuditReport report = auditUseCase.execute(anAuditCommand());

            assertThat(report.documentKey()).isEqualTo(DOCUMENT_KEY);
            assertThat(report.discrepancies())
                    .as("the note the bridge wrote is exactly the note the audit compares")
                    .isEmpty();
        }

        @Test
        @DisplayName("the audit reports the header column that differs from the one of the ERP")
        void theAuditReportsTheHeaderColumnThatDiffers() {
            syncUseCase.execute(aSyncCommand());
            em.flush();
            em.clear();

            PurchaseNoteAuditReport report = auditUseCase.execute(anAuditCommandWithTotal(new BigDecimal("61.50")));

            assertThat(report.discrepancies())
                    .extracting(Discrepancy::type, Discrepancy::field)
                    .containsExactly(tuple(AuditDiscrepancyCode.HEADER_FIELD_MISMATCH, "TOTAL_AMOUNT"));
        }
    }

    @Nested
    @DisplayName("the deletion (the cascade over the header and its lines)")
    class Deletion {

        @Test
        @DisplayName("the deletion removes the header and every line of the note")
        void theDeletionRemovesTheHeaderAndEveryLine() {
            syncUseCase.execute(aSyncCommand());
            em.flush();
            em.clear();

            Result<Void, PurchaseNoteDeleteError> result = deleteUseCase.execute(aDeleteCommand());

            assertThat(result).isInstanceOf(Result.Ok.class);

            em.flush();
            em.clear();

            assertThat(rowCount("albfaccp"))
                    .as("the header of the note is gone")
                    .isZero();
            assertThat(rowCount("albfaclp"))
                    .as("the lines of the note are gone")
                    .isZero();
        }

        @Test
        @DisplayName("the deletion of a note that does not exist touches nothing and does not fail")
        void theDeletionOfAnUnknownNoteTouchesNothing() {
            Result<Void, PurchaseNoteDeleteError> result = deleteUseCase.execute(
                    new DeletePurchaseNoteCommand(Exercise.create(EXERCISE), PurchaseNoteNumber.create(999)));

            assertThat(result).isInstanceOf(Result.Error.class);
            assertThat(deleteCauseOf(result)).isInstanceOf(PurchaseNoteDeleteError.NotFound.class);
        }
    }

    // The use cases are wired by hand instead of importing PurchaseNoteConfiguration,
    // PurchaseNoteDeleteConfiguration and PurchaseNoteAuditConfiguration: those three classes are
    // conditioned with @ConditionalOnBean, which is only reliable in an auto-configuration and
    // would be evaluated before the gateway beans exist in this slice.
    @TestConfiguration
    static class TestBeans {

        @Bean
        SyncPurchaseNoteUseCase syncPurchaseNoteUseCase(ErpPurchaseNoteGateway gateway,
                                                        ErpProviderReferenceGateway providerValidation,
                                                        ErpPaymentMethodReferenceGateway paymentMethodValidation,
                                                        ErpProductReferenceGateway productValidation) {
            return new SyncPurchaseNoteUseCase(gateway, providerValidation, paymentMethodValidation,
                    productValidation);
        }

        @Bean
        DeletePurchaseNoteUseCase deletePurchaseNoteUseCase(ErpPurchaseNoteGateway gateway) {
            return new DeletePurchaseNoteUseCase(gateway);
        }

        @Bean
        PurchaseNoteAuditor purchaseNoteAuditor(ErpPurchaseNoteAuditGateway gateway) {
            return new PurchaseNoteAuditor(gateway);
        }

        @Bean
        AuditPurchaseNoteUseCase auditPurchaseNoteUseCase(PurchaseNoteAuditor auditor) {
            return new AuditPurchaseNoteUseCase(auditor);
        }
    }

    private static SyncPurchaseNoteCommand aSyncCommand() {
        return new SyncPurchaseNoteCommand(
                EXERCISE,
                NOTE_NUMBER,
                CHANNEL,
                ISSUE_DATE,
                PROVIDER_CODE,
                PAYMENT_METHOD_CODE,
                new BigDecimal("50.00"),
                new BigDecimal("10.50"),
                new BigDecimal("60.50"),
                List.of(
                        new SyncPurchaseNoteLineCommand(1, FIRST_SKU, new BigDecimal("2.000000"),
                                new BigDecimal("15.00"), new BigDecimal("30.00"), "raw material"),
                        new SyncPurchaseNoteLineCommand(2, SECOND_SKU, new BigDecimal("1.000000"),
                                new BigDecimal("20.00"), new BigDecimal("20.00"), null)));
    }

    // The second payload of the note: the first line survives, the second one disappears and a
    // third one takes its place. The taxable base is the sum of the taxable amounts of the lines.
    private static SyncPurchaseNoteCommand aSyncCommandWithModifiedLines() {
        return new SyncPurchaseNoteCommand(
                EXERCISE,
                NOTE_NUMBER,
                CHANNEL,
                ISSUE_DATE,
                PROVIDER_CODE,
                PAYMENT_METHOD_CODE,
                new BigDecimal("45.00"),
                new BigDecimal("9.45"),
                new BigDecimal("54.45"),
                List.of(
                        new SyncPurchaseNoteLineCommand(1, FIRST_SKU, new BigDecimal("2.000000"),
                                new BigDecimal("15.00"), new BigDecimal("30.00"), "raw material"),
                        new SyncPurchaseNoteLineCommand(3, SECOND_SKU, new BigDecimal("1.000000"),
                                new BigDecimal("15.00"), new BigDecimal("15.00"), "replacement")));
    }

    private static AuditPurchaseNoteCommand anAuditCommand() {
        return anAuditCommandWithTotal(new BigDecimal("60.50"));
    }

    private static AuditPurchaseNoteCommand anAuditCommandWithTotal(BigDecimal total) {
        return new AuditPurchaseNoteCommand(
                EXERCISE,
                NOTE_NUMBER,
                CHANNEL,
                ISSUE_DATE,
                PROVIDER_CODE,
                PAYMENT_METHOD_CODE,
                new BigDecimal("50.00"),
                new BigDecimal("10.50"),
                total,
                List.of(
                        new AuditPurchaseNoteLineCommand(1, FIRST_SKU, new BigDecimal("2.000000"),
                                new BigDecimal("15.00"), new BigDecimal("30.00"), "raw material"),
                        new AuditPurchaseNoteLineCommand(2, SECOND_SKU, new BigDecimal("1.000000"),
                                new BigDecimal("20.00"), new BigDecimal("20.00"), null)));
    }

    private static DeletePurchaseNoteCommand aDeleteCommand() {
        return new DeletePurchaseNoteCommand(Exercise.create(EXERCISE), PurchaseNoteNumber.create(NOTE_NUMBER));
    }

    // The ERP invoices a purchase note by writing its invoice number in NUMFAC (ADR-025).
    private void invoiceTheNote() {
        jdbcTemplate.update("UPDATE albfaccp SET NUMFAC = ? WHERE CAN = ? AND EJEALB = ? AND NUMALB = ?",
                INVOICE_NUMBER, CHANNEL, STORED_EXERCISE, NOTE_NUMBER);
        em.clear();
    }

    private Map<String, Object> storedHeader() {
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                "SELECT CAN AS CAN, EJEALB AS EJEALB, NUMALB AS NUMALB, CODPRO AS CODPRO, SERFAC AS SERFAC, "
                        + "FORPAG AS FORPAG, IMPBAS1 AS IMPBAS1, IMPIVA1 AS IMPIVA1, TOTFAC AS TOTFAC, "
                        + "NUMFAC AS NUMFAC, EJEFAC AS EJEFAC, FECALB AS FECALB "
                        + "FROM albfaccp WHERE CAN = ? AND EJEALB = ? AND NUMALB = ?",
                CHANNEL, STORED_EXERCISE, NOTE_NUMBER);
        assertThat(rows).as("the header of the note").hasSize(1);
        return rows.get(0);
    }

    private List<Map<String, Object>> storedLines() {
        return jdbcTemplate.queryForList(
                "SELECT IDRECNO AS IDRECNO, NUMLIN AS NUMLIN, IDLINEA AS IDLINEA, CODART AS CODART, "
                        + "CANPED AS CANPED, CANSER AS CANSER, PRE AS PRE, PRECOS AS PRECOS, "
                        + "SUBTOT AS SUBTOT, DESMOD AS DESMOD "
                        + "FROM albfaclp WHERE CAN = ? AND EJEALB = ? AND NUMALB = ? ORDER BY NUMLIN",
                CHANNEL, STORED_EXERCISE, NOTE_NUMBER);
    }

    // The rows of a table that carry the natural key of the note.
    private int rowCount(String table) {
        Integer count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) AS ROWS FROM " + table + " WHERE CAN = ? AND EJEALB = ? AND NUMALB = ?",
                Integer.class, CHANNEL, STORED_EXERCISE, NOTE_NUMBER);
        return count == null ? 0 : count;
    }

    // The rows of the line table that carry a given line number.
    private int rowCountOfLine(int lineNumber) {
        Integer count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) AS ROWS FROM albfaclp "
                        + "WHERE CAN = ? AND EJEALB = ? AND NUMALB = ? AND NUMLIN = ?",
                Integer.class, CHANNEL, STORED_EXERCISE, NOTE_NUMBER, lineNumber);
        return count == null ? 0 : count;
    }

    private static int intOf(Map<String, Object> row, String column) {
        return ((Number) row.get(column)).intValue();
    }

    private static BigDecimal decimalOf(Map<String, Object> row, String column) {
        return (BigDecimal) row.get(column);
    }

    private static PurchaseNoteSyncError syncCauseOf(Result<PurchaseNoteId, PurchaseNoteSyncError> result) {
        return switch (result) {
            case Result.Error<PurchaseNoteId, PurchaseNoteSyncError> error -> error.cause();
            case Result.Ok<PurchaseNoteId, PurchaseNoteSyncError> ok ->
                    throw new AssertionError("expected an error result but the use case returned Ok");
        };
    }

    private static PurchaseNoteDeleteError deleteCauseOf(Result<Void, PurchaseNoteDeleteError> result) {
        return switch (result) {
            case Result.Error<Void, PurchaseNoteDeleteError> error -> error.cause();
            case Result.Ok<Void, PurchaseNoteDeleteError> ok ->
                    throw new AssertionError("expected an error result but the use case returned Ok");
        };
    }
}
