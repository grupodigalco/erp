package com.digalco.erp.shared.infrastructure.config;

import com.digalco.erp.shared.application.ports.ErpFamilyGateway;
import com.digalco.erp.shared.application.usecase.FamilyCodeResolver;
import com.digalco.erp.shared.infrastructure.erp.wingest.families.entity.FamilyEntity;
import com.digalco.erp.shared.infrastructure.erp.wingest.families.repository.FamilyJpaRepository;
import com.digalco.erp.shared.infrastructure.erp.wingest.families.repository.WingestFamilyGateway;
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
        "com.digalco.erp.shared.infrastructure.erp.wingest.families.entity"
})
@Import({
        FamiliesConfiguration.class,
        WingestFamilyGateway.class
})
@EnableJpaRepositories(basePackages = {
        "com.digalco.erp.shared.infrastructure.erp.wingest.families.repository"
})
@ActiveProfiles("test")
@DisplayName("FamiliesConfiguration wires the family-code resolver")
class FamiliesConfigurationSmokeTest {

    @SpringBootConfiguration
    @EnableAutoConfiguration
    static class TestConfig {
    }

    @Autowired
    private FamilyCodeResolver familyCodeResolver;

    @Autowired
    private ErpFamilyGateway familyGateway;

    @Autowired
    private FamilyJpaRepository familySpringData;

    @Autowired
    private TestEntityManager em;

    @Test
    @DisplayName("the resolver and the families adapter are wired")
    void beansArePresent() {
        assertThat(familyCodeResolver).isNotNull();
        assertThat(familyGateway).isNotNull();
        assertThat(familySpringData).isNotNull();
    }

    @Test
    @DisplayName("the resolver returns the matched family code and falls back to '00001'")
    void resolverResolvesAndFallsBack() {
        FamilyEntity herramientas = new FamilyEntity();
        herramientas.setCodfam("00007");
        herramientas.setDes("Herramientas");
        herramientas.setDesadi("HERRAMIENTAS electricas");
        em.persistAndFlush(herramientas);
        em.clear();

        assertThat(familyCodeResolver.resolve("HERRAMIENTAS")).isEqualTo("00007");
        assertThat(familyCodeResolver.resolve("CATEGORIA SIN FAMILIA")).isEqualTo("00001");
        assertThat(familyCodeResolver.resolve("")).isEqualTo("00001");
    }
}
