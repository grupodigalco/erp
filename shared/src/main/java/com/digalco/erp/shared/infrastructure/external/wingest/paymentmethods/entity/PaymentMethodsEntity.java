package com.digalco.erp.shared.infrastructure.external.wingest.paymentmethods.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * JPA mirror of the Wingest SQL Server {@code forpag} table &mdash; three
 * mapped columns. Lives in
 * {@code shared/infrastructure/external/wingest/paymentmethods/entity/} per
 * ADR-005 §2(b) + AGENTS.md §2.1: the entity's column names mirror the
 * Wingest DDL verbatim, and the entity is adapter-specific because the
 * column-shape decisions (char vs varchar, the trim converter) live here.
 *
 * <h2>Column map</h2>
 *
 * <table>
 *   <caption>Column mappings</caption>
 *   <tr><th>DDL</th><th>Java field</th><th>Type</th><th>Annotation</th></tr>
 *   <tr><td>{@code FORPAG char(2)} (PK)</td><td>{@code forpag}</td>
 *       <td>{@code String}</td>
 *       <td>{@code @Id}, {@code @Column(name="FORPAG", length=2, nullable=false)}</td></tr>
 *   <tr><td>{@code DES varchar(100)}</td><td>{@code des}</td>
 *       <td>{@code String}</td><td>{@code @Column(name="DES", length=100, nullable=false)}</td></tr>
 *   <tr><td>{@code RECIMP bit}</td><td>{@code recimp}</td>
 *       <td>{@code boolean}</td><td>{@code @Column(name="RECIMP", nullable=false)}</td></tr>
 * </table>
 *
 * <h2>Annotation conventions</h2>
 *
 * <ul>
 *   <li>{@code @Id} only on {@code FORPAG} (natural PK). No
 *       {@code @GeneratedValue} &mdash; Datom supplies the value when it
 *       lands in the bridge.</li>
 *   <li>{@code FORPAG} does NOT carry {@code @Convert(TrimmedStringConverter.class)}
 *       because JPA forbids {@code @Convert} on {@code @Id}-annotated fields
 *       (Hibernate 7.4 enforces this with
 *       {@code 'AttributeConverter' not allowed for attribute ... annotated
 *       '@jakarta.persistence.Id'}). Trim therefore happens at two layers:
 *       <ol>
 *         <li>Hibernate's default {@code StringType} trims trailing spaces
 *             from {@code char(N)} columns on read (verified end-to-end by
 *             {@code PaymentMethodsEntityMappingIT#mapsForpagPkThroughTrimmedStringConverter}).</li>
 *         <li>The mapper (WT-PML-2 / {@code PaymentMethodsEntityMapper})
 *             trims defensively as the second layer, mirroring the
 *             {@code PostalCodesEntity} precedent.</li>
 *       </ol>
 *   </li>
 *   <li>{@code DES} is {@code varchar(100)} &mdash; no
 *       {@code @Convert(TrimmedStringConverter)} on varchar fields (mirror
 *       P-&sect;6.1 postal-codes precedent).</li>
 *   <li>{@code RECIMP} is {@code bit} in MSSQL; Hibernate's default
 *       {@code boolean} mapping handles the conversion on H2
 *       {@code MODE=MSSQLServer} (verified by
 *       {@code PaymentMethodsEntityMappingIT#recimpTrueAndFalseRoundTrip}).</li>
 * </ul>
 *
 * <h2>Excluded columns (3) per REQ-PML-7</h2>
 *
 * The following DDL columns are NOT mapped to Java fields and MUST NOT
 * appear in generated INSERT/UPDATE SQL (verified by
 * {@code PaymentMethodsEntityMappingIT#mappedColumnsAreExactlyTheThreeOfInterest}):
 *
 * <ul>
 *   <li>{@code TS} &mdash; {@code timestamp} (SQL Server {@code rowversion})
 *       &mdash; binary; no clean Java representation.</li>
 *   <li>{@code IDRECNO} &mdash; {@code int IDENTITY(1,1)} &mdash; Wingest
 *       internal surrogate key; the bridge never queries it.</li>
 *   <li>{@code uts} &mdash; audit timestamp column; not consumed by the
 *       lookup.</li>
 * </ul>
 *
 * <h2>Test profile (H2 in-memory)</h2>
 *
 * The 5 IT scenarios in {@code PaymentMethodsEntityMappingIT} use H2 in
 * {@code MODE=MSSQLServer} via the test profile in
 * {@code shared/src/test/resources/application-test.yml}, byte-for-byte
 * reused from the postal-codes precedent.
 */
@Entity
@Table(name = "forpag")
public class PaymentMethodsEntity {

    public PaymentMethodsEntity() {
        // Hibernate requires a no-arg constructor. Initialise char(N) fields
        // to "" (the converter trims "" to "" on write — the safe default).
        this.forpag = "";
        this.des = "";
        this.recimp = false;
    }

    @Id
    @Column(name = "FORPAG", length = 2, nullable = false)
    private String forpag;

    @Column(name = "DES", length = 100, nullable = false)
    private String des;

    @Column(name = "RECIMP", nullable = false)
    private boolean recimp;

    public String getForpag() {
        return forpag;
    }

    public void setForpag(String forpag) {
        this.forpag = forpag;
    }

    public String getDes() {
        return des;
    }

    public void setDes(String des) {
        this.des = des;
    }

    public boolean isRecimp() {
        return recimp;
    }

    public void setRecimp(boolean recimp) {
        this.recimp = recimp;
    }
}
