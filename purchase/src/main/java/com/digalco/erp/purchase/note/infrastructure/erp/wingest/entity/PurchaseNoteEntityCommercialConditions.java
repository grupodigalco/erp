package com.digalco.erp.purchase.note.infrastructure.erp.wingest.entity;

import com.digalco.erp.shared.infrastructure.erp.wingest.converter.TrimmedStringConverter;
import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Embeddable;

@Embeddable
public class PurchaseNoteEntityCommercialConditions {

    public PurchaseNoteEntityCommercialConditions() {
        this.forpag = "";
        this.numven = 0;
        this.priven = 0;
        this.entven = 0;
        this.diapag1 = 0;
        this.diapag2 = 0;
        this.codrep = 0;
    }

    @Convert(converter = TrimmedStringConverter.class)
    @Column(name = "FORPAG", nullable = false, length = 2)
    private String forpag;

    @Column(name = "NUMVEN", nullable = false, precision = 3, scale = 0)
    private Integer numven;

    @Column(name = "PRIVEN", nullable = false, precision = 3, scale = 0)
    private Integer priven;

    @Column(name = "ENTVEN", nullable = false, precision = 3, scale = 0)
    private Integer entven;

    @Column(name = "DIAPAG1", nullable = false, precision = 2, scale = 0)
    private Integer diapag1;

    @Column(name = "DIAPAG2", nullable = false, precision = 2, scale = 0)
    private Integer diapag2;

    @Column(name = "CODREP", nullable = false)
    private Integer codrep;

    public String getForpag() { return forpag; }
    public void setForpag(String forpag) { this.forpag = forpag; }

    public Integer getNumven() { return numven; }
    public void setNumven(Integer numven) { this.numven = numven; }

    public Integer getPriven() { return priven; }
    public void setPriven(Integer priven) { this.priven = priven; }

    public Integer getEntven() { return entven; }
    public void setEntven(Integer entven) { this.entven = entven; }

    public Integer getDiapag1() { return diapag1; }
    public void setDiapag1(Integer diapag1) { this.diapag1 = diapag1; }

    public Integer getDiapag2() { return diapag2; }
    public void setDiapag2(Integer diapag2) { this.diapag2 = diapag2; }

    public Integer getCodrep() { return codrep; }
    public void setCodrep(Integer codrep) { this.codrep = codrep; }
}
