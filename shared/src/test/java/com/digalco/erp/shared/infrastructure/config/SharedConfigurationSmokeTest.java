package com.digalco.erp.shared.infrastructure.config;

import com.digalco.erp.shared.application.ports.ErpPaymentMethodGateway;
import com.digalco.erp.shared.application.ports.ErpPostalCodeGateway;
import com.digalco.erp.shared.application.usecase.LocatePaymentMethodUseCase;
import com.digalco.erp.shared.application.usecase.LocatePostalCodeUseCase;
import com.digalco.erp.shared.infrastructure.erp.wingest.paymentmethods.repository.PaymentMethodsJpaRepository;
import com.digalco.erp.shared.infrastructure.erp.wingest.paymentmethods.repository.WingestPaymentMethodGateway;
import com.digalco.erp.shared.infrastructure.erp.wingest.postalcodes.config.WingestPostalCodeLookupConfiguration;
import com.digalco.erp.shared.infrastructure.erp.wingest.postalcodes.entity.PostalCodesEntity;
import com.digalco.erp.shared.infrastructure.erp.wingest.postalcodes.repository.PostalCodesJpaRepository;
import com.digalco.erp.shared.infrastructure.erp.wingest.postalcodes.repository.WingestPostalCodeGateway;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.boot.persistence.autoconfigure.EntityScan;
import org.springframework.context.annotation.Import;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.test.context.ActiveProfiles;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
@EntityScan(basePackages = {
        "com.digalco.erp.shared.infrastructure.erp.wingest.postalcodes.entity",
        "com.digalco.erp.shared.infrastructure.erp.wingest.paymentmethods.entity"
})
@Import({
        SharedConfiguration.class,
        WingestPostalCodeLookupConfiguration.class,
        WingestPostalCodeGateway.class,
        WingestPaymentMethodGateway.class
})
@EnableJpaRepositories(basePackages = {
        "com.digalco.erp.shared.infrastructure.erp.wingest.postalcodes.repository",
        "com.digalco.erp.shared.infrastructure.erp.wingest.paymentmethods.repository"
})
@ActiveProfiles("test")
@DisplayName("SharedConfiguration wires cross-module use cases")
class SharedConfigurationSmokeTest {

    @SpringBootConfiguration
    @EnableAutoConfiguration
    static class TestConfig {
    }

    @Autowired
    private LocatePostalCodeUseCase useCase;

    @Autowired
    private ErpPostalCodeGateway postalCodeGateway;

    @Autowired
    private PostalCodesJpaRepository springData;

    @Autowired
    private LocatePaymentMethodUseCase paymentMethodUseCase;

    @Autowired
    private ErpPaymentMethodGateway paymentMethodGateway;

    @Autowired
    private PaymentMethodsJpaRepository paymentMethodSpringData;

    @Autowired
    private TestEntityManager em;

    @Test
    @DisplayName("Spring context boots and both cross-module @Beans are wired")
    void beanIsPresent() {
        assertThat(useCase).isNotNull();
        assertThat(postalCodeGateway).isNotNull();
        assertThat(springData).isNotNull();
        assertThat(paymentMethodUseCase).isNotNull();
        assertThat(paymentMethodGateway).isNotNull();
        assertThat(paymentMethodSpringData).isNotNull();
    }

    @Test
    @DisplayName("the postal-codes bean is the cascade-orchestrating impl")
    void beanIsTheImpl() {
        // The use case bean is LocatePostalCodeUseCaseImpl (the orchestrator),
        // not a stub of the interface. The port adapter is a separate bean.
        assertThat(useCase.getClass().getSimpleName())
                .isEqualTo("LocatePostalCodeUseCaseImpl");
        // The payment-methods use case bean is the single-step orchestrator.
        assertThat(paymentMethodUseCase.getClass().getSimpleName())
                .isEqualTo("LocatePaymentMethodUseCaseImpl");
    }

    @Test
    @DisplayName("H2 test slice + JPA wired — sanity for the IT scenarios in T-C4a")
    void jpaSliceWorks() {
        assertThat(em).isNotNull();
        PostalCodesEntity entity = new PostalCodesEntity();
        entity.setCodpos("99999");
        entity.setCodpais("ES");
        em.persistAndFlush(entity);
        assertThat(em.find(PostalCodesEntity.class, "99999")).isNotNull();
    }
}
