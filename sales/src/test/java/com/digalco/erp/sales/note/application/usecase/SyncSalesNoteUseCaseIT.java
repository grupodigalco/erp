package com.digalco.erp.sales.note.application.usecase;

import com.digalco.erp.customer.application.usecase.LocateCustomerUseCaseImpl;
import com.digalco.erp.customer.infrastructure.erp.wingest.adapter.WingestCustomerGateway;
import com.digalco.erp.customer.infrastructure.erp.wingest.entity.CustomerEntityMother;
import com.digalco.erp.sales.note.application.mapper.SalesNoteDtoMapper;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.mapper.SalesNoteDefaults;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.gateway.WingestSalesNoteGateway;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.repository.WingestSalesNoteJpaRepository;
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
        WingestCustomerGateway.class,
        LocateCustomerUseCaseImpl.class,
        SalesNoteDtoMapper.class,
        SyncSalesNoteUseCase.class
})
@DisplayName("SyncSalesNoteUseCase (the customer existence rule against SQL Server)")
class SyncSalesNoteUseCaseIT extends AbstractMssqlIT {

    private static final int EXISTING_CUSTOMER_CODE = 42;

    private static final int UNKNOWN_CUSTOMER_CODE = 987654;

    @Autowired
    private SyncSalesNoteUseCase useCase;

    @Autowired
    private WingestSalesNoteJpaRepository headerRepository;

    @Autowired
    private TestEntityManager em;

    @MockitoBean
    private PostalCodeProjectionResolver postalCodeProjectionResolver;

    @BeforeEach
    void seedPaymentMethodCatalogue() {
        PaymentMethodsEntity forpag = new PaymentMethodsEntity();
        forpag.setForpag("00");
        forpag.setDes(SalesNoteDtoMother.PAYMENT_METHOD_NAME);
        forpag.setRecimp(false);
        em.persistAndFlush(forpag);
        em.clear();
    }

    @Test
    @DisplayName("a note whose customer exists is persisted in the header table")
    void executePersistsTheNoteWhenTheCustomerExists() {
        em.persistAndFlush(CustomerEntityMother.aValidCustomer()
                .withCodcli(EXISTING_CUSTOMER_CODE)
                .build());
        em.clear();

        useCase.execute(SalesNoteDtoMother.aNoteDto(EXISTING_CUSTOMER_CODE));

        em.flush();
        em.clear();

        assertThat(headerRepository.findByIdCanAndIdEjealbAndIdNumalb(
                SalesNoteDefaults.CHANNEL, SalesNoteDtoMother.EXERCISE, SalesNoteDtoMother.NUMBER))
                .isPresent();
    }

    @Test
    @DisplayName("a note whose customer does not exist aborts the sync and leaves no row behind")
    void executeAbortsAndPersistsNothingWhenTheCustomerDoesNotExist() {
        em.persistAndFlush(CustomerEntityMother.aValidCustomer()
                .withCodcli(EXISTING_CUSTOMER_CODE)
                .build());
        em.clear();

        assertThatThrownBy(() -> useCase.execute(SalesNoteDtoMother.aNoteDto(UNKNOWN_CUSTOMER_CODE)))
                .isInstanceOf(SalesNoteCustomerNotFoundException.class);

        em.flush();
        em.clear();

        assertThat(headerRepository.findByIdCanAndIdEjealbAndIdNumalb(
                SalesNoteDefaults.CHANNEL, SalesNoteDtoMother.EXERCISE, SalesNoteDtoMother.NUMBER))
                .isEmpty();
        assertThat(countHeaders())
                .as("no orphan note is left in the header table")
                .isZero();
    }

    private long countHeaders() {
        return headerRepository.count();
    }
}
