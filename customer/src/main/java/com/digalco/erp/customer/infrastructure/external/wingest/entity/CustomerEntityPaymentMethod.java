package com.digalco.erp.customer.infrastructure.external.wingest.entity;

import com.digalco.erp.customer.infrastructure.external.wingest.converter.TrimmedStringConverter;
import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Embeddable;

/**
 * @Embeddable that groups the payment-method columns of
 * {@link CustomerEntity}: the Wingest payment-method code
 * ({@code FORPAG}, char(2)), the two fixed payment-day columns
 * ({@code DIAPAG1}, {@code DIAPAG2}), and the installment-schedule pair
 * ({@code PRIPAG} — day gap between installments, {@code NUMPAG} —
 * total number of installments).
 * <p>
 * Lives separately from {@link CustomerEntityCommercial} because the
 * five columns here are populated from the {@code CustomerPaymentMethod}
 * VO (extracted from the previous commercial record) and because the
 * size cap on {@code DIAPAG*} is an ERP-specific concern enforced in
 * the adapter — the mapper itself just trusts the resolver.
 * <p>
 * The installment-schedule columns ({@code PRIPAG}, {@code NUMPAG})
 * were previously declared on {@link CustomerEntityOthersFields};
 * they were moved here to keep every column sourced from
 * {@code CustomerPaymentMethod} in a single embeddable. The
 * {@code ENTPAG} column (delivery / entry day gap) remains on
 * {@code CustomerEntityOthersFields} because it is not modelled in
 * the domain today.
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

    @Column(name = "PRIPAG", nullable = false, precision = 3, scale = 0)
    private Integer pripag;

    @Column(name = "NUMPAG", nullable = false, precision = 3, scale = 0)
    private Integer numpag;

    public CustomerEntityPaymentMethod() {
        // DDL defaults.
        this.forpag = "";
        this.diapag1 = 0;
        this.diapag2 = 0;
        this.pripag = 0;
        this.numpag = 0;
    }

    public String getForpag() { return forpag; }
    public void setForpag(String forpag) { this.forpag = forpag; }

    public Integer getDiapag1() { return diapag1; }
    public void setDiapag1(Integer diapag1) { this.diapag1 = diapag1; }

    public Integer getDiapag2() { return diapag2; }
    public void setDiapag2(Integer diapag2) { this.diapag2 = diapag2; }

    public Integer getPripag() { return pripag; }
    public void setPripag(Integer pripag) { this.pripag = pripag; }

    public Integer getNumpag() { return numpag; }
    public void setNumpag(Integer numpag) { this.numpag = numpag; }
}
