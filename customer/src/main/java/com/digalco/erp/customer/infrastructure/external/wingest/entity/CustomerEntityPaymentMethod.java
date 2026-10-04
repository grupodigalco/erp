package com.digalco.erp.customer.infrastructure.external.wingest.entity;

import com.digalco.erp.customer.infrastructure.external.wingest.converter.TrimmedStringConverter;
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

    public CustomerEntityPaymentMethod() {
        this.forpag = "";
        this.diapag1 = 0;
        this.diapag2 = 0;
        this.pripag = 0;
        this.numpag = 0;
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
}
