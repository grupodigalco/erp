package com.digalco.erp.shared.infrastructure.erp.wingest.categories.repository;

import com.digalco.erp.shared.application.projection.CategoryProjection;
import com.digalco.erp.shared.application.usecase.CategoryCodeResolver;
import com.digalco.erp.shared.infrastructure.config.CategoriesConfiguration;
import com.digalco.erp.shared.infrastructure.erp.wingest.SharedJpaTestConfiguration;
import com.digalco.erp.testsupport.mssql.AbstractMssqlIT;
import com.digalco.erp.testsupport.mssql.MssqlSeedScripts;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.persistence.autoconfigure.EntityScan;
import org.springframework.context.annotation.Import;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.test.context.ActiveProfiles;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ActiveProfiles("test")
@EntityScan(basePackages = "com.digalco.erp.shared.infrastructure.erp.wingest.categories.entity")
@EnableJpaRepositories(basePackages = "com.digalco.erp.shared.infrastructure.erp.wingest.categories.repository")
@Import({SharedJpaTestConfiguration.class, WingestCategoryGateway.class, CategoriesConfiguration.class})
@DisplayName("WingestCategoryGateway (category resolution against the real familia rows)")
class WingestCategoryGatewayIT extends AbstractMssqlIT {

    @Autowired
    private WingestCategoryGateway gateway;

    @Autowired
    private CategoryCodeResolver resolver;

    @BeforeEach
    void seedFamilies() {
        MssqlSeedScripts.seedWingestFamilies();
    }

    @Test
    @DisplayName("findByCategoryText('Portátil') → the family code 89170")
    void findByCategoryTextResolvesTheLaptopFamily() {
        CategoryProjection hit = gateway.findByCategoryText("Portátil").orElseThrow();

        assertThat(hit.code().value()).isEqualTo("89170");
        assertThat(hit.description()).isEqualTo("Portátil");
    }

    @Test
    @DisplayName("findByCategoryText('Impresora') → the family code 89130")
    void findByCategoryTextResolvesThePrinterFamily() {
        CategoryProjection hit = gateway.findByCategoryText("Impresora").orElseThrow();

        assertThat(hit.code().value()).isEqualTo("89130");
        assertThat(hit.description()).isEqualTo("Impresora");
    }

    @Test
    @DisplayName("findByCategoryText('Ordenador') → the lowest CODFAM wins (89150 over 89157)")
    void findByCategoryTextBreaksTheTieByLowestFamilyCode() {
        CategoryProjection hit = gateway.findByCategoryText("Ordenador").orElseThrow();

        assertThat(hit.code().value()).isEqualTo("89150");
    }

    @Test
    @DisplayName("CategoryCodeResolver.resolve('Inexistente') → the default code 00001")
    void resolverFallsBackToTheDefaultCodeWhenNothingMatches() {
        assertThat(resolver.resolve("Inexistente").value()).isEqualTo("00001");
    }

    @Test
    @DisplayName("CategoryCodeResolver.resolve('Portátil') → the family code 89170")
    void resolverReturnsTheMatchingFamilyCode() {
        assertThat(resolver.resolve("Portátil").value()).isEqualTo("89170");
    }
}
