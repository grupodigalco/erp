package com.digalco.erp.catalog.infrastructure.erp.wingest.entity;

import com.digalco.erp.shared.infrastructure.erp.wingest.converter.TrimmedStringConverter;
import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.math.BigDecimal;

@Entity
@Table(name = "articulo")
public class ProductEntity {

    public ProductEntity() {
        // Hibernate requires a no-arg constructor. Every mapped field gets a
        // safe default so a partially built row never writes null into a
        // NOT NULL column.
        this.codart = "";
        this.des = "";
        this.comentar = "";
        this.comentar2 = "";
        this.diasgar = BigDecimal.ZERO;
        this.obsoleto = false;
        this.eanconten = "";
        this.ser = false;
        this.matprim = false;
        this.codfam = "";
        this.tipivaart = "";
    }

    // Hibernate forbids an AttributeConverter on the @Id attribute, so the
    // char(N) padding of CODART is trimmed by the mapper instead (the
    // converter still guards the other char columns).
    @Id
    @Column(name = "CODART", length = 20, nullable = false)
    private String codart;

    @Convert(converter = TrimmedStringConverter.class)
    @Column(name = "DES", length = 100, nullable = false)
    private String des;

    @Column(name = "COMENTAR", length = 1048576, nullable = false)
    private String comentar;

    @Column(name = "COMENTAR2", length = 1048576, nullable = false)
    private String comentar2;

    @Column(name = "DIASGAR", precision = 4, scale = 0, nullable = false)
    private BigDecimal diasgar;

    @Column(name = "OBSOLETO", nullable = false)
    private boolean obsoleto;

    @Column(name = "EANCONTEN", length = 13, nullable = false)
    private String eanconten;

    @Column(name = "SER", nullable = false)
    private boolean ser;

    @Column(name = "MATPRIM", nullable = false)
    private boolean matprim;

    @Convert(converter = TrimmedStringConverter.class)
    @Column(name = "CODFAM", length = 5, nullable = false)
    private String codfam;

    // Wingest articulo.TIPIVAART is a char(1) NOT NULL DEFAULT '' that holds the physical
    // VAT type code. Those codes are owned by ProductVatTypeColumnTranslator; the public REST
    // contract speaks the semantic tokens of ProductVatType.
    @Column(name = "TIPIVAART", length = 1, nullable = false)
    private String tipivaart;

    public String getCodart() {
        return codart;
    }

    public void setCodart(String codart) {
        this.codart = codart;
    }

    public String getDes() {
        return des;
    }

    public void setDes(String des) {
        this.des = des;
    }

    public String getComentar() {
        return comentar;
    }

    public void setComentar(String comentar) {
        this.comentar = comentar;
    }

    public String getComentar2() {
        return comentar2;
    }

    public void setComentar2(String comentar2) {
        this.comentar2 = comentar2;
    }

    public BigDecimal getDiasgar() {
        return diasgar;
    }

    public void setDiasgar(BigDecimal diasgar) {
        this.diasgar = diasgar;
    }

    public boolean isObsoleto() {
        return obsoleto;
    }

    public void setObsoleto(boolean obsoleto) {
        this.obsoleto = obsoleto;
    }

    public String getEanconten() {
        return eanconten;
    }

    public void setEanconten(String eanconten) {
        this.eanconten = eanconten;
    }

    public boolean isSer() {
        return ser;
    }

    public void setSer(boolean ser) {
        this.ser = ser;
    }

    public boolean isMatprim() {
        return matprim;
    }

    public void setMatprim(boolean matprim) {
        this.matprim = matprim;
    }

    public String getCodfam() {
        return codfam;
    }

    public void setCodfam(String codfam) {
        this.codfam = codfam;
    }

    public String getTipivaart() {
        return tipivaart;
    }

    public void setTipivaart(String tipivaart) {
        this.tipivaart = tipivaart;
    }
}
