package com.digalco.erp.shared.infrastructure.external.wingest.postalcodes.entity;

import com.digalco.erp.shared.infrastructure.external.wingest.converter.TrimmedStringConverter;
import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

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
