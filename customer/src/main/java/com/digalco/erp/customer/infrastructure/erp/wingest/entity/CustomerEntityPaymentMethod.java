package com.digalco.erp.customer.infrastructure.erp.wingest.entity;

import com.digalco.erp.customer.infrastructure.erp.wingest.converter.TrimmedStringConverter;
import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Embeddable;

@Embeddable
public class CustomerEntityPaymentMethod {

    @Convert(converter = TrimmedStringConverter.class)
    @Column(name = "FORPAG", nullable = false, length = 2)
    private String forpag;

    @Column(name = "DIAPAG1", nullable = false, precision = 2, scale = 0)
    private Integer diapag1;

    @Column(name = "DIAPAG2", nullable = false, precision = 2, scale = 0)
    private Integer diapag2;

    @Column(name = "PRIPAG", nullable = false, precision = 3, scale = 0)
    private Integer pripag;

    @Column(name = "NUMPAG", nullable = false, precision = 3, scale = 0)
    private Integer numpag;

    @Convert(converter = TrimmedStringConverter.class)
    @Column(name = "CODDIV", nullable = false, length = 3)
    private String coddiv;

    @Column(name = "ENTPAG", nullable = false, precision = 3, scale = 0)
    private Integer entpag;

    @Convert(converter = TrimmedStringConverter.class)
    @Column(name = "NOPAGINI1", nullable = false, length = 5)
    private String nopagini1;

    @Convert(converter = TrimmedStringConverter.class)
    @Column(name = "NOPAGFIN1", nullable = false, length = 5)
    private String nopagfin1;

    public CustomerEntityPaymentMethod() {
        this.forpag = "";
        this.diapag1 = 0;
        this.diapag2 = 0;
        this.pripag = 0;
        this.numpag = 0;

        // CODDIV default is the Wingest empty-sentinel for EUR (base currency).
        // USD → '002', GBP → '003'; see ColumnResolvers.resolveCoddiv.
        this.coddiv = "   ";

        this.entpag = 0;
        this.nopagini1 = "";
        this.nopagfin1 = "";
    }

    public String getForpag() { return forpag; }
    public void setForpag(String forpag) { this.forpag = forpag; }

    public Integer getDiapag1() { return diapag1; }
    public void setDiapag1(Integer diapag1) { this.diapag1 = diapag1; }

    public Integer getDiapag2() { return diapag2; }
    public void setDiapag2(Integer diapag2) { this.diapag2 = diapag2; }

    public Integer getPripag() { return pripag; }
    public void setPripag(Integer pripag) { this.pripag = pripag; }

    public Integer getNumpag() { return numpag; }
    public void setNumpag(Integer numpag) { this.numpag = numpag; }

    public String getCoddiv() { return coddiv; }
    public void setCoddiv(String coddiv) { this.coddiv = coddiv; }

    public Integer getEntpag() { return entpag; }
    public void setEntpag(Integer entpag) { this.entpag = entpag; }

    public String getNopagini1() { return nopagini1; }
    public void setNopagini1(String nopagini1) { this.nopagini1 = nopagini1; }

    public String getNopagfin1() { return nopagfin1; }
    public void setNopagfin1(String nopagfin1) { this.nopagfin1 = nopagfin1; }
}