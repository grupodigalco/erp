/**
 * JPA mirror of the Wingest SQL Server {@code clientes} table.
 *
 * <p>The entity lives inside the Wingest adapter package
 * ({@code external/wingest/entity/}) — NOT under a generic
 * {@code infrastructure.persistence} tree — because:
 *
 * <ul>
 *   <li>ADR-004 §2.2 mandates adapter-specific package structure:
 *       {@code infrastructure/external/<erp>/{adapter, config, exception, mapper, entity}/}.</li>
 *   <li>ADR-004 §2.6 explicitly REMOVED the
 *       {@code infrastructure/persistence/} tree from the customer module
 *       (commit {@code d67909f}).</li>
 *   <li>The entity's column names mirror the Wingest DDL verbatim (e.g.,
 *       {@code CODCLI}, {@code CIF}, {@code MANDATOFECFIR}); the entity
 *       belongs to the Wingest adapter, not to a generic persistence layer.</li>
 *   <li>When {@code sqlpyme} (the other adapter) is added later, its entity
 *       will live under {@code external/sqlpyme/entity/} — the parallel
 *       tree makes the separation explicit.</li>
 * </ul>
 *
 * <h2>Conventions inherited by future adapters</h2>
 *
 * <p>These conventions are established by this change and SHOULD be followed
 * by future adapter entities (provider, catalog, sales, purchasing) to keep
 * the codebase consistent:
 *
 * <ol>
 *   <li><b>Plain class, no Lombok.</b> JPA requires a public no-arg constructor
 *       and non-final fields; Hibernate enhances the class at runtime. Records
 *       and Lombok-generated code are incompatible with this constraint.</li>
 *   <li><b>Char(N) trim via {@code AttributeConverter}.</b> Use
 *       {@code TrimmedStringConverter} (in this same adapter's
 *       {@code converter/} package) on every {@code char(N)} column; varchars
 *       MUST NOT trigger the trim. Per-field {@code @Convert}, NOT
 *       {@code autoApply = true}.</li>
 *   <li><b>Java types.</b>
 *       <ul>
 *         <li>{@code numeric(N,0)} with N &le; 9 &rarr; {@code Integer}</li>
 *         <li>{@code numeric(N,0)} with N &ge; 10 &rarr; {@code Long}</li>
 *         <li>{@code numeric(N,M)} with M &gt; 0 &rarr; {@code BigDecimal}
 *             (precision/scale declared explicitly)</li>
 *         <li>{@code bit} &rarr; {@code boolean} primitive</li>
 *         <li>{@code char}/{@code varchar}/{@code varchar(MAX)} &rarr; {@code String}</li>
 *         <li>{@code datetime} &rarr; {@code LocalDateTime}</li>
 *         <li>{@code int} &rarr; {@code Integer}</li>
 *       </ul></li>
 *   <li><b>No {@code @Enumerated}.</b> Enum-typed columns are stored as
 *       {@code String}; the deferred {@code CustomerEntityMapper} (in
 *       {@code wingest-customer-adapter}) owns the enum &harr; String conversion.
 *       This keeps the entity dumb and the mapper unit-testable without JPA.</li>
 *   <li><b>No {@code @Embeddable} nested classes.</b> One flat class with
 *       {@code // ====} comment-region markers, one block per logical region
 *       (identification, address, contact, etc.). The Customer domain
 *       already owns the grouping via value objects; duplicating it in JPA
 *       {@code @Embeddable}s is over-engineering for a single entity.</li>
 *   <li><b>{@code @Id} only on the natural PK column.</b> No
 *       {@code @GeneratedValue} &mdash; Datom supplies the natural identifier.</li>
 *   <li><b>Datetime interpretation B (engram #507):</b> the bridge is NEVER a
 *       passive consumer; it always sets explicit values from Java. The
 *       constructor sets safe defaults for all datetime fields. NO
 *       {@code @Generated(INSERT)}, NO {@code @ColumnDefault}. The
 *       {@code comts} field additionally carries {@code @UpdateTimestamp}
 *       (Hibernate overwrites it on UPDATE).</li>
 *   <li><b>Excluded columns documented in entity javadoc.</b> Any DDL
 *       columns the entity deliberately omits (e.g., {@code IDRECNO},
 *       {@code UTS}, {@code CODTIP} for this entity) are listed in the
 *       class-level javadoc with the reason for exclusion.</li>
 * </ol>
 *
 * <h2>Future changes</h2>
 *
 * <p>The adapter class {@code WingestCustomerGateway} now exists under
 * {@code external/wingest/adapter/} with a placeholder body (gated by
 * {@code @ConditionalOnProperty(name = "erp.customer.adapter",
 * havingValue = "wingest")}). The JDBC implementation, the mapper
 * ({@code CustomerEntityMapper}), the DataSource configuration
 * ({@code WingestDataSourceConfig} + {@code WingestProperties}), and the
 * production {@code application-wingest.yml} all live in the
 * <b>wingest-customer-adapter</b> change (separate SDD change). This
 * {@code customer_entity} change is intentionally entity-only.
 */
package com.digalco.erp.customer.infrastructure.external.wingest.entity;