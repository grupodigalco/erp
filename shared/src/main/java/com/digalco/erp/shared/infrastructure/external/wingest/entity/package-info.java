/**
 * JPA mirrors of Wingest SQL Server tables for the {@code shared/} module's
 * cross-module lookup capabilities.
 *
 * <p>Lives under {@code external/wingest/entity/} per ADR-004 §2.2 +
 * ADR-005 §2(b): the entity's column names mirror the Wingest DDL verbatim
 * (e.g. {@code CODPOS}, {@code POB}, {@code PROV}, {@code PAIS},
 * {@code CODPAIS}); the entity belongs to the Wingest adapter, not to a
 * generic persistence layer.
 *
 * <h2>Conventions (mirrored from {@code customer/infrastructure/external/wingest/entity})</h2>
 *
 * <ul>
 *   <li><b>Plain class, no Lombok.</b> JPA requires a public no-arg
 *       constructor and non-final fields.</li>
 *   <li><b>{@code char(N)} trim via {@code AttributeConverter}.</b> Apply
 *       {@code TrimmedStringConverter} per-field via {@code @Convert} on
 *       every {@code char(N)} column; varchars MUST NOT trigger the trim.
 *       Per-field, NOT {@code autoApply = true}.</li>
 *   <li><b>{@code @Id} only on the natural PK column.</b> No
 *       {@code @GeneratedValue} &mdash; Datom / upstream supplies the
 *       natural identifier.</li>
 *   <li><b>Safe-default constructor.</b> Hibernate needs a no-arg
 *       constructor; initialise {@code char(N)} fields to {@code ""}
 *       (the converter trims to {@code ""} on write — the
 *       "no value yet" sentinel).</li>
 *   <li><b>Excluded columns documented in entity javadoc.</b> Any DDL
 *       columns the entity deliberately omits are listed in the class-level
 *       javadoc with the reason.</li>
 * </ul>
 */
package com.digalco.erp.shared.infrastructure.external.wingest.entity;
