package com.digalco.erp.shared.infrastructure.erp.wingest.categories.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "familia")
public class FamilyEntity {

    public FamilyEntity() {
        // Hibernate requires a no-arg constructor. Initialise the char(N)
        // fields to "" (the safe default) so a partially built row never
        // writes null into a NOT NULL column.
        this.codfam = "";
        this.des = "";
        this.desadi = "";
    }

    @Id
    @Column(name = "CODFAM", length = 5, nullable = false)
    private String codfam;

    @Column(name = "DES", length = 30, nullable = false)
    private String des;

    @Column(name = "DESADI", length = 1048576, nullable = false)
    private String desadi;

    public String getCodfam() {
        return codfam;
    }

    public void setCodfam(String codfam) {
        this.codfam = codfam;
    }

    public String getDes() {
        return des;
    }

    public void setDes(String des) {
        this.des = des;
    }

    public String getDesadi() {
        return desadi;
    }

    public void setDesadi(String desadi) {
        this.desadi = desadi;
    }
}
