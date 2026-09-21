/**
 * JPA {@link jakarta.persistence.AttributeConverter}s for Wingest
 * column-shape quirks. Lives in {@code external/wingest/converter/} per
 * ADR-004 §2.2 + ADR-005 §2(b).
 *
 * <p>Today: {@link TrimmedStringConverter} — trims whitespace on read AND
 * write for {@code char(N)} columns whose values arrive padded with spaces
 * from the JDBC driver.
 *
 * <p>Future adapters (sqlpyme, etc.) get their own {@code converter/}
 * package with their own column-shape normalisations.
 */
package com.digalco.erp.shared.infrastructure.external.wingest.converter;
