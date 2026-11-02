package com.digalco.erp.sales.note.application.usecase;

import com.digalco.erp.customer.application.usecase.LocateCustomerUseCaseImpl;
import com.digalco.erp.customer.infrastructure.erp.wingest.adapter.WingestCustomerGateway;
import com.digalco.erp.customer.infrastructure.erp.wingest.entity.CustomerEntityMother;
import com.digalco.erp.sales.note.application.mapper.SalesNoteDtoMapper;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.mapper.SalesNoteDefaults;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.gateway.WingestSalesNoteGateway;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.repository.WingestSalesNoteJpaRepository;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.repository.WingestSalesNoteLineJpaRepository;
import com.digalco.erp.shared.application.usecase.LocatePaymentMethodUseCaseImpl;
import com.digalco.erp.shared.application.usecase.PostalCodeProjectionResolver;
import com.digalco.erp.shared.infrastructure.erp.wingest.counter.service.WingestCounterService;
import com.digalco.erp.shared.infrastructure.erp.wingest.paymentmethods.entity.PaymentMethodsEntity;
import com.digalco.erp.shared.infrastructure.erp.wingest.paymentmethods.repository.WingestPaymentMethodGateway;
import com.digalco.erp.testsupport.mssql.AbstractMssqlIT;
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
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ActiveProfiles("test")
@EntityScan(basePackages = {
        "com.digalco.erp.sales.note.infrastructure.erp.wingest.entity",
        "com.digalco.erp.shared.infrastructure.erp.wingest.counter.entity",
        "com.digalco.erp.shared.infrastructure.erp.wingest.paymentmethods.entity",
        "com.digalco.erp.customer.infrastructure.erp.wingest.entity"
})
@EnableJpaRepositories(basePackages = {
        "com.digalco.erp.sales.note.infrastructure.erp.wingest.repository",
        "com.digalco.erp.shared.infrastructure.erp.wingest.counter.repository",
        "com.digalco.erp.shared.infrastructure.erp.wingest.paymentmethods.repository",
        "com.digalco.erp.customer.infrastructure.erp.wingest.repository"
})
@Import({
        WingestSalesNoteGateway.class,
        WingestCounterService.class,
        WingestPaymentMethodGateway.class,
        LocatePaymentMethodUseCaseImpl.class,
        WingestCustomerGateway.class,
        LocateCustomerUseCaseImpl.class,
        SalesNoteDtoMapper.class,
        SyncSalesNoteUseCase.class
})
@DisplayName("SyncSalesNoteUseCase (the customer and payment method existence rules against SQL Server)")
class SyncSalesNoteUseCaseIT extends AbstractMssqlIT {

    private static final int CANONICAL_CUSTOMER_CODE = CustomerEntityMother.CANONICAL_CUSTOMER_CODE;

    private static final int UNKNOWN_CUSTOMER_CODE = 999999;

    private static final String UNKNOWN_PAYMENT_METHOD_NAME = "Cash on delivery";

    private static final String SEEDED_PAYMENT_METHOD_CODE = "00";

    // The payment method the canonical customer carries in Wingest ('G0').
    private static final String CANONICAL_CUSTOMER_PAYMENT_METHOD_CODE = "G0";

    @Autowired
    private SyncSalesNoteUseCase useCase;

    @Autowired
    private WingestSalesNoteJpaRepository headerRepository;

    @Autowired
    private WingestSalesNoteLineJpaRepository lineRepository;

    @Autowired
    private TestEntityManager em;

    @MockitoBean
    private PostalCodeProjectionResolver postalCodeProjectionResolver;

    @BeforeEach
    void seedTheCanonicalCustomerAndThePaymentMethodCatalogue() {
        em.persistAndFlush(CustomerEntityMother.theCanonicalCustomer().build());

        PaymentMethodsEntity forpag = new PaymentMethodsEntity();
        forpag.setForpag(SEEDED_PAYMENT_METHOD_CODE);
        forpag.setDes(SalesNoteDtoMother.PAYMENT_METHOD_NAME);
        forpag.setRecimp(false);
        em.persistAndFlush(forpag);

        // The payment method of the canonical customer belongs to the catalogue
        // too, so the seeded customer never points to a missing master.
        PaymentMethodsEntity canonicalForpag = new PaymentMethodsEntity();
        canonicalForpag.setForpag(CANONICAL_CUSTOMER_PAYMENT_METHOD_CODE);
        canonicalForpag.setDes("Recibo a la Vista");
        canonicalForpag.setRecimp(true);
        em.persistAndFlush(canonicalForpag);

        em.clear();
    }

    @Test
    @DisplayName("a note of the canonical customer is persisted in the header table and in the line table")
    void executePersistsTheNoteWhenTheCustomerExists() {
        useCase.execute(SalesNoteDtoMother.aNoteDtoWithOneLine(CANONICAL_CUSTOMER_CODE));

        em.flush();
        em.clear();

        var stored = headerRepository.findByIdCanAndIdEjealbAndIdNumalb(
                SalesNoteDefaults.CHANNEL, SalesNoteDtoMother.EXERCISE, SalesNoteDtoMother.NUMBER);
        assertThat(stored).isPresent();
        assertThat(stored.orElseThrow().getIdentification().getCodcli())
                .as("the note points to the canonical customer")
                .isEqualTo(CANONICAL_CUSTOMER_CODE);

        var lines = lineRepository
                .findByIdentificationCanAndIdentificationEjealbAndIdentificationNumalbOrderByIdentificationNumlinAsc(
                        SalesNoteDefaults.CHANNEL, SalesNoteDtoMother.EXERCISE, SalesNoteDtoMother.NUMBER);
        assertThat(lines)
                .as("the line of the note is persisted in the line table")
                .hasSize(1);
        assertThat(lines.get(0).getHeaderData().getCodcli())
                .as("the line carries the code of the canonical customer")
                .isEqualTo(CANONICAL_CUSTOMER_CODE);
    }

    @Test
    @DisplayName("a note whose customer does not exist aborts the sync and leaves no row behind")
    void executeAbortsAndPersistsNothingWhenTheCustomerDoesNotExist() {
        assertThatThrownBy(() -> useCase.execute(
                SalesNoteDtoMother.aNoteDtoWithOneLine(UNKNOWN_CUSTOMER_CODE)))
                .isInstanceOf(SalesNoteCustomerNotFoundException.class);

        em.flush();
        em.clear();

        assertThat(headerRepository.findByIdCanAndIdEjealbAndIdNumalb(
                SalesNoteDefaults.CHANNEL, SalesNoteDtoMother.EXERCISE, SalesNoteDtoMother.NUMBER))
                .isEmpty();
        assertThat(countHeaders())
                .as("no orphan note is left in the header table")
                .isZero();
        assertThat(countLines())
                .as("no orphan line is left in the line table")
                .isZero();
    }

    @Test
    @DisplayName("a note whose payment method exists is persisted with the code of the catalogue")
    void executePersistsTheNoteWithTheCatalogueCodeWhenThePaymentMethodExists() {
        useCase.execute(SalesNoteDtoMother.aNoteDto(CANONICAL_CUSTOMER_CODE));

        em.flush();
        em.clear();

        var stored = headerRepository.findByIdCanAndIdEjealbAndIdNumalb(
                SalesNoteDefaults.CHANNEL, SalesNoteDtoMother.EXERCISE, SalesNoteDtoMother.NUMBER);
        assertThat(stored).isPresent();
        assertThat(stored.orElseThrow().getCommercialConditions().getForpag())
                .as("the payment method of the catalogue is the code of the row")
                .isEqualTo(SEEDED_PAYMENT_METHOD_CODE);
    }

    @Test
    @DisplayName("a note whose payment method does not exist aborts the sync and writes no header nor line")
    void executeAbortsAndPersistsNothingWhenThePaymentMethodDoesNotExist() {
        assertThatThrownBy(() -> useCase.execute(
                SalesNoteDtoMother.aNoteDtoWithPaymentMethod(CANONICAL_CUSTOMER_CODE, UNKNOWN_PAYMENT_METHOD_NAME)))
                .isInstanceOf(SalesNotePaymentMethodNotFoundException.class);

        em.flush();
        em.clear();

        assertThat(countHeaders())
                .as("no note is left in the header table")
                .isZero();
        assertThat(countLines())
                .as("no line is left in the line table")
                .isZero();
    }

    private long countHeaders() {
        return headerRepository.count();
    }

    private long countLines() {
        return lineRepository.count();
    }
}
