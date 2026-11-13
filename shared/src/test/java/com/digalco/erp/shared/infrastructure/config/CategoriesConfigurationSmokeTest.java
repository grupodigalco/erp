package com.digalco.erp.shared.infrastructure.config;

import com.digalco.erp.shared.application.ports.ErpCategoryGateway;
import com.digalco.erp.shared.application.usecase.CategoryCodeResolver;
import com.digalco.erp.shared.infrastructure.erp.wingest.categories.entity.FamilyEntity;
import com.digalco.erp.shared.infrastructure.erp.wingest.categories.repository.FamilyJpaRepository;
import com.digalco.erp.shared.infrastructure.erp.wingest.categories.repository.WingestCategoryGateway;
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
        "com.digalco.erp.shared.infrastructure.erp.wingest.categories.entity"
})
@Import({
        CategoriesConfiguration.class,
        WingestCategoryGateway.class
})
@EnableJpaRepositories(basePackages = {
        "com.digalco.erp.shared.infrastructure.erp.wingest.categories.repository"
})
@ActiveProfiles("test")
@DisplayName("CategoriesConfiguration wires the category-code resolver")
class CategoriesConfigurationSmokeTest {

    @SpringBootConfiguration
    @EnableAutoConfiguration
    static class TestConfig {
    }

    @Autowired
    private CategoryCodeResolver categoryCodeResolver;

    @Autowired
    private ErpCategoryGateway categoryGateway;

    @Autowired
    private FamilyJpaRepository categorySpringData;

    @Autowired
    private TestEntityManager em;

    @Test
    @DisplayName("the resolver and the categories adapter are wired")
    void beansArePresent() {
        assertThat(categoryCodeResolver).isNotNull();
        assertThat(categoryGateway).isNotNull();
        assertThat(categorySpringData).isNotNull();
    }

    @Test
    @DisplayName("the resolver returns the matched category code and falls back to '00001'")
    void resolverResolvesAndFallsBack() {
        FamilyEntity toolsFamily = new FamilyEntity();
        toolsFamily.setCodfam("00007");
        toolsFamily.setDes("Herramientas");
        toolsFamily.setDesadi("HERRAMIENTAS electricas");
        em.persistAndFlush(toolsFamily);
        em.clear();

        assertThat(categoryCodeResolver.resolve("HERRAMIENTAS").value()).isEqualTo("00007");
        assertThat(categoryCodeResolver.resolve("CATEGORIA SIN FAMILIA").value()).isEqualTo("00001");
        assertThat(categoryCodeResolver.resolve("").value()).isEqualTo("00001");
    }
}
