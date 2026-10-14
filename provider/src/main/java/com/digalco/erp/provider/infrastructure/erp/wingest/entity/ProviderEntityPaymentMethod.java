package com.digalco.erp.provider.infrastructure.erp.wingest.entity;

import com.digalco.erp.provider.infrastructure.erp.wingest.converter.TrimmedStringConverter;
import jakarta.persistence.Column;
import jakarta.persistence.Convert;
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

    @Convert(converter = TrimmedStringConverter.class)
    @Column(name = "FORPAG", nullable = false, length = 2)
    private String forpag;

    @Column(name = "DIAPAG1", nullable = false, precision = 2, scale = 0)
    private Integer diapag1;

    @Column(name = "DIAPAG2", nullable = false, precision = 2, scale = 0)
    private Integer diapag2;

    @Column(name = "PRIPAG", nullable = false, precision = 3, scale = 0)
    private Integer pripag;

    @Column(name = "ENTPAG", nullable = false, precision = 3, scale = 0)
    private Integer entpag;

    @Column(name = "NUMPAG", nullable = false, precision = 3, scale = 0)
    private Integer numpag;

    @Convert(converter = TrimmedStringConverter.class)
    @Column(name = "CODDIV", nullable = false, length = 3)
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
