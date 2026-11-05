package com.digalco.erp.testsupport.ddl;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.Embedded;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("ColumnContract (the per-column checks of the DDL contract)")
class ColumnContractTest {

    private static final String DDL = """
            CREATE TABLE COPEUR02.dbo.albfacca (
            	CODCLI numeric(7,0) DEFAULT 0 NOT NULL,
            	OBSERVA varchar(MAX) COLLATE Modern_Spanish_CI_AS DEFAULT '' NOT NULL,
            	TPCIVA5 numeric(5,3) DEFAULT 0 NULL,
            	CONSTRAINT PK_albfacca PRIMARY KEY (CAN,EJEALB,NUMALB)
            );
            """;

    @Embeddable
    static class MappedGroup {

        @Column(name = "CODCLI", nullable = false, precision = 7, scale = 0)
        private Integer codcli;

        @Column(name = "OBSERVA", nullable = false, length = 1048576)
        private String observa;

        @Column(name = "TPCIVA5", nullable = false, precision = 5, scale = 3)
        private BigDecimal tpciva5;

        @Column(name = "IDRECNO", nullable = false)
        @Id
        @GeneratedValue(strategy = GenerationType.IDENTITY)
        private Integer idrecno;
    }

    static class MappedEntity {

        @Embedded
        private MappedGroup group = new MappedGroup();
    }

    @Test
    @DisplayName("the columns of an entity and of its embedded group are collected")
    void the_columns_of_an_entity_and_of_its_embedded_group_are_collected() {
        List<JpaColumnMapping> mappings = JpaColumnMapping.ofEntity(MappedEntity.class);

        assertThat(mappings).extracting(JpaColumnMapping::name)
                .containsExactly("CODCLI", "OBSERVA", "TPCIVA5", "IDRECNO");
    }

    @Test
    @DisplayName("a mapped column that the DDL does not declare is reported as missing")
    void a_mapped_column_that_the_ddl_does_not_declare_is_reported_as_missing() {
        ColumnContract contract = contract();
        JpaColumnMapping unknown = new JpaColumnMapping("FISCALB", false, 0, 0, 0, BigDecimal.class, false, null);

        assertThat(contract.missingColumns(List.of(unknown)))
                .containsExactly("the mapped column FISCALB must exist in the DDL");
    }

    @Test
    @DisplayName("a column the DDL does not declare is reported as missing by the other checks too")
    void a_column_the_ddl_does_not_declare_is_reported_as_missing_by_the_other_checks_too() {
        ColumnContract contract = contract();
        JpaColumnMapping unknown = new JpaColumnMapping("FISCALB", false, 0, 0, 0, BigDecimal.class, false, null);

        assertThat(contract.nullabilityViolations(List.of(unknown)))
                .containsExactly("the mapped column FISCALB must exist in the DDL");
        assertThat(contract.typeViolations(List.of(unknown)))
                .containsExactly("the mapped column FISCALB must exist in the DDL");
    }

    @Test
    @DisplayName("a NOT NULL column of the DDL mapped as nullable is reported as a violation")
    void a_not_null_column_of_the_ddl_mapped_as_nullable_is_reported_as_a_violation() {
        ColumnContract contract = contract();
        JpaColumnMapping nullable = new JpaColumnMapping("CODCLI", true, 0, 7, 0, Integer.class, false, null);

        assertThat(contract.nullabilityViolations(List.of(nullable)))
                .containsExactly("the DDL declares CODCLI NOT NULL, so the mapping cannot be nullable");
    }

    @Test
    @DisplayName("a nullable column of the DDL mapped as not nullable passes the contract")
    void a_nullable_column_of_the_ddl_mapped_as_not_nullable_passes_the_contract() {
        ColumnContract contract = contract();
        JpaColumnMapping notNullable = new JpaColumnMapping("TPCIVA5", false, 0, 5, 3, BigDecimal.class, false, null);

        assertThat(contract.nullabilityViolations(List.of(notNullable))).isEmpty();
    }

    @Test
    @DisplayName("a mapped column whose precision differs from the DDL is reported as a violation")
    void a_mapped_column_whose_precision_differs_from_the_ddl_is_reported_as_a_violation() {
        ColumnContract contract = contract();
        JpaColumnMapping wrongPrecision = new JpaColumnMapping("TPCIVA5", false, 0, 6, 3, BigDecimal.class, false, null);

        assertThat(contract.typeViolations(List.of(wrongPrecision)))
                .containsExactly("TPCIVA5 is numeric(5,3) in the DDL, but the mapping declares precision=6, scale=3");
    }

    @Test
    @DisplayName("a mapped column whose scale differs from the DDL is reported as a violation")
    void a_mapped_column_whose_scale_differs_from_the_ddl_is_reported_as_a_violation() {
        ColumnContract contract = contract();
        JpaColumnMapping wrongScale = new JpaColumnMapping("TPCIVA5", false, 0, 5, 2, BigDecimal.class, false, null);

        assertThat(contract.typeViolations(List.of(wrongScale)))
                .containsExactly("TPCIVA5 is numeric(5,3) in the DDL, but the mapping declares precision=5, scale=2");
    }

    @Test
    @DisplayName("a MAX column of the DDL mapped with the maximum length passes the contract")
    void a_max_column_of_the_ddl_mapped_with_the_maximum_length_passes_the_contract() {
        ColumnContract contract = contract();
        JpaColumnMapping max = new JpaColumnMapping("OBSERVA", false, ColumnContract.MAX_COLUMN_LENGTH, 0, 0,
                String.class, false, null);

        assertThat(contract.typeViolations(List.of(max))).isEmpty();
    }

    @Test
    @DisplayName("a MAX column of the DDL mapped with another length is reported as a violation")
    void a_max_column_of_the_ddl_mapped_with_another_length_is_reported_as_a_violation() {
        ColumnContract contract = contract();
        JpaColumnMapping max = new JpaColumnMapping("OBSERVA", false, 255, 0, 0, String.class, false, null);

        assertThat(contract.typeViolations(List.of(max)))
                .containsExactly("OBSERVA is varchar(1048576) in the DDL, but the mapping declares length=255");
    }

    @Test
    @DisplayName("a character column of the DDL mapped with another Java type is reported as a violation")
    void a_character_column_of_the_ddl_mapped_with_another_java_type_is_reported_as_a_violation() {
        ColumnContract contract = contract();
        JpaColumnMapping notAString = new JpaColumnMapping("OBSERVA", false, ColumnContract.MAX_COLUMN_LENGTH, 0, 0,
                Integer.class, false, null);

        assertThat(contract.typeViolations(List.of(notAString)))
                .containsExactly("OBSERVA is a varchar column in the DDL, but the mapping declares java.lang.Integer");
    }

    @Test
    @DisplayName("a numeric column with scale is mapped as a BigDecimal")
    void a_numeric_column_with_scale_is_mapped_as_a_big_decimal() {
        ColumnContract contract = contract();
        JpaColumnMapping notADecimal = new JpaColumnMapping("TPCIVA5", false, 0, 5, 3, Integer.class, false, null);

        assertThat(contract.typeViolations(List.of(notADecimal)))
                .containsExactly("TPCIVA5 is a numeric(5,3) column in the DDL, but the mapping declares java.lang.Integer");
    }

    @Test
    @DisplayName("an integral numeric column of the DDL accepts the integral Java types")
    void an_integral_numeric_column_of_the_ddl_accepts_the_integral_java_types() {
        ColumnContract contract = contract();

        assertThat(contract.typeViolations(List.of(
                new JpaColumnMapping("CODCLI", false, 0, 7, 0, Integer.class, false, null)))).isEmpty();
        assertThat(contract.typeViolations(List.of(
                new JpaColumnMapping("CODCLI", false, 0, 7, 0, int.class, false, null)))).isEmpty();
        assertThat(contract.typeViolations(List.of(
                new JpaColumnMapping("CODCLI", false, 0, 7, 0, Long.class, false, null)))).isEmpty();
        assertThat(contract.typeViolations(List.of(
                new JpaColumnMapping("CODCLI", false, 0, 7, 0, long.class, false, null)))).isEmpty();
    }

    @Test
    @DisplayName("a bit column of the DDL accepts the primitive and the boxed Boolean")
    void a_bit_column_of_the_ddl_accepts_the_primitive_and_the_boxed_boolean() {
        ColumnContract contract = contract();
        String bitDdl = """
                CREATE TABLE COPEUR02.dbo.albfacca (
                	IMPPORMAN bit DEFAULT 0 NOT NULL
                );
                """;

        ColumnContract bitContract = new ColumnContract(DdlTable.parse(List.of(bitDdl.split("\\R"))));

        assertThat(bitContract.typeViolations(List.of(
                new JpaColumnMapping("IMPPORMAN", false, 0, 0, 0, boolean.class, false, null)))).isEmpty();
        assertThat(bitContract.typeViolations(List.of(
                new JpaColumnMapping("IMPPORMAN", false, 0, 0, 0, Boolean.class, false, null)))).isEmpty();
        assertThat(bitContract.typeViolations(List.of(
                new JpaColumnMapping("IMPPORMAN", false, 0, 0, 0, Integer.class, false, null))))
                .containsExactly("IMPPORMAN is a bit column in the DDL, but the mapping declares java.lang.Integer");
    }

    @Test
    @DisplayName("a datetime column of the DDL is mapped as a LocalDateTime")
    void a_datetime_column_of_the_ddl_is_mapped_as_a_local_date_time() {
        ColumnContract contract = contract();
        String datetimeDdl = """
                CREATE TABLE COPEUR02.dbo.albfacca (
                	FECALB datetime NOT NULL
                );
                """;

        ColumnContract datetimeContract = new ColumnContract(DdlTable.parse(List.of(datetimeDdl.split("\\R"))));

        assertThat(datetimeContract.typeViolations(List.of(
                new JpaColumnMapping("FECALB", false, 0, 0, 0, LocalDateTime.class, false, null)))).isEmpty();
        assertThat(datetimeContract.typeViolations(List.of(
                new JpaColumnMapping("FECALB", false, 0, 0, 0, java.util.Date.class, false, null))))
                .containsExactly("FECALB is a datetime column in the DDL, but the mapping declares java.util.Date");
    }

    @Test
    @DisplayName("an unsupported DDL type of a mapped column raises an exception naming it")
    void an_unsupported_ddl_type_of_a_mapped_column_raises_an_exception_naming_it() {
        String timestampDdl = """
                CREATE TABLE COPEUR02.dbo.albfacca (
                	UTS timestamp NOT NULL
                );
                """;

        ColumnContract contract = new ColumnContract(DdlTable.parse(List.of(timestampDdl.split("\\R"))));

        assertThatThrownBy(() -> contract.typeViolations(List.of(
                new JpaColumnMapping("UTS", false, 0, 0, 0, LocalDateTime.class, false, null))))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("UTS")
                .hasMessageContaining("timestamp");
    }

    private static ColumnContract contract() {
        return new ColumnContract(DdlTable.parse(List.of(DDL.split("\\R"))));
    }
}
