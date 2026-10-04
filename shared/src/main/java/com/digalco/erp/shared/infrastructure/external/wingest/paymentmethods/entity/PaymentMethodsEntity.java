package com.digalco.erp.shared.infrastructure.external.wingest.paymentmethods.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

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
