package com.digalco.erp.purchase.note.infrastructure.erp.wingest.entity;

import com.digalco.erp.testsupport.ddl.ColumnContract;
import com.digalco.erp.testsupport.ddl.DdlTable;
import com.digalco.erp.testsupport.ddl.JpaColumnMapping;
import jakarta.persistence.GenerationType;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("PurchaseNoteLineColumnContract (the JPA mapping of albfaclp against the real DDL)")
class PurchaseNoteLineColumnContractTest {

    @Test
    @DisplayName("every mapped column exists in the real DDL of albfaclp")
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
    @DisplayName("the identifier of the line is the IDRECNO identity column of the DDL")
    void the_identifier_of_the_line_is_the_identity_column_of_the_ddl() {
        DdlTable table = ddl();

        JpaColumnMapping identifier = identifierColumn();
        assertThat(identifier.name()).isEqualTo("IDRECNO");
        assertThat(identifier.generatedValue()).isEqualTo(GenerationType.IDENTITY);
        assertThat(table.findColumn("IDRECNO").orElseThrow().identity()).isTrue();
        assertThat(table.primaryKeyColumns()).containsExactly("IDRECNO");
    }

    // ====================================================================
    // the mapping of the entity
    // ====================================================================

    private static List<JpaColumnMapping> mappedColumns() {
        return JpaColumnMapping.ofEntity(PurchaseNoteLineEntity.class);
    }

    private static JpaColumnMapping identifierColumn() {
        return mappedColumns().stream()
                .filter(JpaColumnMapping::identifier)
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("the line entity has no identifier column"));
    }

    // ====================================================================
    // the real DDL of the table
    // ====================================================================

    private static DdlTable ddl() {
        return DdlTable.parseResource("/ddl/albfaclp.sql");
    }
}
