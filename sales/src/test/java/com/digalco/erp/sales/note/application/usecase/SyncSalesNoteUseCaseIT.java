package com.digalco.erp.sales.note.application.usecase;

import com.digalco.erp.catalog.application.usecase.ProductLocator;
import com.digalco.erp.catalog.infrastructure.erp.wingest.gateway.WingestProductReferenceGateway;
import com.digalco.erp.catalog.infrastructure.erp.wingest.testutil.ProductEntityMother;
import com.digalco.erp.customer.application.usecase.CustomerLocator;
import com.digalco.erp.customer.infrastructure.erp.wingest.adapter.WingestCustomerGateway;
import com.digalco.erp.customer.infrastructure.erp.wingest.entity.CustomerEntityMother;
import com.digalco.erp.sales.note.application.dto.SalesNoteDto;
import com.digalco.erp.sales.note.application.mapper.SalesNoteDtoMapper;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.mapper.SalesNoteDefaults;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.gateway.WingestSalesNoteGateway;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.repository.WingestSalesNoteJpaRepository;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.repository.WingestSalesNoteLineJpaRepository;
import com.digalco.erp.shared.application.strategy.PostalCodeLookupStrategyFactory;
import com.digalco.erp.shared.application.usecase.PaymentMethodLocator;
import com.digalco.erp.shared.application.usecase.PostalCodeLocator;
import com.digalco.erp.shared.application.usecase.PostalCodeProjectionResolver;
import com.digalco.erp.shared.infrastructure.erp.wingest.counter.service.WingestCounterService;
import com.digalco.erp.shared.infrastructure.erp.wingest.paymentmethods.entity.PaymentMethodsEntity;
import com.digalco.erp.shared.infrastructure.erp.wingest.paymentmethods.repository.WingestPaymentMethodGateway;
import com.digalco.erp.shared.infrastructure.erp.wingest.postalcodes.entity.PostalCodesEntity;
import com.digalco.erp.shared.infrastructure.erp.wingest.postalcodes.repository.WingestPostalCodeGateway;
import com.digalco.erp.shared.infrastructure.erp.wingest.postalcodes.strategy.OtherCountryPostalCodeLookupStrategy;
import com.digalco.erp.shared.infrastructure.erp.wingest.postalcodes.strategy.PortugalPostalCodeLookupStrategy;
import com.digalco.erp.shared.infrastructure.erp.wingest.postalcodes.strategy.SpainPostalCodeLookupStrategy;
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
        "com.digalco.erp.shared.infrastructure.erp.wingest.postalcodes.entity",
        "com.digalco.erp.customer.infrastructure.erp.wingest.entity",
        "com.digalco.erp.catalog.infrastructure.erp.wingest.entity"
})
@EnableJpaRepositories(basePackages = {
        "com.digalco.erp.sales.note.infrastructure.erp.wingest.repository",
        "com.digalco.erp.shared.infrastructure.erp.wingest.counter.repository",
        "com.digalco.erp.shared.infrastructure.erp.wingest.paymentmethods.repository",
        "com.digalco.erp.shared.infrastructure.erp.wingest.postalcodes.repository",
        "com.digalco.erp.customer.infrastructure.erp.wingest.repository",
        "com.digalco.erp.catalog.infrastructure.erp.wingest.repository"
})
@Import({
        WingestSalesNoteGateway.class,
        WingestCounterService.class,
        WingestPaymentMethodGateway.class,
        PaymentMethodLocator.class,
        WingestCustomerGateway.class,
        CustomerLocator.class,
        WingestProductReferenceGateway.class,
        ProductLocator.class,
        SalesNoteDtoMapper.class,
        SalesNotePaymentMethodResolver.class,
        WingestPostalCodeGateway.class,
        PostalCodeLookupStrategyFactory.class,
        SpainPostalCodeLookupStrategy.class,
        PortugalPostalCodeLookupStrategy.class,
        OtherCountryPostalCodeLookupStrategy.class,
        PostalCodeLocator.class,
        SalesNotePostalCodeResolver.class,
        SyncSalesNoteUseCase.class
})
@DisplayName("SyncSalesNoteUseCase (the customer, payment method, postal code and product existence rules against SQL Server)")
class SyncSalesNoteUseCaseIT extends AbstractMssqlIT {

    private static final int CANONICAL_CUSTOMER_CODE = CustomerEntityMother.CANONICAL_CUSTOMER_CODE;

    // Wingest stores the fiscal year in a two digit column, so the persisted rows carry the two
    // digit form of the exercise Datom sent (ADR-037).
    private static final int STORED_EXERCISE = 26;

    private static final int UNKNOWN_CUSTOMER_CODE = 999999;

    private static final String UNKNOWN_PAYMENT_METHOD_NAME = "Cash on delivery";

    private static final String SEEDED_PAYMENT_METHOD_CODE = "00";

    private static final String UNKNOWN_PRODUCT_SKU = "INEXISTENTE_999";

    // The canonical postal code of the catalogue: Datom sends a prefix of it, so the persisted
    // column proves that the canonical form is the one of the ERP Externo.
    private static final String CANONICAL_POSTAL_CODE = "15010";

    private static final String UNKNOWN_POSTAL_CODE = "99999";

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

        em.persistAndFlush(ProductEntityMother.theCanonicalProduct());
        em.persistAndFlush(ProductEntityMother.theReconditionedComputer());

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

        // The postal code catalogue of Spain: the row that the delivery postal code resolves to.
        PostalCodesEntity poblacio = new PostalCodesEntity();
        poblacio.setCodpos(CANONICAL_POSTAL_CODE);
        poblacio.setPob("A Coruña");
        poblacio.setProv("A Coruña");
        poblacio.setCountry("España");
        poblacio.setCodpais(SalesNoteDtoMother.SHIPPING_COUNTRY_CODE);
        em.persistAndFlush(poblacio);

        em.clear();
    }

    @Test
    @DisplayName("a note of the canonical customer is persisted in the header table and in the line table")
    void executePersistsTheNoteWhenTheCustomerExists() {
        useCase.execute(SalesNoteDtoMother.aNoteDtoWithOneLine(CANONICAL_CUSTOMER_CODE));

        em.flush();
        em.clear();

        var stored = headerRepository.findByIdCanAndIdEjealbAndIdNumalb(
                SalesNoteDefaults.CHANNEL, STORED_EXERCISE, SalesNoteDtoMother.NUMBER);
        assertThat(stored).isPresent();
        assertThat(stored.orElseThrow().getIdentification().getCodcli())
                .as("the note points to the canonical customer")
                .isEqualTo(CANONICAL_CUSTOMER_CODE);

        var lines = lineRepository
                .findByIdentificationCanAndIdentificationEjealbAndIdentificationNumalbOrderByIdentificationNumlinAsc(
                        SalesNoteDefaults.CHANNEL, STORED_EXERCISE, SalesNoteDtoMother.NUMBER);
        assertThat(lines)
                .as("the line of the note is persisted in the line table")
                .hasSize(1);
        assertThat(lines.get(0).getHeaderData().getCodcli())
                .as("the line carries the code of the canonical customer")
                .isEqualTo(CANONICAL_CUSTOMER_CODE);
    }

    @Test
    @DisplayName("the sync returns the note rehydrated from the persisted rows")
    void executeReturnsTheNoteRehydratedFromThePersistedRows() {
        SalesNoteDto result = useCase.execute(
                SalesNoteDtoMother.aNoteDtoWithOneLineAndVatRates(CANONICAL_CUSTOMER_CODE));

        assertThat(result.exercise()).isEqualTo(STORED_EXERCISE);
        assertThat(result.series()).isEqualTo(SalesNoteDtoMother.SERIES);
        assertThat(result.number()).isEqualTo(SalesNoteDtoMother.NUMBER);
        assertThat(result.customer().code()).isEqualTo(CANONICAL_CUSTOMER_CODE);
        assertThat(result.totals().total()).isEqualByComparingTo("121.00");
        assertThat(result.totals().taxableBase()).isEqualByComparingTo("100.00");
        assertThat(result.totals().taxAmount()).isEqualByComparingTo("21.00");
        assertThat(result.taxConfiguration().vatRegime()).isEqualTo("R1");
        assertThat(result.taxConfiguration().vatRates())
                .as("the VAT rate of the category survives the round trip")
                .hasSize(1);
        assertThat(result.taxConfiguration().vatRates().get(0).vatType()).isEqualTo("STANDARD");
        assertThat(result.taxConfiguration().vatRates().get(0).rate()).isEqualByComparingTo("21.00");
        assertThat(result.lines()).hasSize(1);
        assertThat(result.lines().get(0).sku()).isEqualTo(ProductEntityMother.CANONICAL_SKU);
        assertThat(result.lines().get(0).quantity()).isEqualByComparingTo("1.000");
        assertThat(result.lines().get(0).pricing().unitPrice()).isEqualByComparingTo("100.00");
        assertThat(result.lines().get(0).taxInfo().vatType()).isEqualTo("STANDARD");
        assertThat(result.lines().get(0).taxInfo().vatRate()).isEqualByComparingTo("21.00");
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
                SalesNoteDefaults.CHANNEL, STORED_EXERCISE, SalesNoteDtoMother.NUMBER))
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
                SalesNoteDefaults.CHANNEL, STORED_EXERCISE, SalesNoteDtoMother.NUMBER);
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

    @Test
    @DisplayName("a note whose line carries the canonical article is persisted with that article in the line table")
    void executePersistsTheNoteWithTheCanonicalArticleWhenTheProductExists() {
        useCase.execute(SalesNoteDtoMother.aNoteDtoWithOneLine(CANONICAL_CUSTOMER_CODE));

        em.flush();
        em.clear();

        assertThat(headerRepository.findByIdCanAndIdEjealbAndIdNumalb(
                SalesNoteDefaults.CHANNEL, STORED_EXERCISE, SalesNoteDtoMother.NUMBER))
                .as("the header of the note is persisted")
                .isPresent();

        var lines = lineRepository
                .findByIdentificationCanAndIdentificationEjealbAndIdentificationNumalbOrderByIdentificationNumlinAsc(
                        SalesNoteDefaults.CHANNEL, STORED_EXERCISE, SalesNoteDtoMother.NUMBER);
        assertThat(lines)
                .as("the line of the note is persisted in the line table")
                .hasSize(1);
        assertThat(lines.get(0).getItem().getCodart())
                .as("the line points to the canonical article")
                .isEqualTo(ProductEntityMother.CANONICAL_SKU);
    }

    @Test
    @DisplayName("a note whose line carries the reconditioned computer article is persisted with that article")
    void executePersistsTheNoteWithTheReconditionedComputerWhenTheProductExists() {
        useCase.execute(SalesNoteDtoMother.aNoteDtoWithSku(
                CANONICAL_CUSTOMER_CODE, ProductEntityMother.RECONDITIONED_COMPUTER_SKU));

        em.flush();
        em.clear();

        assertThat(headerRepository.findByIdCanAndIdEjealbAndIdNumalb(
                SalesNoteDefaults.CHANNEL, STORED_EXERCISE, SalesNoteDtoMother.NUMBER))
                .as("the header of the note is persisted")
                .isPresent();

        var lines = lineRepository
                .findByIdentificationCanAndIdentificationEjealbAndIdentificationNumalbOrderByIdentificationNumlinAsc(
                        SalesNoteDefaults.CHANNEL, STORED_EXERCISE, SalesNoteDtoMother.NUMBER);
        assertThat(lines)
                .as("the line of the note is persisted in the line table")
                .hasSize(1);
        assertThat(lines.get(0).getItem().getCodart())
                .as("the line points to the reconditioned computer article")
                .isEqualTo(ProductEntityMother.RECONDITIONED_COMPUTER_SKU);
    }

    @Test
    @DisplayName("a note whose line carries an unknown article aborts the sync and writes no header nor line")
    void executeAbortsAndPersistsNothingWhenTheProductDoesNotExist() {
        assertThatThrownBy(() -> useCase.execute(
                SalesNoteDtoMother.aNoteDtoWithSku(CANONICAL_CUSTOMER_CODE, UNKNOWN_PRODUCT_SKU)))
                .isInstanceOf(SalesNoteProductNotFoundException.class);

        em.flush();
        em.clear();

        assertThat(countHeaders())
                .as("no note is left in the header table")
                .isZero();
        assertThat(countLines())
                .as("no line is left in the line table")
                .isZero();
    }

    @Test
    @DisplayName("a note whose delivery postal code exists is persisted with the canonical code of the catalogue")
    void executePersistsTheCanonicalPostalCodeWhenTheShippingPostalCodeExists() {
        useCase.execute(SalesNoteDtoMother.aNoteDtoWithShippingAddress(
                CANONICAL_CUSTOMER_CODE, SalesNoteDtoMother.SHIPPING_POSTAL_CODE));

        em.flush();
        em.clear();

        var stored = headerRepository.findByIdCanAndIdEjealbAndIdNumalb(
                SalesNoteDefaults.CHANNEL, STORED_EXERCISE, SalesNoteDtoMother.NUMBER);
        assertThat(stored).isPresent();
        assertThat(stored.orElseThrow().getShipping().getCodposenv())
                .as("the persisted postal code is the canonical one of the ERP Externo")
                .isEqualTo(CANONICAL_POSTAL_CODE);
    }

    @Test
    @DisplayName("a note whose delivery postal code does not exist aborts the sync and writes no header nor line")
    void executeAbortsAndPersistsNothingWhenTheShippingPostalCodeDoesNotExist() {
        assertThatThrownBy(() -> useCase.execute(
                SalesNoteDtoMother.aNoteDtoWithShippingAddress(CANONICAL_CUSTOMER_CODE, UNKNOWN_POSTAL_CODE)))
                .isInstanceOf(SalesNotePostalCodeNotFoundException.class);

        em.flush();
        em.clear();

        assertThat(countHeaders())
                .as("no note is left in the header table")
                .isZero();
        assertThat(countLines())
                .as("no line is left in the line table")
                .isZero();
    }

    @Test
    @DisplayName("a note without shipping details is persisted with the empty default of the postal code column")
    void executePersistsTheEmptyPostalCodeWhenTheNoteHasNoShippingDetails() {
        useCase.execute(SalesNoteDtoMother.aNoteDto(CANONICAL_CUSTOMER_CODE));

        em.flush();
        em.clear();

        var stored = headerRepository.findByIdCanAndIdEjealbAndIdNumalb(
                SalesNoteDefaults.CHANNEL, STORED_EXERCISE, SalesNoteDtoMother.NUMBER);
        assertThat(stored).isPresent();
        assertThat(stored.orElseThrow().getShipping().getCodposenv())
                .as("a note without shipping details carries the empty default")
                .isEmpty();
    }

    private long countHeaders() {
        return headerRepository.count();
    }

    private long countLines() {
        return lineRepository.count();
    }
}
