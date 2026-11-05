package com.digalco.erp.sales.note.infrastructure.erp.wingest.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("SalesNoteLineColumnContract (the JPA mapping of albfacli against the real DDL)")
class SalesNoteLineColumnContractTest {

    // The repository convention for a MAX column: SQL Server has no max length, so the mapping
    // declares the biggest one the server accepts.
    private static final int MAX_COLUMN_LENGTH = 1048576;

    private static final Pattern COLUMN_DEFINITION = Pattern.compile(
            "^([A-Za-z_][A-Za-z0-9_]*)\\s+([A-Za-z]+)\\s*(?:\\(([^)]*)\\))?(.*)$");

    private static final Pattern PRIMARY_KEY = Pattern.compile(
            "^CONSTRAINT\\s+\\S+\\s+PRIMARY\\s+KEY\\s*\\(\\s*([A-Za-z_][A-Za-z0-9_]*)\\s*\\)$");

    // The types of SQL Server the real table uses. A type outside this list means the parser did
    // not understand the line, and the parser fails instead of skipping the column.
    private static final List<String> SUPPORTED_TYPES = List.of("char", "varchar", "numeric", "decimal",
            "int", "datetime", "bit", "timestamp");

    @Test
    @DisplayName("every mapped column exists in the real DDL of albfacli")
    void every_mapped_column_exists_in_the_ddl() {
        Map<String, DdlColumn> ddl = ddlColumns();

        for (MappedColumn mapped : mappedColumns()) {
            assertThat(ddl).as("the mapped column %s must exist in the DDL", mapped.name())
                    .containsKey(mapped.name().toUpperCase(Locale.ROOT));
        }
    }

    @Test
    @DisplayName("a column declared NOT NULL in the DDL is mapped as not nullable")
    void a_not_null_column_of_the_ddl_is_mapped_as_not_nullable() {
        Map<String, DdlColumn> ddl = ddlColumns();

        for (MappedColumn mapped : mappedColumns()) {
            DdlColumn column = ddlColumnOf(ddl, mapped);
            if (column.notNull()) {
                assertThat(mapped.nullable())
                        .as("the DDL declares %s NOT NULL, so the mapping cannot be nullable", mapped.name())
                        .isFalse();
            }
        }
    }

    @Test
    @DisplayName("the type, the length and the precision of every mapped column match the DDL")
    void the_type_and_the_length_of_every_mapped_column_match_the_ddl() {
        Map<String, DdlColumn> ddl = ddlColumns();

        for (MappedColumn mapped : mappedColumns()) {
            DdlColumn column = ddlColumnOf(ddl, mapped);
            assertTypeMatches(column, mapped);
        }
    }

    @Test
    @DisplayName("the identifier of the line is the IDRECNO identity column of the DDL")
    void the_identifier_of_the_line_is_the_identity_column_of_the_ddl() {
        Map<String, DdlColumn> ddl = ddlColumns();

        MappedColumn identifier = identifierColumn();
        assertThat(identifier.name()).isEqualTo("IDRECNO");
        assertThat(identifier.generatedValue()).isEqualTo(GenerationType.IDENTITY);
        assertThat(ddl.get("IDRECNO").identity()).isTrue();
        assertThat(primaryKeyColumn()).isEqualTo("IDRECNO");
    }

    @Test
    @DisplayName("the DDL parser refuses to skip a column definition it cannot read")
    void the_ddl_parser_refuses_to_skip_a_column_it_cannot_read() {
        assertThatThrownBy(() -> parseDdl(List.of(
                "CREATE TABLE COPEUR02.dbo.albfacli (",
                "\tWEIRD COLUMN NOT NULL,",
                ");")))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("WEIRD COLUMN");
    }

    // ====================================================================
    // the mapping of the entity
    // ====================================================================

    private static List<MappedColumn> mappedColumns() {
        List<MappedColumn> mapped = new ArrayList<>();
        collectColumns(SalesNoteLineEntity.class, mapped);
        for (Class<?> embeddable : embeddablesOf(SalesNoteLineEntity.class)) {
            collectColumns(embeddable, mapped);
        }
        return mapped;
    }

    private static List<Class<?>> embeddablesOf(Class<?> entityType) {
        List<Class<?>> embeddables = new ArrayList<>();
        for (java.lang.reflect.Field field : entityType.getDeclaredFields()) {
            if (field.isAnnotationPresent(Embedded.class)) {
                embeddables.add(field.getType());
            }
        }
        return embeddables;
    }

    private static void collectColumns(Class<?> type, List<MappedColumn> mapped) {
        for (java.lang.reflect.Field field : type.getDeclaredFields()) {
            Column column = field.getAnnotation(Column.class);
            if (column == null) {
                continue;
            }
            mapped.add(new MappedColumn(column.name(), column.nullable(), column.length(),
                    column.precision(), column.scale(), field.getType(), field.isAnnotationPresent(Id.class),
                    generatedValueOf(field)));
        }
    }

    private static GenerationType generatedValueOf(java.lang.reflect.Field field) {
        GeneratedValue generatedValue = field.getAnnotation(GeneratedValue.class);
        return generatedValue == null ? null : generatedValue.strategy();
    }

    private static MappedColumn identifierColumn() {
        return mappedColumns().stream()
                .filter(MappedColumn::identifier)
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("the line entity has no identifier column"));
    }

    // The column of the DDL that the mapping declares, or a failure that names it: a mapping of a
    // column the DDL does not have is a defect on its own, not a null to dereference.
    private static DdlColumn ddlColumnOf(Map<String, DdlColumn> ddl, MappedColumn mapped) {
        DdlColumn column = ddl.get(mapped.name().toUpperCase(Locale.ROOT));
        assertThat(column).as("the mapped column %s must exist in the DDL", mapped.name()).isNotNull();
        return column;
    }

    private static void assertTypeMatches(DdlColumn column, MappedColumn mapped) {        switch (column.type()) {
            case "char", "varchar" -> {
                assertThat(mapped.javaType())
                        .as("%s is a %s column in the DDL", mapped.name(), column.type())
                        .isEqualTo(String.class);
                assertThat(mapped.length())
                        .as("%s is %s in the DDL", mapped.name(), column.type())
                        .isEqualTo(column.max() ? MAX_COLUMN_LENGTH : column.length());
            }
            case "numeric", "decimal" -> {
                if (column.scale() > 0) {
                    assertThat(mapped.javaType())
                            .as("%s is a %s(%d,%d) column in the DDL", mapped.name(), column.type(),
                                    column.precision(), column.scale())
                            .isEqualTo(BigDecimal.class);
                } else {
                    assertThat(mapped.javaType())
                            .as("%s is an integral %s column in the DDL", mapped.name(), column.type())
                            .isIn(Integer.class, Long.class, BigDecimal.class);
                }
                if (mapped.precision() > 0) {
                    assertThat(mapped.precision())
                            .as("%s is %s(%d,%d) in the DDL", mapped.name(), column.type(),
                                    column.precision(), column.scale())
                            .isEqualTo(column.precision());
                }
                assertThat(mapped.scale())
                        .as("%s is %s(%d,%d) in the DDL", mapped.name(), column.type(),
                                column.precision(), column.scale())
                        .isEqualTo(column.scale());
            }
            case "int" -> assertThat(mapped.javaType())
                    .as("%s is an int column in the DDL", mapped.name())
                    .isIn(Integer.class, Long.class);
            case "datetime" -> assertThat(mapped.javaType())
                    .as("%s is a datetime column in the DDL", mapped.name())
                    .isEqualTo(LocalDateTime.class);
            case "bit" -> assertThat(mapped.javaType())
                    .as("%s is a bit column in the DDL", mapped.name())
                    .isEqualTo(Boolean.class);
            default -> throw new IllegalStateException(
                    "unsupported DDL type for the mapped column " + mapped.name() + ": " + column.type());
        }
    }

    // ====================================================================
    // the real DDL of the table
    // ====================================================================

    private static Map<String, DdlColumn> ddlColumns() {
        return parseDdl(readDdlLines());
    }

    private static List<String> readDdlLines() {
        try (InputStream stream = SalesNoteLineColumnContractTest.class
                .getResourceAsStream("/ddl/albfacli.sql")) {
            if (stream == null) {
                throw new IllegalStateException("the DDL fixture ddl/albfacli.sql is missing");
            }
            String content = new String(stream.readAllBytes(), StandardCharsets.UTF_8);
            return List.of(content.split("\\R"));
        } catch (IOException e) {
            throw new IllegalStateException("the DDL fixture ddl/albfacli.sql cannot be read", e);
        }
    }

    private static String primaryKeyColumn() {
        for (String line : readDdlLines()) {
            Matcher matcher = PRIMARY_KEY.matcher(line.trim());
            if (matcher.matches()) {
                return matcher.group(1).toUpperCase(Locale.ROOT);
            }
        }
        throw new IllegalStateException("the DDL fixture declares no primary key");
    }

    private static Map<String, DdlColumn> parseDdl(List<String> lines) {
        Map<String, DdlColumn> columns = new LinkedHashMap<>();
        boolean insideTable = false;
        for (String rawLine : lines) {
            String line = rawLine.trim();
            if (line.isEmpty() || line.startsWith("--")) {
                continue;
            }
            if (!insideTable) {
                if (line.toUpperCase(Locale.ROOT).startsWith("CREATE TABLE")) {
                    insideTable = true;
                }
                continue;
            }
            if (line.startsWith(")")) {
                insideTable = false;
                continue;
            }
            if (line.toUpperCase(Locale.ROOT).startsWith("CONSTRAINT")) {
                continue;
            }
            Matcher matcher = COLUMN_DEFINITION.matcher(line);
            if (!matcher.matches()) {
                throw new IllegalStateException(
                        "the DDL column definition cannot be parsed, the contract test would skip it: " + line);
            }
            String name = matcher.group(1);
            String type = matcher.group(2).toLowerCase(Locale.ROOT);
            if (!SUPPORTED_TYPES.contains(type)) {
                throw new IllegalStateException(
                        "the DDL column definition has an unsupported type, the contract test would skip it: "
                                + line);
            }
            String arguments = matcher.group(3);
            String modifiers = matcher.group(4) == null ? "" : matcher.group(4);
            columns.put(name.toUpperCase(Locale.ROOT), ddlColumn(name, type, arguments, modifiers));
        }
        if (columns.isEmpty()) {
            throw new IllegalStateException("the DDL fixture declares no column");
        }
        return columns;
    }

    private static DdlColumn ddlColumn(String name, String type, String arguments, String modifiers) {
        boolean notNull = modifiers.toUpperCase(Locale.ROOT).contains("NOT NULL");
        boolean identity = modifiers.toUpperCase(Locale.ROOT).contains("IDENTITY");
        boolean max = arguments != null && arguments.trim().equalsIgnoreCase("MAX");
        int length = 0;
        int precision = 0;
        int scale = 0;
        if (arguments != null && !max) {
            String[] parts = arguments.split(",");
            try {
                length = Integer.parseInt(parts[0].trim());
                if (parts.length > 1) {
                    precision = length;
                    scale = Integer.parseInt(parts[1].trim());
                }
            } catch (NumberFormatException e) {
                throw new IllegalStateException(
                        "the DDL type arguments of the column cannot be parsed: " + name + " " + arguments, e);
            }
        }
        return new DdlColumn(name, type, length, precision, scale, max, notNull, identity);
    }

    private record DdlColumn(String name, String type, int length, int precision, int scale,
                             boolean max, boolean notNull, boolean identity) {
    }

    private record MappedColumn(String name, boolean nullable, int length, int precision, int scale,
                                Class<?> javaType, boolean identifier, GenerationType generatedValue) {
    }
}
