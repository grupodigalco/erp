package com.digalco.erp.sales.note.infrastructure.erp.wingest.entity;

import com.digalco.erp.shared.infrastructure.erp.wingest.converter.TrimmedStringConverter;
import com.digalco.erp.shared.infrastructure.erp.wingest.currency.CurrencyColumnCodes;
import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Embeddable;

import java.math.BigDecimal;

@Embeddable
public class SalesNoteEntityTaxConfiguration {

    public SalesNoteEntityTaxConfiguration() {
        this.regiva = "";
        this.ivaobs = "";
        this.tpciva1 = BigDecimal.ZERO;
        this.tpciva2 = BigDecimal.ZERO;
        this.tpciva3 = BigDecimal.ZERO;
        this.tpciva4 = BigDecimal.ZERO;
        this.tpciva5 = BigDecimal.ZERO;
        this.tpcrec1 = BigDecimal.ZERO;
        this.tpcrec2 = BigDecimal.ZERO;
        this.tpcrec3 = BigDecimal.ZERO;
        this.tpcrec4 = BigDecimal.ZERO;
        this.tpcrec5 = BigDecimal.ZERO;
        this.esimpbas1 = false;
        this.esimpbas2 = false;
        this.esimpbas3 = false;
        this.esimpbas4 = false;
        // CODDIV default is the Wingest empty-sentinel for EUR (base currency).
        this.coddiv = CurrencyColumnCodes.EMPTY_SENTINEL;
        this.ultval = BigDecimal.ZERO;
    }

    @Convert(converter = TrimmedStringConverter.class)
    @Column(name = "REGIVA", nullable = false, length = 3)
    private String regiva;

    @Convert(converter = TrimmedStringConverter.class)
    @Column(name = "IVAOBS", nullable = false, length = 4)
    private String ivaobs;

    @Column(name = "TPCIVA1", nullable = false, precision = 6, scale = 3)
    private BigDecimal tpciva1;

    @Column(name = "TPCIVA2", nullable = false, precision = 6, scale = 3)
    private BigDecimal tpciva2;

    @Column(name = "TPCIVA3", nullable = false, precision = 6, scale = 3)
    private BigDecimal tpciva3;

    @Column(name = "TPCIVA4", nullable = false, precision = 6, scale = 3)
    private BigDecimal tpciva4;

    @Column(name = "TPCIVA5", nullable = false, precision = 6, scale = 3)
    private BigDecimal tpciva5;

    @Column(name = "TPCREC1", nullable = false, precision = 6, scale = 3)
    private BigDecimal tpcrec1;

    @Column(name = "TPCREC2", nullable = false, precision = 6, scale = 3)
    private BigDecimal tpcrec2;

    @Column(name = "TPCREC3", nullable = false, precision = 6, scale = 3)
    private BigDecimal tpcrec3;

    @Column(name = "TPCREC4", nullable = false, precision = 6, scale = 3)
    private BigDecimal tpcrec4;

    @Column(name = "TPCREC5", nullable = false, precision = 6, scale = 3)
    private BigDecimal tpcrec5;

    @Column(name = "ESIMPBAS1", nullable = false)
    private boolean esimpbas1;

    @Column(name = "ESIMPBAS2", nullable = false)
    private boolean esimpbas2;

    @Column(name = "ESIMPBAS3", nullable = false)
    private boolean esimpbas3;

    @Column(name = "ESIMPBAS4", nullable = false)
    private boolean esimpbas4;

    @Convert(converter = TrimmedStringConverter.class)
    @Column(name = "CODDIV", nullable = false, length = 3)
    private String coddiv;

    @Column(name = "ULTVAL", nullable = false, precision = 19, scale = 8)
    private BigDecimal ultval;

    public String getRegiva() { return regiva; }
    public void setRegiva(String regiva) { this.regiva = regiva; }

    public String getIvaobs() { return ivaobs; }
    public void setIvaobs(String ivaobs) { this.ivaobs = ivaobs; }

    public BigDecimal getTpciva1() { return tpciva1; }
    public void setTpciva1(BigDecimal tpciva1) { this.tpciva1 = tpciva1; }

    public BigDecimal getTpciva2() { return tpciva2; }
    public void setTpciva2(BigDecimal tpciva2) { this.tpciva2 = tpciva2; }

    public BigDecimal getTpciva3() { return tpciva3; }
    public void setTpciva3(BigDecimal tpciva3) { this.tpciva3 = tpciva3; }

    public BigDecimal getTpciva4() { return tpciva4; }
    public void setTpciva4(BigDecimal tpciva4) { this.tpciva4 = tpciva4; }

    public BigDecimal getTpciva5() { return tpciva5; }
    public void setTpciva5(BigDecimal tpciva5) { this.tpciva5 = tpciva5; }

    public BigDecimal getTpcrec1() { return tpcrec1; }
    public void setTpcrec1(BigDecimal tpcrec1) { this.tpcrec1 = tpcrec1; }

    public BigDecimal getTpcrec2() { return tpcrec2; }
    public void setTpcrec2(BigDecimal tpcrec2) { this.tpcrec2 = tpcrec2; }

    public BigDecimal getTpcrec3() { return tpcrec3; }
    public void setTpcrec3(BigDecimal tpcrec3) { this.tpcrec3 = tpcrec3; }

    public BigDecimal getTpcrec4() { return tpcrec4; }
    public void setTpcrec4(BigDecimal tpcrec4) { this.tpcrec4 = tpcrec4; }

    public BigDecimal getTpcrec5() { return tpcrec5; }
    public void setTpcrec5(BigDecimal tpcrec5) { this.tpcrec5 = tpcrec5; }

    public boolean isEsimpbas1() { return esimpbas1; }
    public void setEsimpbas1(boolean esimpbas1) { this.esimpbas1 = esimpbas1; }

    public boolean isEsimpbas2() { return esimpbas2; }
    public void setEsimpbas2(boolean esimpbas2) { this.esimpbas2 = esimpbas2; }

    public boolean isEsimpbas3() { return esimpbas3; }
    public void setEsimpbas3(boolean esimpbas3) { this.esimpbas3 = esimpbas3; }

    public boolean isEsimpbas4() { return esimpbas4; }
    public void setEsimpbas4(boolean esimpbas4) { this.esimpbas4 = esimpbas4; }

    public String getCoddiv() { return coddiv; }
    public void setCoddiv(String coddiv) { this.coddiv = coddiv; }

    public BigDecimal getUltval() { return ultval; }
    public void setUltval(BigDecimal ultval) { this.ultval = ultval; }
}
