package com.digalco.erp.sales.note.infrastructure.erp.wingest.entity;

import com.digalco.erp.shared.infrastructure.erp.wingest.converter.TrimmedStringConverter;
import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Embeddable;

import java.math.BigDecimal;

@Embeddable
public class SalesNoteEntityShipping {

    public SalesNoteEntityShipping() {
        this.codposenv = "";
        this.codzonenv = "";
        this.usuprop = "";
        this.fircli4 = "";
        this.codtra = 0;
        this.tippor = "";
        this.imppor = BigDecimal.ZERO;
        this.tracking = "";
        this.webtracking = "";
        this.peso = BigDecimal.ZERO;
    }

    @Convert(converter = TrimmedStringConverter.class)
    @Column(name = "CODPOSENV", nullable = false, length = 10)
    private String codposenv;

    @Convert(converter = TrimmedStringConverter.class)
    @Column(name = "CODZONENV", nullable = false, length = 5)
    private String codzonenv;

    @Column(name = "USUPROP", nullable = false, length = 1048576)
    private String usuprop;

    @Column(name = "FIRCLI4", nullable = false, length = 1048576)
    private String fircli4;

    @Column(name = "CODTRA", nullable = false, precision = 7, scale = 0)
    private Integer codtra;

    @Column(name = "TIPPOR", nullable = false, length = 75)
    private String tippor;

    @Column(name = "IMPPOR", nullable = false, precision = 19, scale = 6)
    private BigDecimal imppor;

    @Convert(converter = TrimmedStringConverter.class)
    @Column(name = "TRACKING", nullable = false, length = 15)
    private String tracking;

    @Column(name = "WEBTRACKING", nullable = false, length = 50)
    private String webtracking;

    @Column(name = "PESO", nullable = false, precision = 19, scale = 6)
    private BigDecimal peso;

    public String getCodposenv() { return codposenv; }
    public void setCodposenv(String codposenv) { this.codposenv = codposenv; }

    public String getCodzonenv() { return codzonenv; }
    public void setCodzonenv(String codzonenv) { this.codzonenv = codzonenv; }

    public String getUsuprop() { return usuprop; }
    public void setUsuprop(String usuprop) { this.usuprop = usuprop; }

    public String getFircli4() { return fircli4; }
    public void setFircli4(String fircli4) { this.fircli4 = fircli4; }

    public Integer getCodtra() { return codtra; }
    public void setCodtra(Integer codtra) { this.codtra = codtra; }

    public String getTippor() { return tippor; }
    public void setTippor(String tippor) { this.tippor = tippor; }

    public BigDecimal getImppor() { return imppor; }
    public void setImppor(BigDecimal imppor) { this.imppor = imppor; }

    public String getTracking() { return tracking; }
    public void setTracking(String tracking) { this.tracking = tracking; }

    public String getWebtracking() { return webtracking; }
    public void setWebtracking(String webtracking) { this.webtracking = webtracking; }

    public BigDecimal getPeso() { return peso; }
    public void setPeso(BigDecimal peso) { this.peso = peso; }
}
