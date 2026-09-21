package com.digalco.erp.shared.infrastructure.config;

import com.digalco.erp.shared.application.ports.ExternalPostalCodeQuery;
import com.digalco.erp.shared.application.usecase.LocatePostalCodeUseCase;
import com.digalco.erp.shared.infrastructure.external.wingest.entity.PostalCodesEntity;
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
 * Spring context smoke test for the {@code LocatePostalCodeUseCase} bean
 * wired by {@link SharedConfiguration}.
 * <p>
 * Verifies the wiring without standing up the full app &mdash; loads only the
 * beans the wiring needs (use case impl + Wingest adapter + Spring Data
 * repo + H2 DataSource from the test profile). The {@code @DataJpaTest}
 * slice boots the embedded H2 + JPA layer; the {@code SharedConfiguration}
 * provides the {@code @Bean}.
 */
@DataJpaTest
@EntityScan(basePackages = "com.digalco.erp.shared.infrastructure.external.wingest.entity")
@Import({SharedConfiguration.class, WingestPostCodeQueryAdapter.class})
@EnableJpaRepositories(basePackages = "com.digalco.erp.shared.infrastructure.external.wingest.repository")
@ActiveProfiles("test")
@DisplayName("SharedConfiguration wires LocatePostalCodeUseCase")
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
    private TestEntityManager em;

    @Test
    @DisplayName("Spring context boots and the @Bean for LocatePostalCodeUseCase is wired")
    void beanIsPresent() {
        assertThat(useCase).isNotNull();
        assertThat(query).isNotNull();
        assertThat(springData).isNotNull();
    }

    @Test
    @DisplayName("the bean is the cascade-orchestrating impl, not the port interface itself")
    void beanIsTheImpl() {
        // The use case bean is LocatePostalCodeUseCaseImpl (the orchestrator),
        // not a stub of the interface. The port adapter is a separate bean.
        assertThat(useCase.getClass().getSimpleName())
                .isEqualTo("LocatePostalCodeUseCaseImpl");
    }

    @Test
    @DisplayName("H2 test slice + JPA wired — sanity for the IT scenarios in T-C4a")
    void jpaSliceWorks() {
        assertThat(em).isNotNull();
        PostalCodesEntity entity = new PostalCodesEntity();
        entity.setCodpos("99999");
        entity.setCodpais("ESP");
        em.persistAndFlush(entity);
        assertThat(em.find(PostalCodesEntity.class, "99999")).isNotNull();
    }
}
