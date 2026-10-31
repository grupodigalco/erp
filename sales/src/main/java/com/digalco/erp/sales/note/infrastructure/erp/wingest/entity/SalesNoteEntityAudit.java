package com.digalco.erp.sales.note.infrastructure.erp.wingest.entity;

import com.digalco.erp.sales.note.infrastructure.erp.wingest.mapper.SalesNoteDefaults;
import com.digalco.erp.shared.infrastructure.erp.wingest.converter.TrimmedStringConverter;
import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Embeddable;

@Embeddable
public class SalesNoteEntityAudit {

    public SalesNoteEntityAudit() {
        this.codusu = "TML";
        this.usuario = "TML";
        // Fixed operator fallback: the source carries no operator code.
        this.codope = SalesNoteDefaults.OPERATOR_CODE;
        // ISO week of issue.
        this.semana = 0;
        this.comunica = "0";
        this.idventa = 0L;
        // Fixed flag.
        this.impporman = true;
        // Web origin / source id.
        this.webnum = 0L;
    }

    @Convert(converter = TrimmedStringConverter.class)
    @Column(name = "CODUSU", nullable = false, length = 4)
    private String codusu;

    @Convert(converter = TrimmedStringConverter.class)
    @Column(name = "USUARIO", nullable = false, length = 15)
    private String usuario;

    @Column(name = "CODOPE", nullable = false, precision = 7, scale = 0)
    private Integer codope;

    @Column(name = "SEMANA", nullable = false, precision = 2, scale = 0)
    private Integer semana;

    @Convert(converter = TrimmedStringConverter.class)
    @Column(name = "COMUNICA", nullable = false, length = 1)
    private String comunica;

    @Column(name = "IDVENTA", nullable = false, precision = 18, scale = 0)
    private Long idventa;

    @Column(name = "IMPPORMAN", nullable = false)
    private boolean impporman;

    @Column(name = "WEBNUM", nullable = false, precision = 19, scale = 0)
    private Long webnum;

    public String getCodusu() { return codusu; }
    public void setCodusu(String codusu) { this.codusu = codusu; }

    public String getUsuario() { return usuario; }
    public void setUsuario(String usuario) { this.usuario = usuario; }

    public Integer getCodope() { return codope; }
    public void setCodope(Integer codope) { this.codope = codope; }

    public Integer getSemana() { return semana; }
    public void setSemana(Integer semana) { this.semana = semana; }

    public String getComunica() { return comunica; }
    public void setComunica(String comunica) { this.comunica = comunica; }

    public Long getIdventa() { return idventa; }
    public void setIdventa(Long idventa) { this.idventa = idventa; }

    public boolean isImpporman() { return impporman; }
    public void setImpporman(boolean impporman) { this.impporman = impporman; }

    public Long getWebnum() { return webnum; }
    public void setWebnum(Long webnum) { this.webnum = webnum; }
}
