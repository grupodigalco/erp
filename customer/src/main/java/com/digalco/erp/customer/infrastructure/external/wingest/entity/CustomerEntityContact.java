package com.digalco.erp.customer.infrastructure.external.wingest.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Embeddable;

import com.digalco.erp.customer.infrastructure.external.wingest.converter.TrimmedStringConverter;

/**
 * @Embeddable that groups the columns of {@link CustomerEntity} populated
 * from the domain {@code CustomerContact} VO. Lives next to the entity
 * for the same locality reason as {@link CustomerEntityIdentification} and
 * {@link CustomerEntityCommercial}.
 *
 * <h2>Why the columns are split across 2 regions of the owning entity</h2>
 *
 * The Wingest {@code clientes} table organises its 163 columns by
 * functional region (phone-fax-email, person-login, …). Mapping them by
 * domain component (Contact) means the embeddable's fields live in
 * DIFFERENT regions of the parent — Hibernate flattens them back onto
 * {@code clientes} regardless.
 *
 * <h2>Field mapping (domain → entity)</h2>
 *
 * <ul>
 *   <li>{@code phone.localNumber()} → {@code tel1} — only the local
 *       subscriber digits, no international prefix. The country lives in
 *       {@code codpais}/{@code pais} via the Address phase; the prefix
 *       is intentionally dropped to avoid size overflow when downstream
 *       transportistas concatenate the billing address with the phone in
 *       a single fixed-width field. See
 *       {@link com.digalco.erp.customer.infrastructure.external.wingest.mapper.CustomerEntityMapper#applyContact}.</li>
 *   <li>{@code email.value()} → {@code email}</li>
 *   <li>{@code contactPersonFirstName + contactPersonLastName}
 *       → {@code percon} (see {@code CustomerEntityMapper.concatContactName}
 *       for the null-safe concatenation rule).</li>
 * </ul>
 *
 * <h2>DDL parity</h2>
 *
 * Each field carries the same {@code @Column} declaration that the entity
 * had before the split — column name, nullability, length and
 * {@code @Convert(TrimmedStringConverter.class)} (per REQ-CE-006) are
 * preserved verbatim. Hibernate flattens this embeddable into the
 * parent's table ({@code clientes}) on INSERT, UPDATE and SELECT.
 */
@Embeddable
public class CustomerEntityContact {

    @Convert(converter = TrimmedStringConverter.class)
    @Column(name = "TEL1", nullable = false, length = 20)
    private String tel1;

    @Column(name = "EMAIL", nullable = false, length = 100)
    private String email;

    @Column(name = "PERCON", nullable = false, length = 50)
    private String percon;

    public CustomerEntityContact() {
        // DDL defaults.
        this.tel1 = "";
        this.email = "";
        this.percon = "";
    }

    public String getTel1() { return tel1; }
    public void setTel1(String tel1) { this.tel1 = tel1; }

    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }

    public String getPercon() { return percon; }
    public void setPercon(String percon) { this.percon = percon; }
}
