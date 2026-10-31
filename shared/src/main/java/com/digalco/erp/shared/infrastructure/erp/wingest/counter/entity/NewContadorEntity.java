package com.digalco.erp.shared.infrastructure.erp.wingest.counter.entity;

import com.digalco.erp.shared.infrastructure.erp.wingest.converter.TrimmedStringConverter;
import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

@Entity
@Table(name = "newcontador")
public class NewContadorEntity {

    public NewContadorEntity() {
        // Hibernate requires a no-arg constructor. Initialise char(N) fields
        // to "" (the converter trims "" to "" on write — the safe default)
        // and numeric fields to their DDL default.
        this.numero = 0L;       // DDL: NUMERO numeric(19,0) DEFAULT 0
        this.modificadoPor = "";
    }

    public NewContadorEntity(NewContadorEntityId id, long numero, String modificadoPor) {
        this.id = id;
        this.numero = numero;
        this.modificadoPor = modificadoPor;
        this.idrecno = null;
    }

    @EmbeddedId
    private NewContadorEntityId id;

    @Column(name = "NUMERO", nullable = false, precision = 19, scale = 0)
    private long numero;

    @Column(name = "MODIFICADOPOR", length = 30, nullable = false)
    @Convert(converter = TrimmedStringConverter.class)
    private String modificadoPor;

    @Column(name = "IDRECNO", insertable = false, updatable = false)
    private Integer idrecno;

    public NewContadorEntityId getId() {
        return id;
    }

    public void setId(NewContadorEntityId id) {
        this.id = id;
    }

    public long getNumero() {
        return numero;
    }

    public void setNumero(long numero) {
        this.numero = numero;
    }

    public String getModificadoPor() {
        return modificadoPor;
    }

    public void setModificadoPor(String modificadoPor) {
        this.modificadoPor = modificadoPor;
    }

    public Integer getIdrecno() {
        return idrecno;
    }

    public void setIdrecno(Integer idrecno) {
        this.idrecno = idrecno;
    }
}
