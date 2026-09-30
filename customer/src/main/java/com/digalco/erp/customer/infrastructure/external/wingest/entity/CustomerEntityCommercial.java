package com.digalco.erp.customer.infrastructure.external.wingest.entity;

import com.digalco.erp.customer.infrastructure.external.wingest.converter.TrimmedStringConverter;
import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Embeddable;

import java.math.BigDecimal;

/**
 * @Embeddable that groups the columns of {@link CustomerEntity} populated
 * from the domain {@code CustomerCommercial} VO. Lives next to the entity
 * for the same locality reason as {@link CustomerEntityIdentification}.
 *
 * <h2>Payment columns have moved out</h2>
 *
 * The three payment-method columns ({@code FORPAG}, {@code DIAPAG1},
 * {@code DIAPAG2}) used to live here. They have been extracted into
 * {@link CustomerEntityPaymentMethod} (extracted from the previous
 * commercial record) because they form a tighter concept — "how this
 * customer pays" — and because the size cap on the days list is an
 * ERP-specific concern enforced in the adapter. This embeddable now
 * covers the remaining {@code CustomerCommercial} attributes only.
 *
 * <h2>Field mapping (domain → entity)</h2>
 *
 * <ul>
 *   <li>{@code billingType} → {@code tipfac} (enum → 2-char code)</li>
 *   <li>{@code creditRisk.value()} → {@code riecon};
 *       {@code creditRisk.value() > 0} → {@code conrie}</li>
 *   <li>{@code customerType} + identification fields → {@code tipcli}
 *       (multi-branch policy; see {@code CustomerEntityMapper.resolveTipcli})</li>
 *   <li>{@code agent} → {@code codrep} (4 known agents + default; case-insensitive)</li>
 *   <li>{@code shippingService} (override) | {@code transportType} → {@code tippor}</li>
 * </ul>
 *
 * <h2>DDL parity</h2>
 *
 * Each field carries the same {@code @Column} declaration that the entity
 * had before the split — column name, nullability, length / precision /
 * scale are preserved verbatim. Hibernate flattens this embeddable into the
 * parent's table ({@code clientes}) on INSERT, UPDATE and SELECT.
 */
@Embeddable
public class CustomerEntityCommercial {

    @Convert(converter = TrimmedStringConverter.class)
    @Column(name = "TIPFAC", nullable = false, length = 2)
    private String tipfac;

    @Column(name = "RIECON", nullable = false, precision = 19, scale = 6)
    private BigDecimal riecon;

    @Column(name = "CONRIE", nullable = false)
    private boolean conrie;

    @Convert(converter = TrimmedStringConverter.class)
    @Column(name = "TIPCLI", nullable = false, length = 5)
    private String tipcli;

    @Column(name = "CODREP", nullable = false, precision = 7, scale = 0)
    private Integer codrep;

    @Column(name = "TIPPOR", nullable = false, length = 75)
    private String tippor;

    public CustomerEntityCommercial() {
        // DDL defaults (all columns NOT NULL).
        this.tipfac = "";
        this.riecon = BigDecimal.ZERO;
        this.conrie = false;
        this.tipcli = "";
        this.codrep = 0;
        this.tippor = "";
    }

    public String getTipfac() { return tipfac; }
    public void setTipfac(String tipfac) { this.tipfac = tipfac; }

    public BigDecimal getRiecon() { return riecon; }
    public void setRiecon(BigDecimal riecon) { this.riecon = riecon; }

    public boolean isConrie() { return conrie; }
    public void setConrie(boolean conrie) { this.conrie = conrie; }

    public String getTipcli() { return tipcli; }
    public void setTipcli(String tipcli) { this.tipcli = tipcli; }

    public Integer getCodrep() { return codrep; }
    public void setCodrep(Integer codrep) { this.codrep = codrep; }

    public String getTippor() { return tippor; }
    public void setTippor(String tippor) { this.tippor = tippor; }
}
