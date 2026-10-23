package com.digalco.erp.customer.infrastructure.erp.wingest.entity;

import com.digalco.erp.shared.infrastructure.erp.wingest.converter.TrimmedStringConverter;
import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Embeddable;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

@Embeddable
public class CustomerEntityOthersFields {

    // DDL DEFAULT '19000101' — sentinel for "no signed mandate yet".
    // The domain has no mandate-date field, so this sentinel never crosses
    // into the domain and therefore needs no null translation.
    public static final LocalDateTime LEGACY_NO_MANDATE_DATE = LocalDateTime.of(1900, 1, 1, 0, 0);

    public static final int DEFAULT_TARCLI = 6;
    public static final int DEFAULT_SERFAC = 1;

    public CustomerEntityOthersFields() {
        this.tarcli = DEFAULT_TARCLI;
        this.bloquear = false;

        this.serfac = DEFAULT_SERFAC;

        this.codban = "";
        this.nomban = "";
        this.calban = "";
        this.codposban = "";
        this.compte = "";
        this.iban = "";
        this.swift = "";
        this.mandatonum = "";
        this.mandatofecfir = LEGACY_NO_MANDATE_DATE;

        this.numpolcre = "";
        this.diascob = 0;
        this.dudoso = false;

        this.codidi = "";

        // Interpretation B per #507: bridge always sets explicit audit
        // timestamps; DDL DEFAULT getdate() is for native Wingest clients.
        // @UpdateTimestamp on comts overrides this on UPDATE.
        LocalDateTime now = LocalDateTime.now();
        this.fecalt = now;
        this.ts = now;
        this.comts = now;

        this.libre1 = "";

        this.obs = "";
        this.obsint = "";
    }

    // Columns deliberately NOT mapped here (documented in
    // customer/docs/customer-entity-non-mapped-columns.md): login (Region 8),
    // codtra (Region 9), codzon (Region 12), tsenvsrv + fecclinac (Region 18).

    @Column(name = "TARCLI", nullable = false, precision = 2, scale = 0)
    private Integer tarcli;

    @Column(name = "BLOQUEAR", nullable = false)
    private boolean bloquear;

    @Column(name = "SERFAC", nullable = false, precision = 2, scale = 0)
    private Integer serfac;

    @Convert(converter = TrimmedStringConverter.class)
    @Column(name = "CODBAN", nullable = false, length = 13)
    private String codban;

    @Column(name = "NOMBAN", nullable = false, length = 50)
    private String nomban;

    @Column(name = "CALBAN", nullable = false, length = 50)
    private String calban;

    @Convert(converter = TrimmedStringConverter.class)
    @Column(name = "CODPOSBAN", nullable = false, length = 10)
    private String codposban;

    @Convert(converter = TrimmedStringConverter.class)
    @Column(name = "COMPTE", nullable = false, length = 20)
    private String compte;

    @Column(name = "IBAN", nullable = false, length = 50)
    private String iban;

    @Convert(converter = TrimmedStringConverter.class)
    @Column(name = "SWIFT", nullable = false, length = 11)
    private String swift;

    @Column(name = "MANDATONUM", nullable = false, length = 50)
    private String mandatonum;

    @Column(name = "MANDATOFECFIR", nullable = false)
    private LocalDateTime mandatofecfir;

    @Convert(converter = TrimmedStringConverter.class)
    @Column(name = "NUMPOLCRE", nullable = false, length = 15)
    private String numpolcre;

    @Column(name = "DIASCOB", nullable = false, precision = 3, scale = 0)
    private Integer diascob;

    @Column(name = "DUDOSO", nullable = false)
    private boolean dudoso;

    @Convert(converter = TrimmedStringConverter.class)
    @Column(name = "CODIDI", nullable = false, length = 3)
    private String codidi;

    @Column(name = "FECALT", nullable = false)
    private LocalDateTime fecalt;

    @Column(name = "TS", nullable = false)
    private LocalDateTime ts;

    @UpdateTimestamp
    @Column(name = "COMTS", nullable = false)
    private LocalDateTime comts;

    @Column(name = "LIBRE1", nullable = false, length = 50)
    private String libre1;

    @Column(name = "OBS", nullable = false, length = 1048576)
    private String obs;

    @Column(name = "OBSINT", nullable = false, length = 1048576)
    private String obsint;

    public Integer getTarcli() { return tarcli; }
    public void setTarcli(Integer tarcli) { this.tarcli = tarcli; }

    public boolean isBloquear() { return bloquear; }
    public void setBloquear(boolean bloquear) { this.bloquear = bloquear; }

    public Integer getSerfac() { return serfac; }
    public void setSerfac(Integer serfac) { this.serfac = serfac; }

    public String getCodban() { return codban; }
    public void setCodban(String codban) { this.codban = codban; }

    public String getNomban() { return nomban; }
    public void setNomban(String nomban) { this.nomban = nomban; }

    public String getCalban() { return calban; }
    public void setCalban(String calban) { this.calban = calban; }

    public String getCodposban() { return codposban; }
    public void setCodposban(String codposban) { this.codposban = codposban; }

    public String getCompte() { return compte; }
    public void setCompte(String compte) { this.compte = compte; }

    public String getIban() { return iban; }
    public void setIban(String iban) { this.iban = iban; }

    public String getSwift() { return swift; }
    public void setSwift(String swift) { this.swift = swift; }

    public String getMandatonum() { return mandatonum; }
    public void setMandatonum(String mandatonum) { this.mandatonum = mandatonum; }

    public LocalDateTime getMandatofecfir() { return mandatofecfir; }
    public void setMandatofecfir(LocalDateTime mandatofecfir) { this.mandatofecfir = mandatofecfir; }

    public String getNumpolcre() { return numpolcre; }
    public void setNumpolcre(String numpolcre) { this.numpolcre = numpolcre; }

    public Integer getDiascob() { return diascob; }
    public void setDiascob(Integer diascob) { this.diascob = diascob; }

    public boolean isDudoso() { return dudoso; }
    public void setDudoso(boolean dudoso) { this.dudoso = dudoso; }

    public String getCodidi() { return codidi; }
    public void setCodidi(String codidi) { this.codidi = codidi; }

    public LocalDateTime getFecalt() { return fecalt; }
    public void setFecalt(LocalDateTime fecalt) { this.fecalt = fecalt; }

    public LocalDateTime getTs() { return ts; }
    public void setTs(LocalDateTime ts) { this.ts = ts; }

    public LocalDateTime getComts() { return comts; }
    public void setComts(LocalDateTime comts) { this.comts = comts; }

    public String getLibre1() { return libre1; }
    public void setLibre1(String libre1) { this.libre1 = libre1; }

    public String getObs() { return obs; }
    public void setObs(String obs) { this.obs = obs; }

    public String getObsint() { return obsint; }
    public void setObsint(String obsint) { this.obsint = obsint; }
}