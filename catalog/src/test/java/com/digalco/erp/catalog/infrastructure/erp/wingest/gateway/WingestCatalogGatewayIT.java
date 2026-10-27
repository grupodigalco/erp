package com.digalco.erp.catalog.infrastructure.erp.wingest.gateway;

import com.digalco.erp.catalog.application.ports.TechnicalError;
import com.digalco.erp.catalog.domain.entities.Product;
import com.digalco.erp.catalog.domain.valueobjects.ProductType;
import com.digalco.erp.catalog.infrastructure.erp.wingest.entity.ProductEntity;
import com.digalco.erp.catalog.infrastructure.erp.wingest.repository.WingestProductJpaRepository;
import com.digalco.erp.catalog.infrastructure.erp.wingest.testutil.ProductMother;
import com.digalco.erp.shared.application.usecase.CategoryCodeResolver;
import com.digalco.erp.shared.domain.valueobjects.tax.ProductVatType;
import com.digalco.erp.shared.infrastructure.config.CategoriesConfiguration;
import com.digalco.erp.shared.infrastructure.config.SharedConfiguration;
import com.digalco.erp.shared.infrastructure.erp.wingest.categories.entity.FamilyEntity;
import com.digalco.erp.shared.infrastructure.erp.wingest.categories.repository.WingestCategoryGateway;
import com.digalco.erp.shared.infrastructure.erp.wingest.postalcodes.config.WingestPostalCodeLookupConfiguration;
import com.digalco.erp.shared.infrastructure.erp.wingest.postalcodes.repository.WingestPostalCodeGateway;
import com.digalco.erp.shared.infrastructure.erp.wingest.paymentmethods.repository.WingestPaymentMethodGateway;
import com.digalco.erp.shared.result.Result;
import com.digalco.erp.testsupport.mssql.AbstractMssqlIT;
import com.digalco.erp.testsupport.mssql.MssqlSeedScripts;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.boot.persistence.autoconfigure.EntityScan;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.test.context.ActiveProfiles;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ActiveProfiles("test")
@EntityScan(basePackages = {
        "com.digalco.erp.catalog.infrastructure.erp.wingest.entity",
        "com.digalco.erp.shared.infrastructure.erp.wingest.postalcodes.entity",
        "com.digalco.erp.shared.infrastructure.erp.wingest.paymentmethods.entity",
        "com.digalco.erp.shared.infrastructure.erp.wingest.categories.entity"
})
@Import({
        SharedConfiguration.class,
        CategoriesConfiguration.class,
        WingestPostalCodeLookupConfiguration.class,
        WingestPostalCodeGateway.class,
        WingestPaymentMethodGateway.class,
        WingestCategoryGateway.class
})
@EnableJpaRepositories(basePackages = {
        "com.digalco.erp.catalog.infrastructure.erp.wingest.repository",
        "com.digalco.erp.shared.infrastructure.erp.wingest.postalcodes.repository",
        "com.digalco.erp.shared.infrastructure.erp.wingest.paymentmethods.repository",
        "com.digalco.erp.shared.infrastructure.erp.wingest.categories.repository"
})
@DisplayName("WingestCatalogGateway (port impl — persistence only)")
class WingestCatalogGatewayIT extends AbstractMssqlIT {

    @SpringBootConfiguration
    @EnableAutoConfiguration
    static class TestConfig {

        @Bean
        WingestCatalogGateway wingestCatalogGateway(
                CategoryCodeResolver categoryCodeResolver,
                WingestProductJpaRepository jpaRepository) {
            return new WingestCatalogGateway(categoryCodeResolver, jpaRepository);
        }
    }

    @Autowired
    private WingestCatalogGateway gateway;

    @Autowired
    private TestEntityManager em;

    @BeforeEach
    void seedCategories() {
        // The real Wingest families (COPEUR02.dbo.familia) are loaded from
        // the canonical seed script; they are the data the category
        // resolution is verified against.
        MssqlSeedScripts.seedWingestFamilies();

        // The seeded row is the Wingest `familia` table, so it is written
        // through the entity that maps it: the vendor table name is allowed
        // to survive here because this is the vendor detail itself.
        FamilyEntity herramientas = new FamilyEntity();
        herramientas.setCodfam("00007");
        herramientas.setDes("Herramientas");
        herramientas.setDesadi("HERRAMIENTAS electricas");
        em.persistAndFlush(herramientas);

        em.clear();
    }

    @Nested
    @DisplayName("persistence (insert / update / category resolution)")
    class Persistence {

        @Test
        @DisplayName("syncProduct inserts a new product → Ok(product), exactly 1 row in articulo")
        void syncProductInsertsNewProduct() {
            Product input = ProductMother.aValidProduct()
                    .withSku("SKU-42")
                    .withName("Taladro percutor 800W")
                    .withDescription("Taladro percutor professional")
                    .withNotes("Entrega en 24h")
                    .withWarrantyDays(24)
                    .withCategory("HERRAMIENTAS")
                    .withType(ProductType.CATALOGO)
                    .withIntrastatCode("12345678")
                    .build();

            Result<Product, TechnicalError> result = gateway.syncProduct(input);

            assertThat(result).isInstanceOf(Result.Ok.class);
            assertThat(countProductRows()).isEqualTo(1L);

            ProductEntity found = em.find(ProductEntity.class, "SKU-42");
            assertThat(found).isNotNull();
            assertThat(found.getCodart()).isEqualTo("SKU-42");
            assertThat(found.getDes()).isEqualTo("Taladro percutor 800W");
            assertThat(found.getComentar()).isEqualTo("Taladro percutor professional");
            assertThat(found.getComentar2()).isEqualTo("Entrega en 24h");
            assertThat(found.getDiasgar()).isEqualTo(BigDecimal.valueOf(24));
            assertThat(found.isObsoleto()).isFalse();
            assertThat(found.getEanconten()).isEqualTo("12345678");
            assertThat(found.isSer()).isFalse();
            assertThat(found.isMatprim()).isTrue();
            assertThat(found.getTipivaart()).isEqualTo("N");
        }

        @Test
        @DisplayName("syncProduct writes the VAT type code → the row's TIPIVAART is the product's code")
        void syncProductWritesTheVatTypeCode() {
            Product input = ProductMother.aValidProduct()
                    .withSku("SKU-43")
                    .withVatType(ProductVatType.REDUCED)
                    .build();

            Result<Product, TechnicalError> result = gateway.syncProduct(input);

            assertThat(result).isInstanceOf(Result.Ok.class);
            ProductEntity found = em.find(ProductEntity.class, "SKU-43");
            assertThat(found).isNotNull();
            assertThat(found.getTipivaart()).isEqualTo("R");
        }

        @Test
        @DisplayName("syncProduct updates an existing product (same CODART) → still 1 row, columns updated")
        void syncProductUpdatesExistingProduct() {
            Product seed = ProductMother.aValidProduct()
                    .withSku("SKU-42")
                    .withName("NOMBRE ORIGINAL")
                    .build();
            assertThat(gateway.syncProduct(seed)).isInstanceOf(Result.Ok.class);
            assertThat(countProductRows()).isEqualTo(1L);

            Product update = ProductMother.aValidProduct()
                    .withSku("SKU-42")
                    .withName("NOMBRE ACTUALIZADO")
                    .withWarrantyDays(36)
                    .withObsolete(true)
                    .build();

            Result<Product, TechnicalError> result = gateway.syncProduct(update);

            assertThat(result).isInstanceOf(Result.Ok.class);
            assertThat(countProductRows()).isEqualTo(1L);

            ProductEntity found = em.find(ProductEntity.class, "SKU-42");
            assertThat(found).isNotNull();
            assertThat(found.getDes()).isEqualTo("NOMBRE ACTUALIZADO");
            assertThat(found.getDiasgar()).isEqualTo(BigDecimal.valueOf(36));
            assertThat(found.isObsoleto()).isTrue();
        }

        @Test
        @DisplayName("syncProduct resolves the category code → the row's CODFAM is the matched category code")
        void syncProductResolvesTheCategoryCode() {
            Product input = ProductMother.aValidProduct()
                    .withSku("SKU-77")
                    .withCategory("HERRAMIENTAS")
                    .build();

            Result<Product, TechnicalError> result = gateway.syncProduct(input);

            assertThat(result).isInstanceOf(Result.Ok.class);
            ProductEntity found = em.find(ProductEntity.class, "SKU-77");
            assertThat(found).isNotNull();
            assertThat(found.getCodfam()).isEqualTo("00007");
        }

        @Test
        @DisplayName("syncProduct with no matching category → the row's CODFAM falls back to '00001'")
        void syncProductFallsBackToTheDefaultCategoryCode() {
            Product input = ProductMother.aValidProduct()
                    .withSku("SKU-99")
                    .withCategory("CATEGORIA SIN FAMILIA")
                    .build();

            Result<Product, TechnicalError> result = gateway.syncProduct(input);

            assertThat(result).isInstanceOf(Result.Ok.class);
            ProductEntity found = em.find(ProductEntity.class, "SKU-99");
            assertThat(found).isNotNull();
            assertThat(found.getCodfam()).isEqualTo("00001");
        }

        @Test
        @DisplayName("syncProduct with a real family category → the row's CODFAM is the real family code")
        void syncProductResolvesTheRealFamilyCode() {
            Product input = ProductMother.aValidProduct()
                    .withSku("SKU-78")
                    .withCategory("Portátil")
                    .build();

            Result<Product, TechnicalError> result = gateway.syncProduct(input);

            assertThat(result).isInstanceOf(Result.Ok.class);
            ProductEntity found = em.find(ProductEntity.class, "SKU-78");
            assertThat(found).isNotNull();
            assertThat(found.getCodfam()).isEqualTo("89170");
        }

        @Test
        @DisplayName("syncProduct with the printer family → the row's CODFAM is 89130")
        void syncProductResolvesThePrinterFamilyCode() {
            Product input = ProductMother.aValidProduct()
                    .withSku("SKU-79")
                    .withCategory("Impresora")
                    .build();

            Result<Product, TechnicalError> result = gateway.syncProduct(input);

            assertThat(result).isInstanceOf(Result.Ok.class);
            ProductEntity found = em.find(ProductEntity.class, "SKU-79");
            assertThat(found).isNotNull();
            assertThat(found.getCodfam()).isEqualTo("89130");
        }

        @Test
        @DisplayName("syncProduct returns the reloaded product → the name is the persisted one")
        void syncProductReturnsTheReloadedProduct() {
            Product input = ProductMother.aValidProduct()
                    .withSku("SKU-55")
                    .withName("NOMBRE CON TRUNCADO " + "X".repeat(120))
                    .build();

            Result<Product, TechnicalError> result = gateway.syncProduct(input);

            assertThat(result).isInstanceOf(Result.Ok.class);
            Product persisted = ((Result.Ok<Product, TechnicalError>) result).value();
            assertThat(persisted.sku().value()).isEqualTo("SKU-55");
            assertThat(persisted.name().value()).hasSize(100);
            assertThat(persisted.vatType()).isEqualTo(ProductVatType.NORMAL);
        }
    }

    private long countProductRows() {
        return em.getEntityManager()
                .createQuery("SELECT COUNT(p) FROM ProductEntity p", Long.class)
                .getSingleResult();
    }
}
