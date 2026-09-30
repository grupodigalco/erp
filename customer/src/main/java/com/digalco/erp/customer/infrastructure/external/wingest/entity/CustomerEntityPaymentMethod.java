package com.digalco.erp.customer.infrastructure.external.wingest.entity;

import com.digalco.erp.customer.infrastructure.external.wingest.converter.TrimmedStringConverter;
import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Embeddable;

/**
 * @Embeddable that groups the payment-method columns of
 * {@link CustomerEntity}: the Wingest payment-method code
 * ({@code FORPAG}, char(2)) and the two fixed payment-day columns
 * ({@code DIAPAG1}, {@code DIAPAG2}).
 * <p>
 * Lives separately from {@link CustomerEntityCommercial} because the
 * three columns here are populated from the new
 * {@code CustomerPaymentMethod} VO (extracted from the previous
 * commercial record) and because the size cap on {@code DIAPAG*} is an
 * ERP-specific concern enforced in the adapter — the mapper itself
 * just trusts the resolver.
 * <h2>DDL parity</h2>
 * Same column names, nullability, length/precision/scale and
 * {@code @Convert(TrimmedStringConverter.class)} treatment as the
 * owning entity's original declarations. Hibernate flattens this
 * embeddable into the parent's table ({@code clientes}) on INSERT,
 * UPDATE and SELECT.
 */
@Embeddable
public class CustomerEntityPaymentMethod {

    @Convert(converter = TrimmedStringConverter.class)
    @Column(name = "FORPAG", nullable = false, length = 2)
    private String forpag;

    @Column(name = "DIAPAG1", nullable = false, precision = 2, scale = 0)
    private Integer diapag1;

    @Column(name = "DIAPAG2", nullable = false, precision = 2, scale = 0)
    private Integer diapag2;

    public CustomerEntityPaymentMethod() {
        // DDL defaults.
        this.forpag = "";
        this.diapag1 = 0;
        this.diapag2 = 0;
    }

    public String getForpag() { return forpag; }
    public void setForpag(String forpag) { this.forpag = forpag; }

    public Integer getDiapag1() { return diapag1; }
    public void setDiapag1(Integer diapag1) { this.diapag1 = diapag1; }

    public Integer getDiapag2() { return diapag2; }
    public void setDiapag2(Integer diapag2) { this.diapag2 = diapag2; }
}
