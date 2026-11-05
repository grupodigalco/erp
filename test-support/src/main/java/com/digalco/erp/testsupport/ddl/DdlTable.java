package com.digalco.erp.testsupport.ddl;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

// The real DDL of a Wingest table, parsed as text. The parser never depends on JPA: it only reads
// the CREATE TABLE block of a DDL fixture. A column definition it cannot understand raises an
// exception naming that line, because a silently skipped column would make the contract test rot.
public final class DdlTable {

    private static final Pattern COLUMN_DEFINITION = Pattern.compile(
            "^([A-Za-z_][A-Za-z0-9_]*)\\s+([A-Za-z]+)\\s*(?:\\(([^)]*)\\))?(.*)$");

    private static final Pattern PRIMARY_KEY = Pattern.compile(
            "^(?:CONSTRAINT\\s+\\S+\\s+)?PRIMARY\\s+KEY\\s*\\(([^)]*)\\)\\s*$");

    // The types of SQL Server the real Wingest tables use. A type outside this list means the
    // parser did not understand the line, and the parser fails instead of skipping the column.
    private static final List<String> SUPPORTED_TYPES = List.of("char", "varchar", "nvarchar",
            "numeric", "decimal", "int", "datetime", "bit", "timestamp");

    private final Map<String, DdlColumn> columns;
    private final List<String> primaryKeyColumns;

    private DdlTable(Map<String, DdlColumn> columns, List<String> primaryKeyColumns) {
        this.columns = columns;
        this.primaryKeyColumns = primaryKeyColumns;
    }

    public static DdlTable parse(List<String> ddlLines) {
        Map<String, DdlColumn> columns = new LinkedHashMap<>();
        List<String> primaryKey = new ArrayList<>();
        boolean insideTable = false;
        for (String rawLine : ddlLines) {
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
            Matcher primaryKeyMatcher = PRIMARY_KEY.matcher(line);
            if (primaryKeyMatcher.matches()) {
                primaryKey = splitColumnNames(primaryKeyMatcher.group(1));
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
        return new DdlTable(columns, List.copyOf(primaryKey));
    }

    public static DdlTable parseResource(String resourcePath) {
        try (InputStream stream = DdlTable.class.getResourceAsStream(resourcePath)) {
            if (stream == null) {
                throw new IllegalStateException("the DDL fixture " + resourcePath + " is missing");
            }
            String content = new String(stream.readAllBytes(), StandardCharsets.UTF_8);
            return parse(List.of(content.split("\\R")));
        } catch (IOException e) {
            throw new IllegalStateException("the DDL fixture " + resourcePath + " cannot be read", e);
        }
    }

    // The column of that name, whatever its case: the tables use a case-insensitive collation.
    public Optional<DdlColumn> findColumn(String name) {
        return Optional.ofNullable(columns.get(name.toUpperCase(Locale.ROOT)));
    }

    public List<DdlColumn> columns() {
        return List.copyOf(columns.values());
    }

    // The columns of the primary key. A composite primary key is a set of columns in SQL Server,
    // so the order is not part of its meaning.
    public List<String> primaryKeyColumns() {
        return primaryKeyColumns;
    }

    public Optional<DdlColumn> identityColumn() {
        return columns.values().stream().filter(DdlColumn::identity).findFirst();
    }

    private static List<String> splitColumnNames(String names) {
        List<String> split = new ArrayList<>();
        for (String name : names.split(",")) {
            split.add(name.trim().toUpperCase(Locale.ROOT));
        }
        return split;
    }

    private static DdlColumn ddlColumn(String name, String type, String arguments, String modifiers) {
        String upperModifiers = modifiers.toUpperCase(Locale.ROOT);
        boolean nullable = !upperModifiers.contains("NOT NULL");
        boolean identity = upperModifiers.contains("IDENTITY");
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
        return new DdlColumn(name, type, length, precision, scale, max, nullable, identity);
    }
}
