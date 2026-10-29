package com.digalco.erp.sales.note.infrastructure.erp.wingest.entity;

import com.digalco.erp.shared.infrastructure.erp.wingest.converter.TrimmedStringConverter;
import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Embeddable;

import java.math.BigDecimal;

@Embeddable
public class SalesNoteLineEntityItem {

    public SalesNoteLineEntityItem() {
        // Article-code fallback used when the line carries no article code.
        this.codart = "000100440";
        this.desmod = "";
        this.comentar = "";
        this.canped = BigDecimal.ZERO;
        this.canser = BigDecimal.ZERO;
        this.codalm = "";
    }

    @Convert(converter = TrimmedStringConverter.class)
    @Column(name = "CODART", nullable = false, length = 20)
    private String codart;

    @Column(name = "DESMOD", nullable = false, length = 100)
    private String desmod;

    @Column(name = "COMENTAR", nullable = false, length = 1048576)
    private String comentar;

    @Column(name = "CANPED", nullable = false, precision = 19, scale = 6)
    private BigDecimal canped;

    @Column(name = "CANSER", nullable = false, precision = 19, scale = 6)
    private BigDecimal canser;

    @Convert(converter = TrimmedStringConverter.class)
    @Column(name = "CODALM", nullable = false, length = 5)
    private String codalm;

    public String getCodart() { return codart; }
    public void setCodart(String codart) { this.codart = codart; }

    public String getDesmod() { return desmod; }
    public void setDesmod(String desmod) { this.desmod = desmod; }

    public String getComentar() { return comentar; }
    public void setComentar(String comentar) { this.comentar = comentar; }

    public BigDecimal getCanped() { return canped; }
    public void setCanped(BigDecimal canped) { this.canped = canped; }

    public BigDecimal getCanser() { return canser; }
    public void setCanser(BigDecimal canser) { this.canser = canser; }

    public String getCodalm() { return codalm; }
    public void setCodalm(String codalm) { this.codalm = codalm; }
}
