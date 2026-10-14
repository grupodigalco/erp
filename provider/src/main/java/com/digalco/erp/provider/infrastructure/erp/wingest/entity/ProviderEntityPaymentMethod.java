package com.digalco.erp.provider.infrastructure.erp.wingest.entity;

import jakarta.persistence.Embeddable;

@Embeddable
public class ProviderEntityPaymentMethod {

    public ProviderEntityPaymentMethod() {
        this.forpag = "";
        this.diapag1 = 0;
        this.diapag2 = 0;
        this.pripag = 0;
        this.entpag = 0;
        this.numpag = 0;
        // CODDIV sentinel for EUR (base currency). '   ' = 3 spaces;
        // the TrimmedStringConverter trims on read/write; the mapper uses
        // ColumnResolvers.resolveCoddiv (EUR → '   ', USD → '002', GBP → '003').
        this.coddiv = "   ";
    }

    private String forpag;
    private Integer diapag1;
    private Integer diapag2;
    private Integer pripag;
    private Integer entpag;
    private Integer numpag;
    private String coddiv;

    public String getForpag() { return forpag; }
    public void setForpag(String forpag) { this.forpag = forpag; }

    public Integer getDiapag1() { return diapag1; }
    public void setDiapag1(Integer diapag1) { this.diapag1 = diapag1; }

    public Integer getDiapag2() { return diapag2; }
    public void setDiapag2(Integer diapag2) { this.diapag2 = diapag2; }

    public Integer getPripag() { return pripag; }
    public void setPripag(Integer pripag) { this.pripag = pripag; }

    public Integer getEntpag() { return entpag; }
    public void setEntpag(Integer entpag) { this.entpag = entpag; }

    public Integer getNumpag() { return numpag; }
    public void setNumpag(Integer numpag) { this.numpag = numpag; }

    public String getCoddiv() { return coddiv; }
    public void setCoddiv(String coddiv) { this.coddiv = coddiv; }
}
