package com.digalco.erp.shared.infrastructure.config;

import com.digalco.erp.shared.application.ports.ExternalPaymentMethodQuery;
import com.digalco.erp.shared.application.ports.ExternalPostalCodeQuery;
import com.digalco.erp.shared.application.usecase.LocatePaymentMethodUseCase;
import com.digalco.erp.shared.application.usecase.LocatePostalCodeUseCase;
import com.digalco.erp.shared.infrastructure.external.wingest.entity.PostalCodesEntity;
import com.digalco.erp.shared.infrastructure.external.wingest.paymentmethods.repository.PaymentMethodsJpaRepository;
import com.digalco.erp.shared.infrastructure.external.wingest.paymentmethods.repository.WingestPaymentMethodQueryAdapter;
import com.digalco.erp.shared.infrastructure.external.wingest.repository.PostalCodesJpaRepository;
import com.digalco.erp.shared.infrastructure.external.wingest.repository.WingestPostCodeQueryAdapter;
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

/**
 * Spring context smoke test for the cross-module use case beans wired by
 * {@link SharedConfiguration}.
 * <p>
 * Verifies the wiring without standing up the full app &mdash; loads only the
 * beans the wiring needs (use case impls + Wingest adapters + Spring Data
 * repos + H2 DataSource from the test profile). The {@code @DataJpaTest}
 * slice boots the embedded H2 + JPA layer; the {@code SharedConfiguration}
 * provides the {@code @Bean}s.
 * <p>
 * <strong>Scope expanded for WT-PML-4</strong>: the change introduced a
 * second {@code @Bean} ({@code locatePaymentMethodUseCase}) whose
 * constructor requires an {@link ExternalPaymentMethodQuery} bean, so the
 * new {@code WingestPaymentMethodQueryAdapter} and its
 * {@code PaymentMethodsJpaRepository} are now imported alongside the
 * existing postal-codes pair. The postal-codes scenarios continue to
 * verify the original wiring; the payment-methods assertions verify the
 * new wiring.
 */
@DataJpaTest
@EntityScan(basePackages = {
        "com.digalco.erp.shared.infrastructure.external.wingest.entity",
        "com.digalco.erp.shared.infrastructure.external.wingest.paymentmethods.entity"
})
@Import({
        SharedConfiguration.class,
        WingestPostCodeQueryAdapter.class,
        WingestPaymentMethodQueryAdapter.class
})
@EnableJpaRepositories(basePackages = {
        "com.digalco.erp.shared.infrastructure.external.wingest.repository",
        "com.digalco.erp.shared.infrastructure.external.wingest.paymentmethods.repository"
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
    private ExternalPostalCodeQuery query;

    @Autowired
    private PostalCodesJpaRepository springData;

    @Autowired
    private LocatePaymentMethodUseCase paymentMethodUseCase;

    @Autowired
    private ExternalPaymentMethodQuery paymentMethodQuery;

    @Autowired
    private PaymentMethodsJpaRepository paymentMethodSpringData;

    @Autowired
    private TestEntityManager em;

    @Test
    @DisplayName("Spring context boots and both cross-module @Beans are wired")
    void beanIsPresent() {
        assertThat(useCase).isNotNull();
        assertThat(query).isNotNull();
        assertThat(springData).isNotNull();
        assertThat(paymentMethodUseCase).isNotNull();
        assertThat(paymentMethodQuery).isNotNull();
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
