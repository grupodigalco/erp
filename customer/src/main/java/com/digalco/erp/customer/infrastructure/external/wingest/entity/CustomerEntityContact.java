package com.digalco.erp.customer.infrastructure.external.wingest.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Embeddable;

import com.digalco.erp.customer.infrastructure.external.wingest.converter.TrimmedStringConverter;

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
