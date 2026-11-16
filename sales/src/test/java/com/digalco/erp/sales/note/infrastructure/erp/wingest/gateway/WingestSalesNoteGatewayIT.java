package com.digalco.erp.sales.note.infrastructure.erp.wingest.gateway;

import com.digalco.erp.customer.infrastructure.erp.wingest.entity.CustomerEntityMother;
import com.digalco.erp.sales.note.application.ports.ErpSalesNoteGateway;
import com.digalco.erp.sales.note.application.usecase.DeleteSalesNoteUseCase;
import com.digalco.erp.sales.note.application.usecase.ExternalSalesNoteStatus;
import com.digalco.erp.sales.note.application.usecase.SalesNoteAlreadyInvoicedException;
import com.digalco.erp.sales.note.domain.entities.SalesNote;
import com.digalco.erp.shared.domain.valueobjects.fiscal.NoteNumber;
import com.digalco.erp.sales.note.domain.valueobjects.SalesNoteId;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.entity.SalesNoteEntity;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.entity.SalesNoteLineEntity;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.mapper.SalesNoteDefaults;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.repository.WingestSalesNoteJpaRepository;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.repository.WingestSalesNoteLineJpaRepository;
import com.digalco.erp.shared.application.projection.PaymentMethodProjection;
import com.digalco.erp.shared.domain.valueobjects.fiscal.Exercise;
import com.digalco.erp.shared.infrastructure.erp.wingest.counter.key.DomainCounterKey;
import com.digalco.erp.shared.infrastructure.erp.wingest.counter.key.TechnicalSequenceKey;
import com.digalco.erp.shared.infrastructure.erp.wingest.counter.repository.WingestNewContadorJpaRepository;
import com.digalco.erp.shared.infrastructure.erp.wingest.counter.service.WingestCounterService;
import com.digalco.erp.shared.infrastructure.erp.wingest.paymentmethods.entity.PaymentMethodsEntity;
import com.digalco.erp.shared.infrastructure.erp.wingest.paymentmethods.repository.WingestPaymentMethodGateway;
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
import org.springframework.context.annotation.Import;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.jdbc.core.ConnectionCallback;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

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
        WingestSalesNoteGateway.class,
        WingestCounterService.class,
        WingestPaymentMethodGateway.class
})
@DisplayName("WingestSalesNoteGateway (port impl — real SQL Server)")
class WingestSalesNoteGatewayIT extends AbstractMssqlIT {

    private static final String CHANNEL = SalesNoteDefaults.CHANNEL;

    private static final int EXERCISE = SalesNoteMother.EXERCISE;

    // Wingest stores the fiscal year in a two digit column, so every row of the ERP carries the
    // two digit form of the domain exercise (ADR-037).
    private static final int STORED_EXERCISE = 26;

    private static final int NOTE_NUMBER = SalesNoteMother.NOTE_NUMBER;

    private static final Exercise EXERCISE_KEY = Exercise.create(EXERCISE);

    private static final NoteNumber NOTE_NUMBER_KEY = NoteNumber.create(NOTE_NUMBER);

    // The natural key of the hierarchical note: the channel of a delivery note, the exercise and
    // the number Datom sent.
    private static final String HIERARCHICAL_KEY =
            "CAN = 'B' AND EJEALB = " + STORED_EXERCISE + " AND NUMALB = "
                    + SalesNoteMother.HIERARCHICAL_NOTE_NUMBER;

    @Autowired
    private ErpSalesNoteGateway gateway;

    @Autowired
    private WingestSalesNoteJpaRepository headerRepository;

    @Autowired
    private WingestSalesNoteLineJpaRepository lineRepository;

    @Autowired
    private WingestNewContadorJpaRepository counterRepository;

    @Autowired
    private TestEntityManager em;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @BeforeEach
    void seedPaymentMethodCatalogue() {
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

        // The canonical customer of the bridge: the note of the hierarchical lines belongs to it.
        em.persistAndFlush(CustomerEntityMother.theCanonicalCustomer().build());

        // The articles of the real catalogue: the script writes on its own connection, outside the
        // test transaction, so its rows survive every test method.
        MssqlSeedScripts.seedWingestArticles();

        em.clear();
    }

    @Nested
    @DisplayName("create (insert against SQL Server)")
    class Create {

        @Test
        @DisplayName("create inserts the header and every line, and the line resolves its header")
        void createInsertsTheHeaderAndEveryLine() {
            gateway.create(SalesNoteMother.aNote(), projection(), null);

            em.flush();
            em.clear();

            assertThat(headerRepository.findByIdCanAndIdEjealbAndIdNumalb(CHANNEL, STORED_EXERCISE, NOTE_NUMBER))
                    .isPresent();
            List<SalesNoteLineEntity> lines = storedLines();
            assertThat(lines).hasSize(2);
            assertThat(lines.get(0).getIdentification().getNumlin()).isEqualTo(1);
            assertThat(lines.get(1).getIdentification().getNumlin()).isEqualTo(2);
            assertThat(lines.get(0).getNote()).isNotNull();
            assertThat(lines.get(0).getNote().getId().getCan()).isEqualTo(CHANNEL);
            assertThat(lines.get(0).getNote().getId().getEjealb()).isEqualTo(STORED_EXERCISE);
            assertThat(lines.get(0).getNote().getId().getNumalb()).isEqualTo(NOTE_NUMBER);
        }

        @Test
        @DisplayName("create returns the note rehydrated from the persisted rows")
        void createReturnsTheNoteRehydratedFromThePersistedRows() {
            SalesNote rehydrated = gateway.create(SalesNoteMother.aNote(), projection(), null);

            assertThat(rehydrated.lines())
                    .as("the returned note carries the persisted lines")
                    .hasSize(2);
            assertThat(rehydrated.lines().get(0).sku().value()).isEqualTo("SKU-1");
            assertThat(rehydrated.lines().get(1).sku().value()).isEqualTo("SKU-2");
            assertThat(rehydrated.totals().total().value()).isEqualByComparingTo("231.00");
            assertThat(rehydrated.totals().taxableBase().value()).isEqualByComparingTo("200.00");
            assertThat(rehydrated.customer().code().value())
                    .isEqualTo(CustomerEntityMother.CANONICAL_CUSTOMER_CODE);
        }

        @Test
        @DisplayName("create allocates the sale identifier and the line identifiers from the Wingest counters")
        void createAllocatesTheIdentifiersFromTheCounters() {
            gateway.create(SalesNoteMother.aNote(), projection(), null);

            em.flush();
            em.clear();

            SalesNoteEntity header = storedHeader();
            assertThat(header.getAudit().getIdventa())
                    .as("the sale identifier comes from the IDVENTA sequence, never from the domain")
                    .isEqualTo(1L);
            assertThat(counterRepository.findById(TechnicalSequenceKey.forSalesId().id()).orElseThrow().getNumero())
                    .isEqualTo(1L);
            assertThat(counterRepository.findById(TechnicalSequenceKey.forLineId().id()).orElseThrow().getNumero())
                    .as("the two lines reserve a block of two line identifiers")
                    .isEqualTo(2L);
            assertThat(counterRepository.findById(DomainCounterKey.forSalesNote(STORED_EXERCISE).id())
                    .orElseThrow().getNumero())
                    .as("the note number sent by Datom advances the note counter")
                    .isEqualTo((long) NOTE_NUMBER);

            List<SalesNoteLineEntity> lines = storedLines();
            assertThat(lines.get(0).getIdentification().getIdlinea()).isEqualTo(1);
            assertThat(lines.get(1).getIdentification().getIdlinea()).isEqualTo(2);
        }

        @Test
        @DisplayName("create writes zero in the numeric columns that carry no value")
        void createWritesZeroInTheNumericColumnsWithoutSource() {
            gateway.create(SalesNoteMother.aNote(), projection(), null);

            em.flush();
            em.clear();

            SalesNoteEntity header = storedHeader();
            assertThat(header.getBilling().getNumfac()).isZero();
            assertThat(header.getBilling().getEjefac()).isZero();
            assertThat(header.getAudit().getCodope()).isZero();
            assertThat(header.getAudit().getWebnum()).isZero();
            assertThat(header.getCommercialConditions().getForpag())
                    .as("the payment method resolved from the catalogue is the code of the row")
                    .isEqualTo("00");
            assertThat(header.getForeignCurrency()).isNotNull();
            assertThat(header.getForeignCurrency().getTotdiv()).isEqualByComparingTo("0.000000");
            assertThat(header.getForeignCurrency().getGasfindiv()).isEqualByComparingTo("0.000000");
            assertThat(header.getForeignCurrency().getImpbas1div()).isEqualByComparingTo("0.000000");
            assertThat(header.getForeignCurrency().getImpiva1div()).isEqualByComparingTo("0.000000");
            assertThat(header.getForeignCurrency().getImprec1div()).isEqualByComparingTo("0.000000");
        }
    }

    @Nested
    @DisplayName("hierarchical lines (base equipment, workshop extension and warranty extension)")
    class HierarchicalLines {

        @Test
        @DisplayName("create persists the header and the three lines of the hierarchical note")
        void createPersistsTheHeaderAndTheThreeLines() {
            gateway.create(SalesNoteMother.aNoteWithAHierarchicalEquipment(), canonicalProjection(), null);

            em.flush();
            em.clear();

            List<Map<String, Object>> headers = jdbcTemplate.queryForList(
                    "SELECT CODCLI AS CODCLI, SERFAC AS SERFAC, FORPAG AS FORPAG, NUMPAG AS NUMPAG, "
                            + "PRIPAG AS PRIPAG, ENTPAG AS ENTPAG, DIAPAG1 AS DIAPAG1, DIAPAG2 AS DIAPAG2, "
                            + "IDVENTA AS IDVENTA, NETO AS NETO, TOTCOS AS TOTCOS, IMPBAS1 AS IMPBAS1, "
                            + "IMPIVA1 AS IMPIVA1, TOTFAC AS TOTFAC, NUMFAC AS NUMFAC, EJEFAC AS EJEFAC "
                            + "FROM albfacca WHERE " + HIERARCHICAL_KEY);
            assertThat(headers).as("the header of the hierarchical note").hasSize(1);
            Map<String, Object> header = headers.get(0);
            assertThat(intOf(header, "CODCLI")).isEqualTo(205);
            assertThat(intOf(header, "SERFAC")).isEqualTo(1);
            assertThat((String) header.get("FORPAG")).isEqualTo("G0");
            assertThat(intOf(header, "NUMPAG")).isEqualTo(2);
            assertThat(intOf(header, "PRIPAG")).isEqualTo(30);
            assertThat(intOf(header, "ENTPAG")).isEqualTo(30);
            assertThat(intOf(header, "DIAPAG1")).isEqualTo(10);
            assertThat(intOf(header, "DIAPAG2")).isEqualTo(20);
            assertThat(intOf(header, "IDVENTA")).isEqualTo(1);
            assertThat(decimalOf(header, "NETO")).isEqualByComparingTo("1350.000000");
            assertThat(decimalOf(header, "TOTCOS")).isEqualByComparingTo("830.000000");
            assertThat(decimalOf(header, "IMPBAS1")).isEqualByComparingTo("1350.000000");
            assertThat(decimalOf(header, "IMPIVA1")).isEqualByComparingTo("283.500000");
            assertThat(decimalOf(header, "TOTFAC")).isEqualByComparingTo("1633.500000");
            assertThat(intOf(header, "NUMFAC")).isZero();
            assertThat(intOf(header, "EJEFAC")).isZero();

            List<Map<String, Object>> lines = storedHierarchicalLines();
            assertThat(lines).as("the three lines of the hierarchical note").hasSize(3);
            assertThat(intOf(lines.get(0), "NUMLIN")).isEqualTo(1);
            assertThat(intOf(lines.get(1), "NUMLIN")).isEqualTo(2);
            assertThat(intOf(lines.get(2), "NUMLIN")).isEqualTo(3);
            assertThat(intOf(lines.get(0), "IDLINEA")).isEqualTo(1);
            assertThat(intOf(lines.get(1), "IDLINEA")).isEqualTo(2);
            assertThat(intOf(lines.get(2), "IDLINEA")).isEqualTo(3);
            assertThat((String) lines.get(0).get("CODART")).isEqualTo(SalesNoteMother.BASE_EQUIPMENT_SKU);
            assertThat((String) lines.get(1).get("CODART")).isEqualTo(SalesNoteMother.WORKSHOP_EXTENSION_SKU);
            assertThat((String) lines.get(2).get("CODART")).isEqualTo(SalesNoteMother.WARRANTY_EXTENSION_SKU);
            for (Map<String, Object> line : lines) {
                assertThat(decimalOf(line, "CANPED")).isEqualByComparingTo("1.000000");
                assertThat(decimalOf(line, "CANSER")).isEqualByComparingTo("1.000000");
                assertThat((String) line.get("TIPIVAART")).isEqualTo("N");
                assertThat(intOf(line, "CODCLI")).isEqualTo(205);
            }
        }

        @Test
        @DisplayName("the extensions carry their role and their parent line in the COMENTAR envelope")
        void theExtensionsCarryTheirRoleAndTheirParentLine() {
            gateway.create(SalesNoteMother.aNoteWithAHierarchicalEquipment(), canonicalProjection(), null);

            em.flush();
            em.clear();

            List<Map<String, Object>> lines = storedHierarchicalLines();
            assertThat((String) lines.get(0).get("COMENTAR"))
                    .as("a standalone line carries no envelope, so the legacy screen is not flooded")
                    .isEmpty();
            assertThat((String) lines.get(1).get("COMENTAR"))
                    .isEqualTo("{\"role\":\"WORKSHOP_EXTENSION\",\"parentLineNumber\":1,\"mainComponent\":false}");
            assertThat((String) lines.get(2).get("COMENTAR"))
                    .isEqualTo("{\"role\":\"WARRANTY_EXTENSION\",\"parentLineNumber\":1,\"mainComponent\":false}");
        }

        @Test
        @DisplayName("the prices, the costs and the subtotals of the lines are the declared ones")
        void thePricesTheCostsAndTheSubtotalsAreTheDeclaredOnes() {
            gateway.create(SalesNoteMother.aNoteWithAHierarchicalEquipment(), canonicalProjection(), null);

            em.flush();
            em.clear();

            List<Map<String, Object>> lines = storedHierarchicalLines();
            assertLinePricing(lines.get(0), "1200.000000", "800.000000", "1200.000000");
            assertLinePricing(lines.get(1), "60.000000", "20.000000", "60.000000");
            assertLinePricing(lines.get(2), "90.000000", "10.000000", "90.000000");
        }

        @Test
        @DisplayName("the counters reserve the identifiers of the note in one block")
        void theCountersReserveTheIdentifiersOfTheNoteInOneBlock() {
            gateway.create(SalesNoteMother.aNoteWithAHierarchicalEquipment(), canonicalProjection(), null);

            em.flush();
            em.clear();

            assertThat(counterNumber("ZZ", 99, "IDVENTA"))
                    .as("the sale identifier is allocated by the Wingest sequence")
                    .isEqualTo(1L);
            assertThat(counterNumber("ZZ", 99, "IDLINEA"))
                    .as("the three line identifiers are reserved in one block")
                    .isEqualTo(3L);
            assertThat(counterNumber("B", STORED_EXERCISE, "NUMALBCLI"))
                    .as("the Datom-owned counter only advances with the number Datom sent")
                    .isEqualTo((long) SalesNoteMother.HIERARCHICAL_NOTE_NUMBER);
        }

        @Test
        @DisplayName("every line points to an article of the seeded catalogue")
        void everyLinePointsToAnArticleOfTheSeededCatalogue() {
            gateway.create(SalesNoteMother.aNoteWithAHierarchicalEquipment(), canonicalProjection(), null);

            em.flush();
            em.clear();

            List<String> codes = jdbcTemplate.queryForList(
                    "SELECT CODART AS CODART FROM articulo WHERE CODART IN ('HP00156', 'AMP00014', 'AMP00025')",
                    String.class);
            assertThat(codes)
                    .as("the three articles of the lines really exist in the catalogue")
                    .containsExactlyInAnyOrder(SalesNoteMother.BASE_EQUIPMENT_SKU,
                            SalesNoteMother.WORKSHOP_EXTENSION_SKU, SalesNoteMother.WARRANTY_EXTENSION_SKU);

            Integer customers = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) AS CUSTOMERS FROM clientes WHERE CODCLI = 205", Integer.class);
            assertThat(customers).as("the customer of the note really exists in the ERP").isEqualTo(1);
        }
    }

    @Nested
    @DisplayName("the serial numbers of a line (the SERIE column)")
    class SerialNumbers {

        @Test
        @DisplayName("create writes the serial numbers of the line comma separated, without spaces")
        void createWritesTheSerialNumbersCommaSeparated() {
            gateway.create(SalesNoteMother.aNoteWithSerialNumbers(), projection(), null);

            em.flush();
            em.clear();

            List<Map<String, Object>> lines = jdbcTemplate.queryForList(
                    "SELECT NUMLIN AS NUMLIN, SERIE AS SERIE FROM albfacli "
                            + "WHERE CAN = ? AND EJEALB = ? AND NUMALB = ? ORDER BY NUMLIN",
                    CHANNEL, STORED_EXERCISE, SalesNoteMother.SERIAL_NOTE_NUMBER);
            assertThat(lines).as("the two lines of the note with serial numbers").hasSize(2);
            assertThat((String) lines.get(0).get("SERIE"))
                    .as("Wingest stores the serial numbers of a line comma separated")
                    .isEqualTo(SalesNoteMother.FIRST_SERIAL_NUMBER + "," + SalesNoteMother.SECOND_SERIAL_NUMBER);
            assertThat((String) lines.get(1).get("SERIE"))
                    .as("a line without serial numbers stores an empty text")
                    .isEmpty();
        }
    }

    @Nested
    @DisplayName("update (reconciliation against SQL Server)")
    class Update {

        @Test
        @DisplayName("update rewrites the data of the line that survives and keeps the identity of its row")
        void updateRewritesTheSurvivingLineAndKeepsTheRowIdentity() {
            gateway.create(SalesNoteMother.aNote(), projection(), null);
            em.flush();
            em.clear();
            SalesNoteLineEntity stored = storedLines().get(0);
            Integer idrecno = stored.getIdrecno();
            Integer idlinea = stored.getIdentification().getIdlinea();

            gateway.update(SalesNoteMother.aNoteWithAMutatedFirstLine(), projection(), null);
            em.flush();
            em.clear();

            List<SalesNoteLineEntity> lines = storedLines();
            assertThat(lines).hasSize(2);
            SalesNoteLineEntity first = lines.get(0);
            assertThat(first.getIdentification().getNumlin()).isEqualTo(1);
            assertThat(first.getIdrecno())
                    .as("the row that survives the reconciliation keeps its identity")
                    .isEqualTo(idrecno);
            assertThat(first.getIdentification().getIdlinea()).isEqualTo(idlinea);
            assertThat(first.getPricing().getPreven())
                    .as("the surviving line carries the new amount")
                    .isEqualByComparingTo("120.000000");
        }

        @Test
        @DisplayName("update removes the absent line and reserves a new identifier for the added one")
        void updateRemovesTheAbsentLineAndReservesANewIdentifierForTheAddedOne() {
            gateway.create(SalesNoteMother.aNote(), projection(), null);
            em.flush();
            em.clear();
            List<SalesNoteLineEntity> stored = storedLines();
            Integer keptIdrecno = stored.get(0).getIdrecno();
            Integer keptIdlinea = stored.get(0).getIdentification().getIdlinea();
            Integer removedIdrecno = stored.get(1).getIdrecno();
            // The invoice exercise is set but the note carries no invoice number yet.
            SalesNoteEntity header = storedHeader();
            header.getBilling().setEjefac(2026);
            em.flush();
            em.clear();

            gateway.update(SalesNoteMother.aNoteWithTheSecondLineReplacedByAThirdOne(), projection(), null);
            em.flush();
            em.clear();

            List<SalesNoteLineEntity> lines = storedLines();
            assertThat(lines).hasSize(2);
            assertThat(lines.get(0).getIdentification().getNumlin()).isEqualTo(1);
            assertThat(lines.get(1).getIdentification().getNumlin()).isEqualTo(3);
            assertThat(lines.get(0).getIdrecno()).isEqualTo(keptIdrecno);
            assertThat(lines.get(0).getIdentification().getIdlinea()).isEqualTo(keptIdlinea);
            assertThat(lines.get(1).getIdrecno())
                    .as("the added line is a new row, so it carries a new row identity")
                    .isNotEqualTo(removedIdrecno);
            assertThat(lines.get(1).getIdentification().getIdlinea())
                    .as("the added line takes the identifier reserved by the counter")
                    .isEqualTo(3);

            SalesNoteEntity reloaded = storedHeader();
            assertThat(reloaded.getAudit().getIdventa())
                    .as("the update keeps the sale identifier of the stored row")
                    .isEqualTo(1L);
            assertThat(reloaded.getBilling().getNumfac()).isZero();
            assertThat(reloaded.getBilling().getEjefac()).isEqualTo(2026);
            assertThat(reloaded.getReferences().getUltlin()).isEqualTo(2L);
        }

        @Test
        @DisplayName("update returns the note with the reconciled lines")
        void updateReturnsTheNoteWithTheReconciledLines() {
            gateway.create(SalesNoteMother.aNote(), projection(), null);
            em.flush();
            em.clear();

            SalesNote rehydrated = gateway.update(
                    SalesNoteMother.aNoteWithTheSecondLineReplacedByAThirdOne(), projection(), null);

            assertThat(rehydrated.lines())
                    .as("the returned note carries the reconciled lines")
                    .hasSize(2);
            assertThat(rehydrated.lines().get(0).lineNumber().value())
                    .as("the line that survives the reconciliation keeps its identity")
                    .isEqualTo(1);
            assertThat(rehydrated.lines().get(1).lineNumber().value())
                    .as("the added line is present and the dropped one is gone")
                    .isEqualTo(3);
            assertThat(rehydrated.totals().total().value()).isEqualByComparingTo("231.00");
        }

        @Test
        @DisplayName("update refuses to touch a note that already carries an invoice number")
        void updateRefusesAnInvoicedNote() {
            gateway.create(SalesNoteMother.aNote(), projection(), null);
            SalesNoteEntity header = storedHeader();
            header.getBilling().setNumfac(987);
            em.flush();
            em.clear();

            assertThatThrownBy(() -> gateway.update(SalesNoteMother.aNoteWithAMutatedFirstLine(), projection(), null))
                    .isInstanceOf(SalesNoteAlreadyInvoicedException.class);
        }
    }

    @Nested
    @DisplayName("findNoteStatus (read by the natural key of the row)")
    class FindNoteStatus {

        @Test
        @DisplayName("findNoteStatus returns the status of an existing note")
        void findNoteStatusReturnsTheStatusOfAnExistingNote() {
            gateway.create(SalesNoteMother.aNote(), projection(), null);
            em.flush();
            em.clear();

            Optional<ExternalSalesNoteStatus> status =
                    gateway.findNoteStatus(SalesNoteId.create(EXERCISE_KEY, NOTE_NUMBER_KEY));

            assertThat(status).isPresent();
            assertThat(status.get().exists()).isTrue();
            assertThat(status.get().invoiced()).isFalse();
            assertThat(status.get().total()).isEqualByComparingTo("231.000000");
        }

        @Test
        @DisplayName("findNoteStatus reports an invoiced note when the invoice number is positive")
        void findNoteStatusReportsAnInvoicedNote() {
            gateway.create(SalesNoteMother.aNote(), projection(), null);
            SalesNoteEntity header = storedHeader();
            header.getBilling().setNumfac(987);
            em.flush();
            em.clear();

            Optional<ExternalSalesNoteStatus> status =
                    gateway.findNoteStatus(SalesNoteId.create(EXERCISE_KEY, NOTE_NUMBER_KEY));

            assertThat(status).isPresent();
            assertThat(status.get().invoiced()).isTrue();
        }

        @Test
        @DisplayName("findNoteStatus finds the note whatever series the row carries: the series is not part of the key")
        void findNoteStatusFindsTheNoteWhateverSeriesTheRowCarries() {
            gateway.create(SalesNoteMother.aNote(), projection(), null);
            SalesNoteEntity header = storedHeader();
            header.getIdentification().setSerfac(2);
            em.flush();
            em.clear();

            assertThat(gateway.findNoteStatus(SalesNoteId.create(EXERCISE_KEY, NOTE_NUMBER_KEY))).isPresent();
        }

        @Test
        @DisplayName("findNoteStatus returns empty for a note that does not exist")
        void findNoteStatusReturnsEmptyForAnUnknownNote() {
            assertThat(gateway.findNoteStatus(SalesNoteId.create(EXERCISE_KEY, NOTE_NUMBER_KEY))).isEmpty();
        }
    }

    @Nested
    @DisplayName("delete (the cascade against SQL Server)")
    class Delete {

        @Test
        @DisplayName("delete removes the header and every line of the note")
        void deleteRemovesTheHeaderAndEveryLine() {
            gateway.create(SalesNoteMother.aNote(), projection(), null);
            em.flush();
            em.clear();

            gateway.delete(SalesNoteId.create(EXERCISE_KEY, NOTE_NUMBER_KEY));
            em.flush();
            em.clear();

            assertThat(rowCount("albfacca", STORED_EXERCISE, NOTE_NUMBER))
                    .as("the header of the note is gone")
                    .isZero();
            assertThat(rowCount("albfacli", STORED_EXERCISE, NOTE_NUMBER))
                    .as("the lines of the note are gone")
                    .isZero();
        }

        @Test
        @DisplayName("delete of a note that does not exist touches nothing and does not fail")
        void deleteOfAnUnknownNoteTouchesNothing() {
            assertThatCode(() -> gateway.delete(SalesNoteId.create(EXERCISE_KEY, NOTE_NUMBER_KEY))).doesNotThrowAnyException();

            em.flush();
            em.clear();

            assertThat(rowCount("albfacca", STORED_EXERCISE, NOTE_NUMBER)).isZero();
            assertThat(rowCount("albfacli", STORED_EXERCISE, NOTE_NUMBER)).isZero();
        }

        @Test
        @DisplayName("delete removes the note and leaves the sibling note untouched")
        void deleteRemovesOnlyTheNote() {
            gateway.create(SalesNoteMother.aNote(), projection(), null);
            gateway.create(SalesNoteMother.aNoteWithSerialNumbers(), projection(), null);
            em.flush();
            em.clear();

            gateway.delete(SalesNoteId.create(EXERCISE_KEY, NOTE_NUMBER_KEY));
            em.flush();
            em.clear();

            assertThat(rowCount("albfacca", STORED_EXERCISE, NOTE_NUMBER))
                    .as("the header of the deleted note is gone")
                    .isZero();
            assertThat(rowCount("albfacli", STORED_EXERCISE, NOTE_NUMBER))
                    .as("the lines of the deleted note are gone")
                    .isZero();
            assertThat(rowCount("albfacca", STORED_EXERCISE, SalesNoteMother.SERIAL_NOTE_NUMBER))
                    .as("the header of the sibling note survives")
                    .isEqualTo(1);
            assertThat(rowCount("albfacli", STORED_EXERCISE, SalesNoteMother.SERIAL_NOTE_NUMBER))
                    .as("the lines of the sibling note survive")
                    .isEqualTo(2);
        }

        @Test
        @DisplayName("an invoiced note is never deleted: the guard rejects it before the erase")
        void anInvoicedNoteIsNeverDeleted() {
            gateway.create(SalesNoteMother.aNote(), projection(), null);
            SalesNoteEntity header = storedHeader();
            header.getBilling().setNumfac(987);
            em.flush();
            em.clear();

            DeleteSalesNoteUseCase useCase = new DeleteSalesNoteUseCase(gateway);

            assertThatThrownBy(() -> useCase.execute(SalesNoteId.create(EXERCISE_KEY, NOTE_NUMBER_KEY)))
                    .isInstanceOf(SalesNoteAlreadyInvoicedException.class);

            // The adapter carries its own defensive gate: a note invoiced after the validation
            // is not erased either.
            assertThatThrownBy(() -> gateway.delete(SalesNoteId.create(EXERCISE_KEY, NOTE_NUMBER_KEY)))
                    .isInstanceOf(SalesNoteAlreadyInvoicedException.class);

            em.flush();
            em.clear();

            assertThat(rowCount("albfacca", STORED_EXERCISE, NOTE_NUMBER))
                    .as("the header of the invoiced note survives")
                    .isEqualTo(1);
            assertThat(rowCount("albfacli", STORED_EXERCISE, NOTE_NUMBER))
                    .as("the lines of the invoiced note survive")
                    .isEqualTo(2);
        }
    }

    @Nested
    @DisplayName("the physical exercise of Wingest (two digits)")
    class StoredExercise {

        // The sibling note of the note under test: it shares the exercise and differs in the
        // number, so the deletion of one of them never touches the other.
        private static final int SIBLING_NOTE_NUMBER = 103;

        @Test
        @DisplayName("the persisted header and lines carry the two digit exercise")
        void thePersistedRowsCarryTheTwoDigitExercise() {
            gateway.create(SalesNoteMother.aNote(), projection(), null);
            em.flush();
            em.clear();

            Integer headerExercise = jdbcTemplate.queryForObject(
                    "SELECT EJEALB AS EJEALB FROM albfacca WHERE CAN = ? AND NUMALB = ?",
                    Integer.class, CHANNEL, NOTE_NUMBER);
            List<Integer> lineExercises = jdbcTemplate.queryForList(
                    "SELECT EJEALB AS EJEALB FROM albfacli WHERE CAN = ? AND NUMALB = ?",
                    Integer.class, CHANNEL, NOTE_NUMBER);

            assertThat(headerExercise)
                    .as("Wingest stores the fiscal year in a two digit column")
                    .isEqualTo(STORED_EXERCISE);
            assertThat(lineExercises)
                    .as("the lines carry the same two digit exercise as the header")
                    .isNotEmpty()
                    .containsOnly(STORED_EXERCISE);
        }

        @Test
        @DisplayName("the note is found with the four digit and with the two digit domain exercise")
        void theNoteIsFoundWithBothDomainExercises() {
            gateway.create(SalesNoteMother.aNote(), projection(), null);
            em.flush();
            em.clear();

            assertThat(gateway.findNoteStatus(SalesNoteId.create(EXERCISE_KEY, NOTE_NUMBER_KEY)))
                    .as("the note is found with the four digit exercise Datom sent")
                    .isPresent();
            assertThat(gateway.findNoteStatus(SalesNoteId.create(Exercise.create(STORED_EXERCISE), NOTE_NUMBER_KEY)))
                    .as("the note is found with the two digit exercise too")
                    .isPresent();
        }

        @Test
        @DisplayName("delete removes the header and the lines of the note and leaves the sibling untouched")
        void deleteRemovesTheHeaderAndTheLinesOfTheNote() {
            gateway.create(SalesNoteMother.aNote(), projection(), null);
            gateway.create(SalesNoteMother.aNoteFor(EXERCISE, SIBLING_NOTE_NUMBER), projection(), null);
            em.flush();
            em.clear();

            gateway.delete(SalesNoteId.create(Exercise.create(STORED_EXERCISE), NOTE_NUMBER_KEY));
            em.flush();
            em.clear();

            assertThat(rowCount("albfacca", STORED_EXERCISE, NOTE_NUMBER))
                    .as("the header of the deleted note is gone")
                    .isZero();
            assertThat(rowCount("albfacli", STORED_EXERCISE, NOTE_NUMBER))
                    .as("the lines of the deleted note are gone")
                    .isZero();
            assertThat(rowCount("albfacca", STORED_EXERCISE, SIBLING_NOTE_NUMBER))
                    .as("the header of the sibling note survives")
                    .isEqualTo(1);
            assertThat(rowCount("albfacli", STORED_EXERCISE, SIBLING_NOTE_NUMBER))
                    .as("the lines of the sibling note survive")
                    .isEqualTo(2);
        }
    }

    @Nested
    @DisplayName("schema (the Wingest tables on SQL Server)")
    class Schema {

        @Test
        @DisplayName("the integration test runs against a real Microsoft SQL Server instance")
        void theTestRunsAgainstMicrosoftSqlServer() {
            String product = jdbcTemplate.execute((ConnectionCallback<String>) connection ->
                    connection.getMetaData().getDatabaseProductName());

            assertThat(product).isEqualTo("Microsoft SQL Server");
        }

        @Test
        @DisplayName("albfacca is created with its natural key and its billing series column")
        void theHeaderTableIsCreatedWithItsNaturalKey() {
            assertThat(columnsOf("albfacca"))
                    .contains("CAN", "EJEALB", "NUMALB", "SERFAC", "NUMFAC", "EJEFAC", "TOTFAC", "IDVENTA");
            assertThat(primaryKeyOf("albfacca"))
                    .as("the persisted natural key of a note is exercise + number, the series is a column")
                    .containsExactlyInAnyOrder("CAN", "EJEALB", "NUMALB");
        }

        @Test
        @DisplayName("albfacli is created with its identity column and its foreign key to the header")
        void theLineTableIsCreatedWithItsIdentityAndItsForeignKey() {
            assertThat(columnsOf("albfacli")).contains("IDRECNO", "CAN", "EJEALB", "NUMALB", "NUMLIN", "IDLINEA");
            assertThat(identityColumnsOf("albfacli")).containsExactly("IDRECNO");
            assertThat(foreignKeyTargetsOf("albfacli")).containsExactly("ALBFACCA");
        }
    }

    // Hibernate generates the identifiers unquoted, so SQL Server stores them in lower case.
    // The collation of the server is case insensitive, so the bridge still matches the upper
    // case Wingest names in its queries: the comparison is normalized here for the same reason.
    private List<String> columnsOf(String table) {
        return jdbcTemplate.queryForList(
                "SELECT UPPER(COLUMN_NAME) FROM INFORMATION_SCHEMA.COLUMNS WHERE TABLE_NAME = ?",
                String.class, table);
    }

    private List<String> primaryKeyOf(String table) {
        return jdbcTemplate.queryForList(
                "SELECT UPPER(k.COLUMN_NAME) FROM INFORMATION_SCHEMA.KEY_COLUMN_USAGE k "
                        + "JOIN INFORMATION_SCHEMA.TABLE_CONSTRAINTS t "
                        + "ON t.CONSTRAINT_NAME = k.CONSTRAINT_NAME AND t.TABLE_NAME = k.TABLE_NAME "
                        + "WHERE k.TABLE_NAME = ? AND t.CONSTRAINT_TYPE = 'PRIMARY KEY'",
                String.class, table);
    }

    private List<String> identityColumnsOf(String table) {
        return jdbcTemplate.queryForList(
                "SELECT UPPER(c.name) FROM sys.columns c WHERE c.object_id = OBJECT_ID(?) AND c.is_identity = 1",
                String.class, table);
    }

    private List<String> foreignKeyTargetsOf(String table) {
        return jdbcTemplate.queryForList(
                "SELECT UPPER(OBJECT_NAME(fk.referenced_object_id)) FROM sys.foreign_keys fk "
                        + "WHERE fk.parent_object_id = OBJECT_ID(?)",
                String.class, table);
    }

    // The projection the application layer hands to the adapter: the code of the projection is
    // the payment method code of the row.
    private static PaymentMethodProjection projection() {
        return new PaymentMethodProjection("00", SalesNoteMother.PAYMENT_METHOD_NAME, false);
    }

    // The projection of the real payment method of the Wingest catalogue.
    private static PaymentMethodProjection canonicalProjection() {
        return new PaymentMethodProjection(SalesNoteMother.CANONICAL_PAYMENT_METHOD_CODE,
                SalesNoteMother.CANONICAL_PAYMENT_METHOD_NAME, true);
    }

    // The lines of the hierarchical note, read from the real database with raw SQL.
    private List<Map<String, Object>> storedHierarchicalLines() {
        return jdbcTemplate.queryForList(
                "SELECT NUMLIN AS NUMLIN, IDLINEA AS IDLINEA, CODART AS CODART, COMENTAR AS COMENTAR, "
                        + "CANPED AS CANPED, CANSER AS CANSER, TIPIVAART AS TIPIVAART, CODCLI AS CODCLI, "
                        + "PREVEN AS PREVEN, PRECOS AS PRECOS, TANDTO AS TANDTO, SUBTOT AS SUBTOT, "
                        + "NETO AS NETO "
                        + "FROM albfacli WHERE " + HIERARCHICAL_KEY + " ORDER BY NUMLIN");
    }

    private void assertLinePricing(Map<String, Object> line,
                                    String expectedPrice,
                                    String expectedCost,
                                    String expectedSubtotal) {
        assertThat(decimalOf(line, "PREVEN")).isEqualByComparingTo(expectedPrice);
        assertThat(decimalOf(line, "PRECOS")).isEqualByComparingTo(expectedCost);
        assertThat(decimalOf(line, "SUBTOT")).isEqualByComparingTo(expectedSubtotal);
        assertThat(decimalOf(line, "NETO")).isEqualByComparingTo(expectedSubtotal);
        assertThat(decimalOf(line, "TANDTO")).isEqualByComparingTo("0.00");
    }

    private long counterNumber(String channel, int exercise, String element) {
        BigDecimal numero = jdbcTemplate.queryForObject(
                "SELECT NUMERO AS NUMERO FROM newcontador WHERE CAN = ? AND EJE = ? AND ELEMENTO = ?",
                BigDecimal.class, channel, exercise, element);
        return numero == null ? -1L : numero.longValue();
    }

    private static int intOf(Map<String, Object> row, String column) {
        return ((Number) row.get(column)).intValue();
    }

    private static BigDecimal decimalOf(Map<String, Object> row, String column) {
        return (BigDecimal) row.get(column);
    }

    private SalesNoteEntity storedHeader() {
        return headerRepository.findByIdCanAndIdEjealbAndIdNumalb(CHANNEL, STORED_EXERCISE, NOTE_NUMBER)
                .orElseThrow();
    }

    private List<SalesNoteLineEntity> storedLines() {
        return lineRepository
                .findByIdentificationCanAndIdentificationEjealbAndIdentificationNumalbOrderByIdentificationNumlinAsc(
                        CHANNEL, STORED_EXERCISE, NOTE_NUMBER);
    }

    // The rows of a table that carry the natural key of the note.
    private int rowCount(String table, int exercise, int number) {
        Integer count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) AS ROWS FROM " + table + " WHERE CAN = ? AND EJEALB = ? AND NUMALB = ?",
                Integer.class, CHANNEL, exercise, number);
        return count == null ? 0 : count;
    }
}
