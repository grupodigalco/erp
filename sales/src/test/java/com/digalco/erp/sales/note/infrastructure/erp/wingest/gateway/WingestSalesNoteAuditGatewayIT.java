package com.digalco.erp.sales.note.infrastructure.erp.wingest.gateway;

import com.digalco.erp.customer.infrastructure.erp.wingest.entity.CustomerEntityMother;
import com.digalco.erp.sales.note.application.ports.ErpSalesNoteAuditGateway;
import com.digalco.erp.sales.note.application.ports.ErpSalesNoteGateway;
import com.digalco.erp.sales.note.domain.entities.SalesNote;
import com.digalco.erp.sales.note.domain.entities.SalesNoteLine;
import com.digalco.erp.shared.domain.valueobjects.billing.BillingSeries;
import com.digalco.erp.sales.note.domain.valueobjects.Carrier;
import com.digalco.erp.sales.note.domain.valueobjects.DocumentCurrency;
import com.digalco.erp.sales.note.domain.valueobjects.DocumentDates;
import com.digalco.erp.sales.note.domain.valueobjects.DocumentObservations;
import com.digalco.erp.sales.note.domain.valueobjects.DocumentTotals;
import com.digalco.erp.sales.note.domain.valueobjects.DocumentVatRates;
import com.digalco.erp.sales.note.domain.valueobjects.LineCommercialPricing;
import com.digalco.erp.shared.domain.valueobjects.line.LineDescription;
import com.digalco.erp.sales.note.domain.valueobjects.LineDiscount;
import com.digalco.erp.sales.note.domain.valueobjects.LineHierarchy;
import com.digalco.erp.shared.domain.valueobjects.line.LineNumber;
import com.digalco.erp.sales.note.domain.valueobjects.LineTaxInfo;
import com.digalco.erp.shared.domain.valueobjects.fiscal.NoteNumber;
import com.digalco.erp.sales.note.domain.valueobjects.NoteReference;
import com.digalco.erp.sales.note.domain.valueobjects.ObservationText;
import com.digalco.erp.sales.note.domain.valueobjects.PackageCount;
import com.digalco.erp.shared.domain.valueobjects.quantity.Quantity;
import com.digalco.erp.sales.note.domain.valueobjects.References;
import com.digalco.erp.sales.note.domain.valueobjects.SalesCustomer;
import com.digalco.erp.sales.note.domain.valueobjects.SalesNoteId;
import com.digalco.erp.sales.note.domain.valueobjects.ShippingDetails;
import com.digalco.erp.sales.note.domain.valueobjects.TaxConfiguration;
import com.digalco.erp.sales.note.domain.valueobjects.Tracking;
import com.digalco.erp.sales.note.domain.valueobjects.VatBreakdownLine;
import com.digalco.erp.sales.note.domain.valueobjects.VatExemption;
import com.digalco.erp.sales.note.domain.valueobjects.VatRate;
import com.digalco.erp.sales.note.domain.valueobjects.WarrantyCoverage;
import com.digalco.erp.sales.note.domain.valueobjects.Weight;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.mapper.SalesNoteDefaults;
import com.digalco.erp.shared.application.audit.AuditColumnKey;
import com.digalco.erp.shared.application.audit.AuditDiscrepancy;
import com.digalco.erp.shared.application.audit.AuditDiscrepancySeverity;
import com.digalco.erp.shared.application.audit.AuditSnapshot;
import com.digalco.erp.shared.application.audit.AuditSnapshotComparator;
import com.digalco.erp.shared.application.projection.PaymentMethodProjection;
import com.digalco.erp.shared.application.projection.PostalCodeProjection;
import com.digalco.erp.shared.domain.valueobjects.address.Address;
import com.digalco.erp.shared.domain.valueobjects.fiscal.Exercise;
import com.digalco.erp.shared.domain.valueobjects.identity.Code;
import com.digalco.erp.shared.domain.valueobjects.identity.ProductSku;
import com.digalco.erp.shared.domain.valueobjects.money.Amount;
import com.digalco.erp.shared.domain.valueobjects.money.Currency;
import com.digalco.erp.shared.domain.valueobjects.name.TradeName;
import com.digalco.erp.shared.domain.valueobjects.payment.BillingType;
import com.digalco.erp.shared.domain.valueobjects.payment.NumberOfPayments;
import com.digalco.erp.shared.domain.valueobjects.payment.PaymentDays;
import com.digalco.erp.shared.domain.valueobjects.payment.PaymentIntervalDays;
import com.digalco.erp.shared.domain.valueobjects.payment.PaymentMethod;
import com.digalco.erp.shared.domain.valueobjects.payment.PaymentMethodName;
import com.digalco.erp.shared.domain.valueobjects.shipping.ShippingServiceName;
import com.digalco.erp.shared.domain.valueobjects.shipping.TransportType;
import com.digalco.erp.shared.domain.valueobjects.tax.ProductVatType;
import com.digalco.erp.shared.domain.valueobjects.tax.VatRegime;
import com.digalco.erp.shared.domain.valueobjects.temporal.Date;
import com.digalco.erp.shared.infrastructure.erp.wingest.counter.service.WingestCounterService;
import com.digalco.erp.shared.infrastructure.erp.wingest.paymentmethods.entity.PaymentMethodsEntity;
import com.digalco.erp.shared.infrastructure.erp.wingest.paymentmethods.repository.WingestPaymentMethodGateway;
import com.digalco.erp.testsupport.mssql.AbstractMssqlIT;
import com.digalco.erp.testsupport.mssql.MssqlSeedScripts;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.boot.persistence.autoconfigure.EntityScan;
import org.springframework.context.annotation.Import;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ActiveProfiles("test")
@EntityScan(basePackages = {
        "com.digalco.erp.sales.note.infrastructure.erp.wingest.entity",
        "com.digalco.erp.shared.infrastructure.erp.wingest.counter.entity",
        "com.digalco.erp.shared.infrastructure.erp.wingest.paymentmethods.entity",
        "com.digalco.erp.customer.infrastructure.erp.wingest.entity",
        "com.digalco.erp.catalog.infrastructure.erp.wingest.entity"
})
@EnableJpaRepositories(basePackages = {
        "com.digalco.erp.sales.note.infrastructure.erp.wingest.repository",
        "com.digalco.erp.shared.infrastructure.erp.wingest.counter.repository",
        "com.digalco.erp.shared.infrastructure.erp.wingest.paymentmethods.repository"
})
@Import({
        WingestSalesNoteAuditGateway.class,
        WingestSalesNoteGateway.class,
        WingestCounterService.class,
        WingestPaymentMethodGateway.class
})
@DisplayName("WingestSalesNoteAuditGateway (port impl — real SQL Server)")
class WingestSalesNoteAuditGatewayIT extends AbstractMssqlIT {

    private static final String CHANNEL = SalesNoteDefaults.CHANNEL;

    private static final int CUSTOMER_CODE = CustomerEntityMother.CANONICAL_CUSTOMER_CODE;

    // Wingest stores the fiscal year in a two digit column, so every row of the ERP carries the
    // two digit form of the domain exercise (ADR-037).
    private static final int STORED_EXERCISE = 26;

    private static final int PREVIOUS_STORED_EXERCISE = 25;

    private static final int NOTE_NUMBER = SalesNoteMother.NOTE_NUMBER;

    private static final int FIRST_DAY_NOTE_NUMBER = 201;

    private static final int LAST_DAY_NOTE_NUMBER = 202;

    private static final int OUTSIDE_NOTE_NUMBER = 203;

    private static final int PREVIOUS_EXERCISE_NOTE_NUMBER = 210;

    private static final int CURRENT_EXERCISE_NOTE_NUMBER = 211;

    private static final int OTHER_CHANNEL_NOTE_NUMBER = 299;

    private static final int UNKNOWN_NOTE_NUMBER = 999;

    private static final LocalDate WINDOW_FROM = LocalDate.of(2026, 3, 1);

    private static final LocalDate WINDOW_TO = LocalDate.of(2026, 3, 31);

    // The canonical code the catalogue of postal codes holds for the code Datom sent.
    private static final String CANONICAL_POSTAL_CODE = "15010";

    // The code the row of the ERP holds after somebody changed it outside the bridge.
    private static final String MUTATED_POSTAL_CODE = "15690";

    private static final String MUTATED_PAYMENT_METHOD_CODE = "99";

    @Autowired
    private ErpSalesNoteGateway gateway;

    @Autowired
    private ErpSalesNoteAuditGateway auditGateway;

    @Autowired
    private TestEntityManager em;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @BeforeEach
    void seedTheCanonicalCustomerAndThePaymentMethodCatalogue() {
        PaymentMethodsEntity forpag = new PaymentMethodsEntity();
        forpag.setForpag("00");
        forpag.setDes(SalesNoteMother.PAYMENT_METHOD_NAME);
        forpag.setRecimp(false);
        em.persistAndFlush(forpag);

        // The real payment method of the Wingest catalogue: the hierarchical note is paid with it.
        PaymentMethodsEntity canonical = new PaymentMethodsEntity();
        canonical.setForpag(SalesNoteMother.CANONICAL_PAYMENT_METHOD_CODE);
        canonical.setDes(SalesNoteMother.CANONICAL_PAYMENT_METHOD_NAME);
        canonical.setRecimp(true);
        em.persistAndFlush(canonical);

        // The canonical customer of the bridge: the notes of the audit belong to it.
        em.persistAndFlush(CustomerEntityMother.theCanonicalCustomer().build());

        // The articles of the real catalogue: the script writes on its own connection, outside the
        // test transaction, so its rows survive every test method.
        MssqlSeedScripts.seedWingestArticles();

        em.clear();
    }

    @Test
    @DisplayName("findSnapshotsBetween returns the notes of the window with both limits inclusive")
    void findSnapshotsBetweenReturnsTheNotesOfTheWindowWithBothLimitsInclusive() {
        gateway.create(aNoteOf(FIRST_DAY_NOTE_NUMBER, WINDOW_FROM), projection(), null);
        gateway.create(aNoteOf(LAST_DAY_NOTE_NUMBER, WINDOW_TO), projection(), null);
        gateway.create(aNoteOf(OUTSIDE_NOTE_NUMBER, WINDOW_TO.plusDays(5)), projection(), null);

        em.flush();
        em.clear();

        List<AuditSnapshot> snapshots = auditGateway.findSnapshotsBetween(WINDOW_FROM, WINDOW_TO);

        assertThat(snapshots)
                .as("the note of the first day and the note of the last day are inside the window")
                .extracting(AuditSnapshot::documentKey)
                .containsExactly("26/000201", "26/000202");
    }

    @Test
    @DisplayName("findSnapshotsBetween filters by the channel of the bridge")
    void findSnapshotsBetweenFiltersByTheChannelOfTheBridge() {
        gateway.create(aNoteOf(FIRST_DAY_NOTE_NUMBER, WINDOW_FROM), projection(), null);

        em.flush();
        em.clear();

        // The same row of the ERP in another channel: the audit of the bridge only sees the
        // channel 'B', so the copy never shows up in the window.
        copyTheHeaderToAnotherChannel(STORED_EXERCISE, FIRST_DAY_NOTE_NUMBER, "A", OTHER_CHANNEL_NOTE_NUMBER);

        List<AuditSnapshot> snapshots = auditGateway.findSnapshotsBetween(WINDOW_FROM, WINDOW_TO);

        assertThat(snapshots)
                .as("the note of another channel is not part of the window")
                .extracting(AuditSnapshot::documentKey)
                .containsExactly("26/000201");
    }

    @Test
    @DisplayName("findSnapshotsBetween returns the notes of both exercises when the window crosses the year boundary")
    void findSnapshotsBetweenReturnsTheNotesOfBothExercisesWhenTheWindowCrossesTheYearBoundary() {
        gateway.create(aNoteOfExercise(PREVIOUS_EXERCISE_NOTE_NUMBER, PREVIOUS_STORED_EXERCISE,
                LocalDate.of(2025, 12, 31)), projection(), null);
        gateway.create(aNoteOfExercise(CURRENT_EXERCISE_NOTE_NUMBER, 2026, LocalDate.of(2026, 1, 2)),
                projection(), null);

        em.flush();
        em.clear();

        List<AuditSnapshot> snapshots =
                auditGateway.findSnapshotsBetween(LocalDate.of(2025, 12, 30), LocalDate.of(2026, 1, 5));

        assertThat(snapshots)
                .as("the window is a window of issue dates, not of exercises")
                .extracting(AuditSnapshot::documentKey)
                .containsExactly("25/000210", "26/000211");
    }

    @Test
    @DisplayName("a note written by the bridge has no discrepancy with the snapshot of the writer")
    // The euro note writes the currency sentinel of the char(3) currency column, so the read side
    // holds it trimmed and the written side holds it padded: the comparator strips the padding
    // of the char(n) columns, and that is where the two sides meet.
    void aNoteWrittenByTheBridgeHasNoDiscrepancyWithTheSnapshotOfTheWriter() {
        gateway.create(SalesNoteMother.aNote(), projection(), null);

        em.flush();
        em.clear();

        AuditSnapshot expected = auditGateway.expectedSnapshot(SalesNoteMother.aNote(), projection(), null);
        Optional<AuditSnapshot> actual =
                auditGateway.findSnapshot(SalesNoteId.create(Exercise.create(SalesNoteMother.EXERCISE), NoteNumber.create(NOTE_NUMBER)));

        assertThat(actual).isPresent();
        assertThat(actual.orElseThrow().documentKey())
                .as("both sides of the comparison name the same document")
                .isEqualTo(expected.documentKey());
        assertThat(actual.orElseThrow().lines())
                .as("the lines of the note are part of the comparison")
                .hasSize(2);
        assertThat(AuditSnapshotComparator.compare(expected, actual.orElseThrow()))
                .as("a note written by the bridge audits with zero discrepancies")
                .isEmpty();
    }

    @Test
    @DisplayName("the snapshot of a stored note is the snapshot the writer builds for the same note")
    void theSnapshotOfAStoredNoteIsTheSnapshotTheWriterBuildsForTheSameNote() {
        // The note in dollars carries no currency sentinel in the char(3) currency column, so both sides of
        // the comparison hold exactly the same value in every comparable column.
        gateway.create(SalesNoteMother.aUsdNote(), projection(), null);

        em.flush();
        em.clear();

        AuditSnapshot expected = auditGateway.expectedSnapshot(SalesNoteMother.aUsdNote(), projection(), null);
        Optional<AuditSnapshot> actual =
                auditGateway.findSnapshot(SalesNoteId.create(Exercise.create(SalesNoteMother.EXERCISE), NoteNumber.create(NOTE_NUMBER)));

        assertThat(actual).isPresent();
        assertThat(actual.orElseThrow())
                .as("the snapshot read from SQL Server is the one the writer builds")
                .isEqualTo(expected);
        assertThat(AuditSnapshotComparator.compare(expected, actual.orElseThrow()))
                .as("a note written by the bridge audits with zero discrepancies")
                .isEmpty();
    }

    @Test
    @DisplayName("findSnapshot returns empty for a note that does not exist")
    void findSnapshotReturnsEmptyForANoteThatDoesNotExist() {
        assertThat(auditGateway.findSnapshot(SalesNoteId.create(Exercise.create(SalesNoteMother.EXERCISE), NoteNumber.create(UNKNOWN_NOTE_NUMBER)))).isEmpty();
    }

    @Test
    @DisplayName("the document key of a stored note carries the exercise as Wingest stores it")
    void theDocumentKeyOfAStoredNoteCarriesTheExerciseAsWingestStoresIt() {
        gateway.create(SalesNoteMother.aNote(), projection(), null);

        em.flush();
        em.clear();

        Optional<AuditSnapshot> snapshot =
                auditGateway.findSnapshot(SalesNoteId.create(Exercise.create(SalesNoteMother.EXERCISE), NoteNumber.create(NOTE_NUMBER)));

        assertThat(snapshot).isPresent();
        assertThat(snapshot.orElseThrow().documentKey())
                .as("Datom sent a four digit exercise and Wingest stores two digits")
                .isEqualTo("26/000100");
        assertThat(snapshot.orElseThrow().columns().get(AuditColumnKey.EXERCISE).value())
                .as("the comparable column of the exercise carries the stored form")
                .isEqualTo(String.valueOf(STORED_EXERCISE));
    }

    @Test
    @DisplayName("a delivery postal code changed in the database is reported as a header mismatch")
    void aDeliveryPostalCodeChangedInTheDatabaseIsReportedAsAHeaderMismatch() {
        gateway.create(SalesNoteMother.aNote(), projection(), postalCodeProjection());

        em.flush();
        em.clear();

        mutateTheHeader("CODPOSENV", MUTATED_POSTAL_CODE);

        AuditSnapshot expected =
                auditGateway.expectedSnapshot(SalesNoteMother.aNote(), projection(), postalCodeProjection());
        Optional<AuditSnapshot> actual =
                auditGateway.findSnapshot(SalesNoteId.create(Exercise.create(SalesNoteMother.EXERCISE),
                        NoteNumber.create(NOTE_NUMBER)));

        assertThat(actual).isPresent();
        List<AuditDiscrepancy> discrepancies =
                AuditSnapshotComparator.compare(expected, actual.orElseThrow());

        assertThat(discrepancies).hasSize(1);
        AuditDiscrepancy discrepancy = discrepancies.get(0);
        assertThat(discrepancy.field()).isEqualTo(AuditColumnKey.DELIVERY_POSTAL_CODE);
        assertThat(discrepancy.expectedValue().strip()).isEqualTo(CANONICAL_POSTAL_CODE);
        assertThat(discrepancy.actualValue().strip()).isEqualTo(MUTATED_POSTAL_CODE);
        assertThat(discrepancy.severity()).isEqualTo(AuditDiscrepancySeverity.ERROR);
        assertThat(storedValueOf("CODPOSENV"))
                .as("the audit reads the row, it never writes it")
                .isEqualTo(MUTATED_POSTAL_CODE);
    }

    @Test
    @DisplayName("a payment method code changed in the database is reported as a header mismatch")
    void aPaymentMethodCodeChangedInTheDatabaseIsReportedAsAHeaderMismatch() {
        gateway.create(SalesNoteMother.aNote(), projection(), postalCodeProjection());

        em.flush();
        em.clear();

        mutateTheHeader("FORPAG", MUTATED_PAYMENT_METHOD_CODE);

        AuditSnapshot expected =
                auditGateway.expectedSnapshot(SalesNoteMother.aNote(), projection(), postalCodeProjection());
        Optional<AuditSnapshot> actual =
                auditGateway.findSnapshot(SalesNoteId.create(Exercise.create(SalesNoteMother.EXERCISE),
                        NoteNumber.create(NOTE_NUMBER)));

        assertThat(actual).isPresent();
        List<AuditDiscrepancy> discrepancies =
                AuditSnapshotComparator.compare(expected, actual.orElseThrow());

        assertThat(discrepancies).hasSize(1);
        AuditDiscrepancy discrepancy = discrepancies.get(0);
        assertThat(discrepancy.field()).isEqualTo(AuditColumnKey.PAYMENT_METHOD);
        assertThat(discrepancy.expectedValue().strip()).isEqualTo("00");
        assertThat(discrepancy.actualValue().strip()).isEqualTo(MUTATED_PAYMENT_METHOD_CODE);
        assertThat(discrepancy.severity()).isEqualTo(AuditDiscrepancySeverity.ERROR);
    }

    // A change made outside the bridge, on the row of the external ERP.
    private void mutateTheHeader(String column, String value) {
        jdbcTemplate.update("UPDATE albfacca SET " + column + " = ? WHERE CAN = ? AND EJEALB = ? AND NUMALB = ?",
                value, CHANNEL, STORED_EXERCISE, NOTE_NUMBER);
        em.clear();
    }

    private String storedValueOf(String column) {
        return jdbcTemplate.queryForObject(
                "SELECT " + column + " FROM albfacca WHERE CAN = ? AND EJEALB = ? AND NUMALB = ?",
                String.class, CHANNEL, STORED_EXERCISE, NOTE_NUMBER);
    }

    // The note of the window: a real aggregate with the issue date the range is built on.
    private static SalesNote aNoteOf(int noteNumber, LocalDate issueDate) {
        return aNoteOfExercise(noteNumber, 2026, issueDate);
    }

    // The note of the window with an explicit exercise: the range is a window of issue dates, so
    // two notes of two exercises live in the same window.
    private static SalesNote aNoteOfExercise(int noteNumber, int exercise, LocalDate issueDate) {
        Currency currency = Currency.EUR;
        Quantity one = Quantity.create(BigDecimal.ONE);
        SalesNoteLine line = SalesNoteLine.create(
                LineHierarchy.standalone(LineNumber.create(1)),
                ProductSku.create("SKU-1"),
                LineDescription.create("Description 1"),
                Weight.create(new BigDecimal("1.000")),
                null,
                one,
                WarrantyCoverage.none(),
                LineCommercialPricing.create(amount("60.00", currency), amount("100.00", currency),
                        LineDiscount.none(), one),
                LineTaxInfo.create(ProductVatType.STANDARD, VatRate.create(new BigDecimal("21.00"))),
                List.of(),
                List.of());
        DocumentTotals totals = DocumentTotals.create(
                amount("100.00", currency),
                amount("21.00", currency),
                amount("0.00", currency),
                amount("121.00", currency),
                List.of(VatBreakdownLine.create(ProductVatType.STANDARD, VatRate.create(new BigDecimal("21.00")),
                        amount("100.00", currency), amount("21.00", currency), amount("121.00", currency))));
        return SalesNote.create(SalesNoteId.create(Exercise.create(exercise), NoteNumber.create(noteNumber)),
                BillingSeries.MAIN,
                DocumentDates.create(Date.of(issueDate), Date.of(issueDate.plusDays(2)),
                        Date.of(issueDate.minusDays(9))),
                References.create(NoteReference.create("ORDER-1"), NoteReference.create("12345"),
                        NoteReference.create("WEB-1")),
                SalesCustomer.create(Code.create(CUSTOMER_CODE), TradeName.create("GRUPO DIGALCO")), null,
                PaymentMethod.create(PaymentMethodName.create(SalesNoteMother.PAYMENT_METHOD_NAME),
                        PaymentDays.of(List.of(10, 20)), PaymentIntervalDays.create(30), NumberOfPayments.create(2)),
                BillingType.MONTHLY,
                TaxConfiguration.create(VatRegime.of("RE"), VatExemption.NONE,
                        DocumentVatRates.create(Map.of(ProductVatType.STANDARD, VatRate.create(new BigDecimal("21.00")))),
                        null),
                totals,
                ShippingDetails.create( TransportType.PAID,
                        Address.create("CALLE", "Principal", "1", null, null, "A Coruña", "15010", "A Coruña", "ES", "España"),
                        Carrier.create(Code.create(7), ShippingServiceName.create("SEUR")), PackageCount.create(2),
                        Weight.create(new BigDecimal("2.500")),
                        Tracking.create("TRK-123", "https://tracking.example.com/1"), null),
                DocumentObservations.create(ObservationText.create("public observation"),
                        ObservationText.create("internal observation")),
                DocumentCurrency.euro(), List.of(line));
    }

    private static Amount amount(String value, Currency currency) {
        return Amount.create(new BigDecimal(value), currency);
    }

    // The projection the application layer hands to the adapter: the code of the projection is
    // the payment method code of the row.
    private static PaymentMethodProjection projection() {
        return new PaymentMethodProjection("00", SalesNoteMother.PAYMENT_METHOD_NAME, false);
    }

    // The projection of the catalogue of postal codes: the code of the projection is the postal
    // code the writer persists, never the one Datom sent.
    private static PostalCodeProjection postalCodeProjection() {
        return new PostalCodeProjection(CANONICAL_POSTAL_CODE, "A Coruña", "A Coruña", "España", "ES");
    }

    // The copy of a header of the ERP in another channel. The table has NOT NULL columns without
    // a default, so the copy carries every column of the original row.
    private void copyTheHeaderToAnotherChannel(int exercise, int number, String channel, int copyNumber) {
        List<String> columns = jdbcTemplate.queryForList(
                "SELECT COLUMN_NAME FROM INFORMATION_SCHEMA.COLUMNS WHERE TABLE_NAME = 'albfacca'",
                String.class);
        String columnList = String.join(", ", columns);
        String selectList = columns.stream()
                .map(column -> {
                    if ("CAN".equalsIgnoreCase(column)) {
                        return "'" + channel + "'";
                    }
                    if ("NUMALB".equalsIgnoreCase(column)) {
                        return String.valueOf(copyNumber);
                    }
                    return column;
                })
                .collect(Collectors.joining(", "));
        jdbcTemplate.update("INSERT INTO albfacca (" + columnList + ") SELECT " + selectList
                + " FROM albfacca WHERE CAN = ? AND EJEALB = ? AND NUMALB = ?",
                CHANNEL, exercise, number);
    }
}
