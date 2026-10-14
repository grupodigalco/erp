package com.digalco.erp.provider.infrastructure.erp.wingest.entity;

import com.digalco.erp.provider.infrastructure.erp.wingest.converter.TrimmedStringConverter;
import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Embeddable;
import org.hibernate.annotations.UpdateTimestamp;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Embeddable
public class ProviderEntityOthersFields {

    public ProviderEntityOthersFields() {
        // Display/audit strings — DDL DEFAULT ''
        this.obs = "";
        this.aviso = "";
        this.pagweb = "";
        this.codidi = "";
        this.cuecon = "";
        this.cueconser = "";
        this.acc = "";
        this.codean = "";
        this.condentr = "";
        this.horarioent = "";
        this.desope = "";
        // Boolean flags — DDL DEFAULT 0 (false)
        this.bloquear = false;
        this.nocontab = false;
        this.obsoleto = false;
        this.duarel = false;
        this.ipnr = false;
        this.scrap = false;
        this.prorrata = false;
        // Numerics — DDL DEFAULT 0
        this.mincompra = BigDecimal.ZERO;
        this.codprofis = BigDecimal.ZERO;
        // Interpretation B (per CustomerEntityOthersFields precedent): the bridge
        // sets explicit audit timestamps on construction; the DDL DEFAULT getdate()
        // is for native Wingest clients. @UpdateTimestamp on comts overrides on UPDATE.
        LocalDateTime now = LocalDateTime.now();
        this.ts = now;
        this.comts = now;
    }

    // Display/audit strings
    @Column(name = "OBS", nullable = false, length = 1048576)
    private String obs;

    @Column(name = "AVISO", nullable = false, length = 1048576)
    private String aviso;

    @Column(name = "PAGWEB", nullable = false, length = 100)
    private String pagweb;

    @Convert(converter = TrimmedStringConverter.class)
    @Column(name = "CODIDI", nullable = false, length = 3)
    private String codidi;

    @Convert(converter = TrimmedStringConverter.class)
    @Column(name = "CUECON", nullable = false, length = 15)
    private String cuecon;

    @Convert(converter = TrimmedStringConverter.class)
    @Column(name = "CUECONSER", nullable = false, length = 15)
    private String cueconser;

    @Convert(converter = TrimmedStringConverter.class)
    @Column(name = "ACC", nullable = false, length = 15)
    private String acc;

    @Convert(converter = TrimmedStringConverter.class)
    @Column(name = "CODEAN", nullable = false, length = 13)
    private String codean;

    @Convert(converter = TrimmedStringConverter.class)
    @Column(name = "CONDENTR", nullable = false, length = 4)
    private String condentr;

    @Column(name = "HORARIOENT", nullable = false, length = 50)
    private String horarioent;

    @Column(name = "DESOPE", nullable = false, length = 200)
    private String desope;

    // Boolean flags
    @Column(name = "BLOQUEAR", nullable = false)
    private boolean bloquear;

    @Column(name = "NOCONTAB", nullable = false)
    private boolean nocontab;

    @Column(name = "OBSOLETO", nullable = false)
    private boolean obsoleto;

    @Column(name = "DUAREL", nullable = false)
    private boolean duarel;

    @Column(name = "IPNR", nullable = false)
    private boolean ipnr;

    @Column(name = "SCRAP", nullable = false)
    private boolean scrap;

    @Column(name = "PRORRATA", nullable = false)
    private boolean prorrata;

    // Numerics
    @Column(name = "MINCOMPRA", nullable = false, precision = 18, scale = 6)
    private BigDecimal mincompra;

    @Column(name = "CODPROFIS", nullable = false, precision = 18, scale = 0)
    private BigDecimal codprofis;

    // Audit timestamps
    @Column(name = "TS", nullable = false)
    private LocalDateTime ts;

    @UpdateTimestamp
    @Column(name = "COMTS", nullable = false)
    private LocalDateTime comts;

    public String getObs() { return obs; }
    public void setObs(String obs) { this.obs = obs; }

    public String getAviso() { return aviso; }
    public void setAviso(String aviso) { this.aviso = aviso; }

    public String getPagweb() { return pagweb; }
    public void setPagweb(String pagweb) { this.pagweb = pagweb; }

    public String getCodidi() { return codidi; }
    public void setCodidi(String codidi) { this.codidi = codidi; }

    public String getCuecon() { return cuecon; }
    public void setCuecon(String cuecon) { this.cuecon = cuecon; }

    public String getCueconser() { return cueconser; }
    public void setCueconser(String cueconser) { this.cueconser = cueconser; }

    public String getAcc() { return acc; }
    public void setAcc(String acc) { this.acc = acc; }

    public String getCodean() { return codean; }
    public void setCodean(String codean) { this.codean = codean; }

    public String getCondentr() { return condentr; }
    public void setCondentr(String condentr) { this.condentr = condentr; }

    public String getHorarioent() { return horarioent; }
    public void setHorarioent(String horarioent) { this.horarioent = horarioent; }

    public String getDesope() { return desope; }
    public void setDesope(String desope) { this.desope = desope; }

    public boolean isBloquear() { return bloquear; }
    public void setBloquear(boolean bloquear) { this.bloquear = bloquear; }

    public boolean isNocontab() { return nocontab; }
    public void setNocontab(boolean nocontab) { this.nocontab = nocontab; }

    public boolean isObsoleto() { return obsoleto; }
    public void setObsoleto(boolean obsoleto) { this.obsoleto = obsoleto; }

    public boolean isDuarel() { return duarel; }
    public void setDuarel(boolean duarel) { this.duarel = duarel; }

    public boolean isIpnr() { return ipnr; }
    public void setIpnr(boolean ipnr) { this.ipnr = ipnr; }

    public boolean isScrap() { return scrap; }
    public void setScrap(boolean scrap) { this.scrap = scrap; }

    public boolean isProrrata() { return prorrata; }
    public void setProrrata(boolean prorrata) { this.prorrata = prorrata; }

    public BigDecimal getMincompra() { return mincompra; }
    public void setMincompra(BigDecimal mincompra) { this.mincompra = mincompra; }

    public BigDecimal getCodprofis() { return codprofis; }
    public void setCodprofis(BigDecimal codprofis) { this.codprofis = codprofis; }

    public LocalDateTime getTs() { return ts; }
    public void setTs(LocalDateTime ts) { this.ts = ts; }

    public LocalDateTime getComts() { return comts; }
    public void setComts(LocalDateTime comts) { this.comts = comts; }
}
