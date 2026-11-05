package com.digalco.erp.testsupport.ddl;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

// The per-column checks of the DDL contract, reported instead of asserted: the contract lives in
// a shared module whose main sources must not depend on an assertion library, so it returns the
// violations and every Wingest table asserts the same thing on them.
public final class ColumnContract {

    // The repository convention for a MAX column: SQL Server has no max length, so the mapping
    // declares the biggest one the server accepts.
    public static final int MAX_COLUMN_LENGTH = 1048576;

    private final DdlTable table;

    public ColumnContract(DdlTable table) {
        this.table = table;
    }

    // The mapped columns the DDL does not have.
    public List<String> missingColumns(List<JpaColumnMapping> mappings) {
        List<String> violations = new ArrayList<>();
        for (JpaColumnMapping mapping : mappings) {
            if (table.findColumn(mapping.name()).isEmpty()) {
                violations.add(missingMessage(mapping));
            }
        }
        return List.copyOf(violations);
    }

    // The mapped columns that a NOT NULL column of the DDL cannot be. A column the DDL does not
    // have is reported as missing instead of being dereferenced.
    public List<String> nullabilityViolations(List<JpaColumnMapping> mappings) {
        List<String> violations = new ArrayList<>();
        for (JpaColumnMapping mapping : mappings) {
            DdlColumn column = table.findColumn(mapping.name()).orElse(null);
            if (column == null) {
                violations.add(missingMessage(mapping));
                continue;
            }
            if (!column.nullable() && mapping.nullable()) {
                violations.add("the DDL declares %s NOT NULL, so the mapping cannot be nullable"
                        .formatted(mapping.name()));
            }
        }
        return List.copyOf(violations);
    }

    // The mapped columns whose type, length, precision or scale do not match the DDL. A column
    // the DDL does not have is reported as missing instead of being dereferenced.
    public List<String> typeViolations(List<JpaColumnMapping> mappings) {
        List<String> violations = new ArrayList<>();
        for (JpaColumnMapping mapping : mappings) {
            DdlColumn column = table.findColumn(mapping.name()).orElse(null);
            if (column == null) {
                violations.add(missingMessage(mapping));
                continue;
            }
            violations.addAll(typeViolationsOf(mapping, column));
        }
        return List.copyOf(violations);
    }

    private List<String> typeViolationsOf(JpaColumnMapping mapping, DdlColumn column) {
        List<String> violations = new ArrayList<>();
        switch (column.type()) {
            case "char", "varchar", "nvarchar" -> {
                if (mapping.javaType() != String.class) {
                    violations.add("%s is a %s column in the DDL, but the mapping declares %s"
                            .formatted(mapping.name(), column.type(), mapping.javaType().getName()));
                }
                int expectedLength = column.max() ? MAX_COLUMN_LENGTH : column.length();
                if (mapping.length() != expectedLength) {
                    violations.add("%s is %s(%d) in the DDL, but the mapping declares length=%d"
                            .formatted(mapping.name(), column.type(), expectedLength, mapping.length()));
                }
            }
            case "numeric", "decimal" -> {
                if (column.scale() > 0) {
                    if (mapping.javaType() != BigDecimal.class) {
                        violations.add("%s is a %s(%d,%d) column in the DDL, but the mapping declares %s"
                                .formatted(mapping.name(), column.type(), column.precision(), column.scale(),
                                        mapping.javaType().getName()));
                    }
                } else if (!isIntegral(mapping.javaType()) && mapping.javaType() != BigDecimal.class) {
                    violations.add("%s is an integral %s column in the DDL, but the mapping declares %s"
                            .formatted(mapping.name(), column.type(), mapping.javaType().getName()));
                }
                if (mapping.precision() > 0 && mapping.precision() != column.precision()) {
                    violations.add("%s is %s(%d,%d) in the DDL, but the mapping declares precision=%d, scale=%d"
                            .formatted(mapping.name(), column.type(), column.precision(), column.scale(),
                                    mapping.precision(), mapping.scale()));
                }
                if (mapping.scale() != column.scale()) {
                    violations.add("%s is %s(%d,%d) in the DDL, but the mapping declares precision=%d, scale=%d"
                            .formatted(mapping.name(), column.type(), column.precision(), column.scale(),
                                    mapping.precision(), mapping.scale()));
                }
            }
            case "int" -> {
                if (!isIntegral(mapping.javaType())) {
                    violations.add("%s is an int column in the DDL, but the mapping declares %s"
                            .formatted(mapping.name(), mapping.javaType().getName()));
                }
            }
            case "datetime" -> {
                if (mapping.javaType() != LocalDateTime.class) {
                    violations.add("%s is a datetime column in the DDL, but the mapping declares %s"
                            .formatted(mapping.name(), mapping.javaType().getName()));
                }
            }
            case "bit" -> {
                if (mapping.javaType() != Boolean.class && mapping.javaType() != boolean.class) {
                    violations.add("%s is a bit column in the DDL, but the mapping declares %s"
                            .formatted(mapping.name(), mapping.javaType().getName()));
                }
            }
            default -> throw new IllegalStateException(
                    "unsupported DDL type for the mapped column " + mapping.name() + ": " + column.type());
        }
        return violations;
    }

    private static boolean isIntegral(Class<?> javaType) {
        return javaType == Integer.class || javaType == int.class
                || javaType == Long.class || javaType == long.class;
    }

    private static String missingMessage(JpaColumnMapping mapping) {
        return "the mapped column %s must exist in the DDL".formatted(mapping.name());
    }
}
