package com.digalco.erp.purchase.note.infrastructure.erp.wingest.entity;

import com.digalco.erp.testsupport.ddl.ColumnContract;
import com.digalco.erp.testsupport.ddl.DdlColumn;
import com.digalco.erp.testsupport.ddl.DdlTable;
import com.digalco.erp.testsupport.ddl.JpaColumnMapping;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.GenerationType;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("PurchaseNoteHeaderColumnContract (the JPA mapping of albfaccp against the real DDL)")
class PurchaseNoteHeaderColumnContractTest {

    @Test
    @DisplayName("every mapped column exists in the real DDL of albfaccp")
    void every_mapped_column_exists_in_the_ddl() {
        ColumnContract contract = new ColumnContract(ddl());

        assertThat(contract.missingColumns(mappedColumns())).isEmpty();
    }

    @Test
    @DisplayName("a column declared NOT NULL in the DDL is mapped as not nullable")
    void a_not_null_column_of_the_ddl_is_mapped_as_not_nullable() {
        ColumnContract contract = new ColumnContract(ddl());

        assertThat(contract.nullabilityViolations(mappedColumns())).isEmpty();
    }

    @Test
    @DisplayName("the type, the length and the precision of every mapped column match the DDL")
    void the_type_and_the_length_of_every_mapped_column_match_the_ddl() {
        ColumnContract contract = new ColumnContract(ddl());

        assertThat(contract.typeViolations(mappedColumns())).isEmpty();
    }

    @Test
    @DisplayName("the primary key of the entity is the composite primary key of the DDL")
    void the_primary_key_of_the_entity_is_the_composite_primary_key_of_the_ddl() {
        Set<String> entityKey = mappedColumnsOf(embeddedIdType()).stream()
                .map(mapping -> mapping.name().toUpperCase(Locale.ROOT))
                .collect(Collectors.toSet());

        // A composite primary key is a set of columns in SQL Server: the order does not change
        // its meaning.
        assertThat(entityKey).containsExactlyInAnyOrderElementsOf(ddl().primaryKeyColumns());
    }

    @Test
    @DisplayName("the identity column of the DDL is not assigned by the entity")
    void the_identity_column_of_the_ddl_is_not_assigned_by_the_entity() {
        DdlTable table = ddl();
        DdlColumn identity = table.identityColumn()
                .orElseThrow(() -> new IllegalStateException("the DDL of albfaccp declares no identity column"));

        assertThat(table.primaryKeyColumns())
                .as("the identity column %s is not part of the primary key", identity.name())
                .doesNotContain(identity.name().toUpperCase(Locale.ROOT));

        for (JpaColumnMapping mapped : mappedColumns()) {
            if (mapped.name().equalsIgnoreCase(identity.name())) {
                assertThat(mapped.generatedValue())
                        .as("the DDL declares %s as IDENTITY, so the mapping cannot assign it", identity.name())
                        .isEqualTo(GenerationType.IDENTITY);
            }
        }
    }

    // ====================================================================
    // the mapping of the entity
    // ====================================================================

    private static List<JpaColumnMapping> mappedColumns() {
        return JpaColumnMapping.ofEntity(PurchaseNoteEntity.class);
    }

    private static List<JpaColumnMapping> mappedColumnsOf(Class<?> type) {
        return JpaColumnMapping.ofEntity(type);
    }

    private static Class<?> embeddedIdType() {
        for (Field field : PurchaseNoteEntity.class.getDeclaredFields()) {
            if (field.isAnnotationPresent(EmbeddedId.class)) {
                return field.getType();
            }
        }
        throw new IllegalStateException("the purchase note entity declares no @EmbeddedId group");
    }

    // ====================================================================
    // the real DDL of the table
    // ====================================================================

    private static DdlTable ddl() {
        return DdlTable.parseResource("/ddl/albfaccp.sql");
    }
}
