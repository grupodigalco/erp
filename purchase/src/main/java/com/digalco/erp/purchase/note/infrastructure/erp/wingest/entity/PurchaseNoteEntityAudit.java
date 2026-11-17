package com.digalco.erp.purchase.note.infrastructure.erp.wingest.entity;

import com.digalco.erp.shared.infrastructure.erp.wingest.converter.TrimmedStringConverter;
import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Embeddable;

@Embeddable
public class PurchaseNoteEntityAudit {

    public PurchaseNoteEntityAudit() {
        this.codusu = "";
        this.comunica = "";
        this.semana = 0;
        this.idcompra = 0L;
    }

    @Convert(converter = TrimmedStringConverter.class)
    @Column(name = "CODUSU", nullable = false, length = 4)
    private String codusu;

    @Convert(converter = TrimmedStringConverter.class)
    @Column(name = "COMUNICA", nullable = false, length = 1)
    private String comunica;

    @Column(name = "SEMANA", nullable = false, precision = 2, scale = 0)
    private Integer semana;

    @Column(name = "idcompra", nullable = false, precision = 18, scale = 0)
    private Long idcompra;

    public String getCodusu() { return codusu; }
    public void setCodusu(String codusu) { this.codusu = codusu; }

    public String getComunica() { return comunica; }
    public void setComunica(String comunica) { this.comunica = comunica; }

    public Integer getSemana() { return semana; }
    public void setSemana(Integer semana) { this.semana = semana; }

    public Long getIdcompra() { return idcompra; }
    public void setIdcompra(Long idcompra) { this.idcompra = idcompra; }
}
