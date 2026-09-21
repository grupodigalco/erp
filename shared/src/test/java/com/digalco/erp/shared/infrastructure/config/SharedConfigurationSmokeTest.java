package com.digalco.erp.shared.infrastructure.config;

import com.digalco.erp.shared.application.ports.PoblacionRepository;
import com.digalco.erp.shared.application.usecase.BuscarPoblacionUseCase;
import com.digalco.erp.shared.infrastructure.external.wingest.entity.PoblacionEntity;
import com.digalco.erp.shared.infrastructure.external.wingest.repository.PoblacionJpaRepository;
import com.digalco.erp.shared.infrastructure.external.wingest.repository.PoblacionWingestAdapter;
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
 * Spring context smoke test for the {@code BuscarPoblacionUseCase} bean
 * wired by {@link SharedConfiguration}.
 * <p>
 * Verifies the wiring without standing up the full app — loads only the
 * beans the wiring needs (use case impl + Wingest adapter + Spring Data
 * repo + H2 DataSource from the test profile). The {@code @DataJpaTest}
 * slice boots the embedded H2 + JPA layer; the {@code SharedConfiguration}
 * provides the {@code @Bean}.
 */
@DataJpaTest
@EntityScan(basePackages = "com.digalco.erp.shared.infrastructure.external.wingest.entity")
@Import({SharedConfiguration.class, PoblacionWingestAdapter.class})
@EnableJpaRepositories(basePackages = "com.digalco.erp.shared.infrastructure.external.wingest.repository")
@ActiveProfiles("test")
@DisplayName("SharedConfiguration wires BuscarPoblacionUseCase")
class SharedConfigurationSmokeTest {

    @SpringBootConfiguration
    @EnableAutoConfiguration
    static class TestConfig {
    }

    @Autowired
    private BuscarPoblacionUseCase useCase;

    @Autowired
    private PoblacionRepository repo;

    @Autowired
    private PoblacionJpaRepository springData;

    @Autowired
    private TestEntityManager em;

    @Test
    @DisplayName("Spring context boots and the @Bean for BuscarPoblacionUseCase is wired")
    void beanIsPresent() {
        assertThat(useCase).isNotNull();
        assertThat(repo).isNotNull();
        assertThat(springData).isNotNull();
    }

    @Test
    @DisplayName("the bean is the cascade-orchestrating impl, not the port interface itself")
    void beanIsTheImpl() {
        // The use case bean is BuscarPoblacionUseCaseImpl (the orchestrator),
        // not a stub of the interface. The port adapter is a separate bean.
        assertThat(useCase.getClass().getSimpleName())
                .isEqualTo("BuscarPoblacionUseCaseImpl");
    }

    @Test
    @DisplayName("H2 test slice + JPA wired — sanity for the IT scenarios in T-C4a")
    void jpaSliceWorks() {
        assertThat(em).isNotNull();
        PoblacionEntity entity = new PoblacionEntity();
        entity.setCodpos("99999");
        entity.setCodpais("ESP");
        em.persistAndFlush(entity);
        assertThat(em.find(PoblacionEntity.class, "99999")).isNotNull();
    }
}
