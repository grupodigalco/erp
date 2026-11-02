package com.digalco.erp.sales.note.infrastructure.erp.wingest.gateway;

import com.digalco.erp.sales.note.application.ports.ErpSalesNoteGateway;
import com.digalco.erp.sales.note.application.usecase.ExternalSalesNoteStatus;
import com.digalco.erp.sales.note.application.usecase.SalesNoteAlreadyInvoicedException;
import com.digalco.erp.sales.note.domain.valueobjects.BillingSeries;
import com.digalco.erp.sales.note.domain.valueobjects.NoteNumber;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.entity.SalesNoteEntity;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.entity.SalesNoteLineEntity;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.mapper.SalesNoteDefaults;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.repository.WingestSalesNoteJpaRepository;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.repository.WingestSalesNoteLineJpaRepository;
import com.digalco.erp.shared.application.projection.PaymentMethodProjection;
import com.digalco.erp.shared.domain.valueobjects.fiscal.Exercise;
import com.digalco.erp.shared.infrastructure.erp.wingest.counter.entity.NewContadorEntityId;
import com.digalco.erp.shared.infrastructure.erp.wingest.counter.repository.WingestNewContadorJpaRepository;
import com.digalco.erp.shared.infrastructure.erp.wingest.counter.service.WingestCounterService;
import com.digalco.erp.shared.infrastructure.erp.wingest.paymentmethods.entity.PaymentMethodsEntity;
import com.digalco.erp.shared.infrastructure.erp.wingest.paymentmethods.repository.WingestPaymentMethodGateway;
import com.digalco.erp.testsupport.mssql.AbstractMssqlIT;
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

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ActiveProfiles("test")
@EntityScan(basePackages = {
        "com.digalco.erp.sales.note.infrastructure.erp.wingest.entity",
        "com.digalco.erp.shared.infrastructure.erp.wingest.counter.entity",
        "com.digalco.erp.shared.infrastructure.erp.wingest.paymentmethods.entity"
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

    private static final int NOTE_NUMBER = SalesNoteMother.NOTE_NUMBER;

    private static final Exercise EXERCISE_KEY = Exercise.create(EXERCISE);

    private static final NoteNumber NOTE_NUMBER_KEY = NoteNumber.create(NOTE_NUMBER);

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
        em.clear();
    }

    @Nested
    @DisplayName("create (insert against SQL Server)")
    class Create {

        @Test
        @DisplayName("create inserts the header and every line, and the line resolves its header")
        void createInsertsTheHeaderAndEveryLine() {
            gateway.create(SalesNoteMother.aNote(), projection());

            em.flush();
            em.clear();

            assertThat(headerRepository.findByIdCanAndIdEjealbAndIdNumalb(CHANNEL, EXERCISE, NOTE_NUMBER))
                    .isPresent();
            List<SalesNoteLineEntity> lines = storedLines();
            assertThat(lines).hasSize(2);
            assertThat(lines.get(0).getIdentification().getNumlin()).isEqualTo(1);
            assertThat(lines.get(1).getIdentification().getNumlin()).isEqualTo(2);
            assertThat(lines.get(0).getNote()).isNotNull();
            assertThat(lines.get(0).getNote().getId().getCan()).isEqualTo(CHANNEL);
            assertThat(lines.get(0).getNote().getId().getEjealb()).isEqualTo(EXERCISE);
            assertThat(lines.get(0).getNote().getId().getNumalb()).isEqualTo(NOTE_NUMBER);
        }

        @Test
        @DisplayName("create allocates the sale identifier and the line identifiers from the Wingest counters")
        void createAllocatesTheIdentifiersFromTheCounters() {
            gateway.create(SalesNoteMother.aNote(), projection());

            em.flush();
            em.clear();

            SalesNoteEntity header = storedHeader();
            assertThat(header.getAudit().getIdventa())
                    .as("the sale identifier comes from the IDVENTA sequence, never from the domain")
                    .isEqualTo(1L);
            assertThat(counterRepository.findById(NewContadorEntityId.forSalesId()).orElseThrow().getNumero())
                    .isEqualTo(1L);
            assertThat(counterRepository.findById(NewContadorEntityId.forLineId()).orElseThrow().getNumero())
                    .as("the two lines reserve a block of two line identifiers")
                    .isEqualTo(2L);
            assertThat(counterRepository.findById(NewContadorEntityId.forSalesNote(EXERCISE))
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
            gateway.create(SalesNoteMother.aNote(), projection());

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
    @DisplayName("update (reconciliation against SQL Server)")
    class Update {

        @Test
        @DisplayName("update rewrites the data of the line that survives and keeps the identity of its row")
        void updateRewritesTheSurvivingLineAndKeepsTheRowIdentity() {
            gateway.create(SalesNoteMother.aNote(), projection());
            em.flush();
            em.clear();
            SalesNoteLineEntity stored = storedLines().get(0);
            Integer idrecno = stored.getIdrecno();
            Integer idlinea = stored.getIdentification().getIdlinea();

            gateway.update(SalesNoteMother.aNoteWithAMutatedFirstLine(), projection());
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
            gateway.create(SalesNoteMother.aNote(), projection());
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

            gateway.update(SalesNoteMother.aNoteWithTheSecondLineReplacedByAThirdOne(), projection());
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
        @DisplayName("update refuses to touch a note that already carries an invoice number")
        void updateRefusesAnInvoicedNote() {
            gateway.create(SalesNoteMother.aNote(), projection());
            SalesNoteEntity header = storedHeader();
            header.getBilling().setNumfac(987);
            em.flush();
            em.clear();

            assertThatThrownBy(() -> gateway.update(SalesNoteMother.aNoteWithAMutatedFirstLine(), projection()))
                    .isInstanceOf(SalesNoteAlreadyInvoicedException.class);
        }
    }

    @Nested
    @DisplayName("findNoteStatus (read by full natural key)")
    class FindNoteStatus {

        @Test
        @DisplayName("findNoteStatus returns the status of an existing note")
        void findNoteStatusReturnsTheStatusOfAnExistingNote() {
            gateway.create(SalesNoteMother.aNote(), projection());
            em.flush();
            em.clear();

            Optional<ExternalSalesNoteStatus> status =
                    gateway.findNoteStatus(EXERCISE_KEY, BillingSeries.MAIN, NOTE_NUMBER_KEY);

            assertThat(status).isPresent();
            assertThat(status.get().exists()).isTrue();
            assertThat(status.get().invoiced()).isFalse();
            assertThat(status.get().total()).isEqualByComparingTo("231.000000");
        }

        @Test
        @DisplayName("findNoteStatus reports an invoiced note when the invoice number is positive")
        void findNoteStatusReportsAnInvoicedNote() {
            gateway.create(SalesNoteMother.aNote(), projection());
            SalesNoteEntity header = storedHeader();
            header.getBilling().setNumfac(987);
            em.flush();
            em.clear();

            Optional<ExternalSalesNoteStatus> status =
                    gateway.findNoteStatus(EXERCISE_KEY, BillingSeries.MAIN, NOTE_NUMBER_KEY);

            assertThat(status).isPresent();
            assertThat(status.get().invoiced()).isTrue();
        }

        @Test
        @DisplayName("findNoteStatus does not find a note that belongs to another series")
        void findNoteStatusDoesNotFindANoteOfAnotherSeries() {
            gateway.create(SalesNoteMother.aNote(), projection());
            SalesNoteEntity header = storedHeader();
            header.getIdentification().setSerfac(BillingSeries.RECTIFYING.code());
            em.flush();
            em.clear();

            assertThat(gateway.findNoteStatus(EXERCISE_KEY, BillingSeries.MAIN, NOTE_NUMBER_KEY)).isEmpty();
            assertThat(gateway.findNoteStatus(EXERCISE_KEY, BillingSeries.RECTIFYING, NOTE_NUMBER_KEY)).isPresent();
        }

        @Test
        @DisplayName("findNoteStatus returns empty for a note that does not exist")
        void findNoteStatusReturnsEmptyForAnUnknownNote() {
            assertThat(gateway.findNoteStatus(EXERCISE_KEY, BillingSeries.MAIN, NOTE_NUMBER_KEY)).isEmpty();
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

    private SalesNoteEntity storedHeader() {
        return headerRepository.findByIdCanAndIdEjealbAndIdNumalb(CHANNEL, EXERCISE, NOTE_NUMBER).orElseThrow();
    }

    private List<SalesNoteLineEntity> storedLines() {
        return lineRepository
                .findByIdentificationCanAndIdentificationEjealbAndIdentificationNumalbOrderByIdentificationNumlinAsc(
                        CHANNEL, EXERCISE, NOTE_NUMBER);
    }
}
