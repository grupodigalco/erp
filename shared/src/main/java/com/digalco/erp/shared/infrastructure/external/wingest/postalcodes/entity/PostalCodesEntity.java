package com.digalco.erp.shared.infrastructure.external.wingest.postalcodes.entity;

import com.digalco.erp.shared.infrastructure.external.wingest.converter.TrimmedStringConverter;
import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * JPA mirror of the Wingest SQL Server {@code poblacio} table &mdash; five
 * mapped columns. Lives in
 * {@code shared/infrastructure/external/wingest/postalcodes/entity/} per ADR-005 §2(b):
 * the entity's column names mirror the Wingest DDL verbatim, and the entity
 * is adapter-specific because the column-shape decisions (char vs varchar,
 * the trim converter) live here.
 *
 * <h2>Column map</h2>
 *
 * <table>
 *   <caption>Column mappings</caption>
 *   <tr><th>DDL</th><th>Java field</th><th>Type</th><th>Annotation</th></tr>
 *   <tr><td>{@code CODPOS char(10)} (PK)</td><td>{@code codpos}</td>
 *       <td>{@code String}</td>
 *       <td>{@code @Id}, {@code @Column(length=10)}, {@code @Convert(TrimmedStringConverter)}</td></tr>
 *   <tr><td>{@code POB varchar(N)}</td><td>{@code pob}</td>
 *       <td>{@code String}</td><td>{@code @Column}</td></tr>
 *   <tr><td>{@code PROV varchar(N)}</td><td>{@code prov}</td>
 *       <td>{@code String}</td><td>{@code @Column}</td></tr>
 *   <tr><td>{@code PAIS varchar(N)}</td><td>{@code pais}</td>
 *       <td>{@code String}</td><td>{@code @Column} (no trim &mdash; varchar)</td></tr>
 *   <tr><td>{@code CODPAIS char(3)}</td><td>{@code codpais}</td>
 *       <td>{@code String}</td>
 *       <td>{@code @Column(length=3)}, {@code @Convert(TrimmedStringConverter)}</td></tr>
 * </table>
 *
 * <h2>Annotation conventions</h2>
 *
 * <ul>
 *   <li>{@code @Id} only on {@code CODPOS} (natural PK). No
 *       {@code @GeneratedValue} &mdash; upstream supplies the postal code.
 *       JPA does NOT allow {@code @Convert} on a field annotated
 *       {@code @Id}, so the {@code codpos} field is read raw; the
 *       {@code PostalCodesEntityMapper.toDomain} method (T-C4b) trims defensively
 *       as the second layer (per design §6.4: trim at TWO layers).</li>
 *   <li>{@code @Convert(TrimmedStringConverter)} on every other
 *       {@code char(N)} field ({@code codpais}). Varchar fields MUST NOT
 *       have {@code @Convert}.</li>
 * </ul>
 *
 * <h2>Excluded columns (3)</h2>
 *
 * The following DDL columns are NOT mapped to Java fields and MUST NOT
 * appear in generated INSERT/UPDATE SQL (verified by
 * {@code PostalCodesEntityMappingIT#excludedColumnsAbsentFromGeneratedSQL}):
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
 * The 10 IT scenarios in {@code PostalCodesEntityMappingIT} use H2 in
 * {@code MODE=MSSQLServer} via the test profile in
 * {@code shared/src/test/resources/application-test.yml}. The H2 collation
 * differs from MSSQL {@code Modern_Spanish_CI_AS}; per design §10.2 the
 * adapter queries in T-C5 normalise at the SQL boundary
 * ({@code WHERE UPPER(codpais) = UPPER(:codpais)}) so the lookup is
 * collation-independent.
 */
@Entity
@Table(name = "poblacio")
public class PostalCodesEntity {

    public PostalCodesEntity() {
        // Hibernate requires a no-arg constructor. Initialise char(N) fields
        // to "" (the converter trims "" to "" on write — the safe default).
        this.codpos = "";
        this.pob = "";
        this.prov = "";
        this.pais = "";
        this.codpais = "";
    }

    @Id
    @Column(name = "CODPOS", length = 10, nullable = false)
    private String codpos;

    @Column(name = "POB")
    private String pob;

    @Column(name = "PROV")
    private String prov;

    @Column(name = "PAIS")
    private String pais;

    @Column(name = "CODPAIS", length = 3, nullable = false)
    @Convert(converter = TrimmedStringConverter.class)
    private String codpais;

    public String getCodpos() {
        return codpos;
    }

    public void setCodpos(String codpos) {
        this.codpos = codpos;
    }

    public String getPob() {
        return pob;
    }

    public void setPob(String pob) {
        this.pob = pob;
    }

    public String getProv() {
        return prov;
    }

    public void setProv(String prov) {
        this.prov = prov;
    }

    public String getCountry() {
        return pais;
    }

    public void setCountry(String pais) {
        this.pais = pais;
    }

    public String getCodpais() {
        return codpais;
    }

    public void setCodpais(String codpais) {
        this.codpais = codpais;
    }
}
