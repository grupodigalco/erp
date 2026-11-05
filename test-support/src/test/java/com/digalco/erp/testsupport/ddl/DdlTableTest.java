package com.digalco.erp.testsupport.ddl;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("DdlTable (the parser of the real DDL of a Wingest table)")
class DdlTableTest {

    private static final String HEADER_DDL = """
            CREATE TABLE COPEUR02.dbo.albfacca (
            	CAN char(2) COLLATE Modern_Spanish_CI_AS DEFAULT '' NOT NULL,
            	EJEALB numeric(2,0) DEFAULT 0 NOT NULL,
            	NUMALB numeric(7,0) DEFAULT 0 NOT NULL,
            	TPCIVA5 numeric(5,3) DEFAULT 0 NULL,
            	OBSERVA varchar(MAX) COLLATE Modern_Spanish_CI_AS DEFAULT '' NOT NULL,
            	CLAREE_SEUR nvarchar(1) COLLATE Modern_Spanish_CI_AS DEFAULT '' NOT NULL,
            	IDRECNO int IDENTITY(1,1) NOT NULL,
            	uts timestamp NOT NULL,
            	CONSTRAINT PK_albfacca PRIMARY KEY (CAN,EJEALB,NUMALB)
            );
            """;

    @Test
    @DisplayName("the columns of the CREATE TABLE block are parsed with their type and their modifiers")
    void the_columns_of_the_create_table_block_are_parsed() {
        DdlTable table = DdlTable.parse(lines(HEADER_DDL));

        DdlColumn can = table.findColumn("CAN").orElseThrow();
        assertThat(can.type()).isEqualTo("char");
        assertThat(can.length()).isEqualTo(2);
        assertThat(can.nullable()).isFalse();
    }

    @Test
    @DisplayName("a composite primary key is exposed as the set of its columns")
    void a_composite_primary_key_is_exposed_as_the_set_of_its_columns() {
        DdlTable table = DdlTable.parse(lines(HEADER_DDL));

        assertThat(table.primaryKeyColumns()).containsExactlyInAnyOrder("CAN", "EJEALB", "NUMALB");
    }

    @Test
    @DisplayName("a single-column primary key is exposed as a single column")
    void a_single_column_primary_key_is_exposed_as_a_single_column() {
        DdlTable table = DdlTable.parse(lines("""
                CREATE TABLE COPEUR02.dbo.albfacli (
                	IDRECNO int IDENTITY(1,1) NOT NULL,
                	CONSTRAINT PK_albfacli PRIMARY KEY (IDRECNO)
                );
                """));

        assertThat(table.primaryKeyColumns()).containsExactly("IDRECNO");
    }

    @Test
    @DisplayName("a column is found whatever its case, because the collation ignores it")
    void a_column_is_found_whatever_its_case() {
        DdlTable table = DdlTable.parse(lines("""
                CREATE TABLE COPEUR02.dbo.albfacca (
                	regiva char(3) COLLATE Modern_Spanish_CI_AS DEFAULT '' NOT NULL
                );
                """));

        assertThat(table.findColumn("REGIVA")).isPresent();
        assertThat(table.findColumn("regiva")).isPresent();
        assertThat(table.findColumn("Regiva")).isPresent();
        assertThat(table.findColumn("CODCLI")).isEmpty();
    }

    @Test
    @DisplayName("a MAX column is parsed as a maximum-length column")
    void a_max_column_is_parsed_as_a_maximum_length_column() {
        DdlTable table = DdlTable.parse(lines(HEADER_DDL));

        DdlColumn observa = table.findColumn("OBSERVA").orElseThrow();
        assertThat(observa.max()).isTrue();
        assertThat(observa.length()).isZero();
    }

    @Test
    @DisplayName("a nullable column is parsed as nullable")
    void a_nullable_column_is_parsed_as_nullable() {
        DdlTable table = DdlTable.parse(lines(HEADER_DDL));

        assertThat(table.findColumn("TPCIVA5").orElseThrow().nullable()).isTrue();
        assertThat(table.findColumn("CAN").orElseThrow().nullable()).isFalse();
    }

    @Test
    @DisplayName("an IDENTITY column is parsed as an identity column")
    void an_identity_column_is_parsed_as_an_identity_column() {
        DdlTable table = DdlTable.parse(lines(HEADER_DDL));

        assertThat(table.findColumn("IDRECNO").orElseThrow().identity()).isTrue();
        assertThat(table.identityColumn()).isPresent();
        assertThat(table.identityColumn().orElseThrow().name()).isEqualTo("IDRECNO");
    }

    @Test
    @DisplayName("a nvarchar column is parsed with its length")
    void a_nvarchar_column_is_parsed_with_its_length() {
        DdlTable table = DdlTable.parse(lines(HEADER_DDL));

        DdlColumn clarea = table.findColumn("CLAREE_SEUR").orElseThrow();
        assertThat(clarea.type()).isEqualTo("nvarchar");
        assertThat(clarea.length()).isEqualTo(1);
    }

    @Test
    @DisplayName("a numeric column is parsed with its precision and its scale")
    void a_numeric_column_is_parsed_with_its_precision_and_its_scale() {
        DdlTable table = DdlTable.parse(lines(HEADER_DDL));

        DdlColumn tpciva5 = table.findColumn("TPCIVA5").orElseThrow();
        assertThat(tpciva5.type()).isEqualTo("numeric");
        assertThat(tpciva5.precision()).isEqualTo(5);
        assertThat(tpciva5.scale()).isEqualTo(3);
    }

    @Test
    @DisplayName("the parser refuses to skip a column definition it cannot read")
    void the_parser_refuses_to_skip_a_column_definition_it_cannot_read() {
        assertThatThrownBy(() -> DdlTable.parse(List.of(
                "CREATE TABLE COPEUR02.dbo.albfacli (",
                "	WEIRD COLUMN NOT NULL,",
                ");")))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("WEIRD COLUMN");
    }

    @Test
    @DisplayName("the parser refuses to skip a column definition of an unknown type")
    void the_parser_refuses_to_skip_a_column_definition_of_an_unknown_type() {
        assertThatThrownBy(() -> DdlTable.parse(List.of(
                "CREATE TABLE COPEUR02.dbo.albfacli (",
                "	WEIRD mysterytype NOT NULL,",
                ");")))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("WEIRD mysterytype");
    }

    private static List<String> lines(String ddl) {
        return List.of(ddl.split("\\R"));
    }
}
