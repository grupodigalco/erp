package com.digalco.erp.customer.infrastructure.external.wingest.entity;

import com.digalco.erp.customer.infrastructure.external.wingest.converter.TrimmedStringConverter;
import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Embeddable;

@Embeddable
public class CustomerEntityAddress {

    @Convert(converter = TrimmedStringConverter.class)
    @Column(name = "CAL1", nullable = false, length = 100)
    private String cal1;

    @Column(name = "CAL2", nullable = false, length = 100)
    private String cal2;

    @Convert(converter = TrimmedStringConverter.class)
    @Column(name = "CODPOS", nullable = false, length = 10)
    private String codpos;

    @Column(name = "POB", nullable = false, length = 50)
    private String pob;

    @Column(name = "CODPAIS", nullable = false)
    private Integer codpais;

    @Column(name = "ESTADO", nullable = false, length = 25)
    private String estado;

    @Column(name = "PAIS", nullable = false, length = 25)
    private String pais;

    @Column(name = "USUPROP", nullable = false, length = 1048576)
    private String usuprop;

    public CustomerEntityAddress() {
        this.cal1 = "";
        this.cal2 = "";
        this.codpos = "";
        this.pob = "";
        this.codpais = 0;
        this.estado = "";
        this.pais = "";
        this.usuprop = "";
    }

    public String getCal1() { return cal1; }
    public void setCal1(String cal1) { this.cal1 = cal1; }

    public String getCal2() { return cal2; }
    public void setCal2(String cal2) { this.cal2 = cal2; }

    public String getCodpos() { return codpos; }
    public void setCodpos(String codpos) { this.codpos = codpos; }

    public String getPob() { return pob; }
    public void setPob(String pob) { this.pob = pob; }

    public Integer getCodpais() { return codpais; }
    public void setCodpais(Integer codpais) { this.codpais = codpais; }

    public String getEstado() { return estado; }
    public void setEstado(String estado) { this.estado = estado; }

    public String getPais() { return pais; }
    public void setPais(String pais) { this.pais = pais; }

    public String getUsuprop() { return usuprop; }
    public void setUsuprop(String usuprop) { this.usuprop = usuprop; }
}
