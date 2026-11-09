package com.digalco.erp.catalog.architecture;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("Catalog construction path guard")
class ConstructionPathGuardTest {

    private static final Path MAPPER_ROOT =
            Path.of("src/main/java/com/digalco/erp/catalog/infrastructure/erp/wingest/mapper");

    private static final Path APPLICATION_MAPPER =
            Path.of("src/main/java/com/digalco/erp/catalog/application/mapper/ProductApplicationMapper.java");

    @Test
    @DisplayName("the Entity -> Domain mapper never calls a validated factory: the read path bypasses the invariants")
    void the_entity_to_domain_mapper_never_calls_a_validated_factory() throws IOException {
        String source = Files.readString(MAPPER_ROOT.resolve("ProductEntityMapper.java"));

        List<String> validatedCalls = List.of("Product.create(", "ProductSku.create(", "ProductName.create(",
                "WarrantyDays.create(", "Category.create(", "IntrastatCode.create(");

        assertThat(validatedCalls).allSatisfy(call ->
                assertThat(source).as("ProductEntityMapper must not call %s", call).doesNotContain(call));
    }

    @Test
    @DisplayName("the DTO -> Domain mapper never bypasses a value object: the write path validates")
    void the_dto_to_domain_mapper_never_bypasses_a_value_object() throws IOException {
        String source = Files.readString(APPLICATION_MAPPER);

        assertThat(source).doesNotContain("new IntrastatCode(");
        assertThat(source).contains("IntrastatCode.create(IntrastatCode.NO_CUSTOMS)");
    }
}
