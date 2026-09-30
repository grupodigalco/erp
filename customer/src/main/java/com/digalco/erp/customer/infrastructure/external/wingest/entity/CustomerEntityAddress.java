package com.digalco.erp.customer.infrastructure.external.wingest.entity;

import com.digalco.erp.customer.infrastructure.external.wingest.converter.TrimmedStringConverter;
import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Embeddable;

/**
 * @Embeddable that groups the address-side columns of {@link CustomerEntity}
 * populated from {@code CustomerAddress} (street fields + city + postal
 * code) plus the postal-code-lookup-derived columns ({@code pob},
 * {@code codpais}, {@code estado}, {@code pais}) and the cross-component
 * {@code usuprop} free-form text column.
 *
 * <h2>Why these columns live together even though their sources differ</h2>
 *
 * Six of the eight columns are sourced from a single {@link
 * com.digalco.erp.shared.infrastructure.external.projection.PostalCodeProjection}
 * — the resolution of that projection is handled by the adapter (option
 * B architecture); the mapper just consumes the result. Grouping them
 * with the domain-VO-derived columns keeps the address's "coherence" in
 * one place: any reader inspecting the embeddable sees the entire
 * address-side contract at a glance.
 *
 * <p>{@code usuprop} is the only cross-component field: line 1 mixes the
 * {@code identification.legalName} (Identification side) with the address
 * composite. The embeddable holds the column nonetheless because its
 * populated content is overwhelmingly address-shaped.
 *
 * <h2>Field mapping (domain → entity)</h2>
 *
 * <ul>
 *   <li>{@code concatStreet(type, name, number, floor, apartment)} → {@code cal1}</li>
 *   <li>{@code city} → {@code cal2}</li>
 *   <li>{@code postalCode} → {@code codpos}</li>
 *   <li>{@code projection.city()} → {@code pob}</li>
 *   <li>{@code projection.countryCode()} → {@code codpais} (alpha-2 → phone prefix)</li>
 *   <li>{@code projection.province()} → {@code estado}</li>
 *   <li>{@code projection.country()} → {@code pais}</li>
 *   <li>{@code buildUsuprop(legalName, cal1, line3, line4)} → {@code usuprop}</li>
 * </ul>
 *
 * <h2>DDL parity</h2>
 *
 * Each field carries the same {@code @Column} declaration that the entity
 * had before the split — column name, nullability, length and
 * {@code @Convert(TrimmedStringConverter.class)} on the appropriate
 * {@code char(N)} columns are preserved verbatim. Hibernate flattens this
 * embeddable into the parent's table ({@code clientes}) on INSERT, UPDATE
 * and SELECT.
 */
@Embeddable
public class CustomerEntityAddress {

    @Convert(converter = TrimmedStringConverter.class)
    @Column(name = "CAL1", nullable = false, length = 100)
    private String cal1;

    @Column(name = "CAL2", nullable = false, length = 100)
    private String cal2;

    @Convert(converter = TrimmedStringConverter.class)
    @Column(name = "CODPOS", nullable = false, length = 10)
    private String codpos;

    @Column(name = "POB", nullable = false, length = 50)
    private String pob;

    @Column(name = "CODPAIS", nullable = false)
    private Integer codpais;

    @Column(name = "ESTADO", nullable = false, length = 25)
    private String estado;

    @Column(name = "PAIS", nullable = false, length = 25)
    private String pais;

    @Column(name = "USUPROP", nullable = false, length = 1048576)
    private String usuprop;

    public CustomerEntityAddress() {
        // DDL defaults.
        this.cal1 = "";
        this.cal2 = "";
        this.codpos = "";
        this.pob = "";
        this.codpais = 0;          // DDL: CODPAIS int DEFAULT 0
        this.estado = "";
        this.pais = "";
        this.usuprop = "";
    }

    public String getCal1() { return cal1; }
    public void setCal1(String cal1) { this.cal1 = cal1; }

    public String getCal2() { return cal2; }
    public void setCal2(String cal2) { this.cal2 = cal2; }

    public String getCodpos() { return codpos; }
    public void setCodpos(String codpos) { this.codpos = codpos; }

    public String getPob() { return pob; }
    public void setPob(String pob) { this.pob = pob; }

    public Integer getCodpais() { return codpais; }
    public void setCodpais(Integer codpais) { this.codpais = codpais; }

    public String getEstado() { return estado; }
    public void setEstado(String estado) { this.estado = estado; }

    public String getPais() { return pais; }
    public void setPais(String pais) { this.pais = pais; }

    public String getUsuprop() { return usuprop; }
    public void setUsuprop(String usuprop) { this.usuprop = usuprop; }
}
