package com.digalco.erp.customer.infrastructure.external.wingest.entity;

import com.digalco.erp.customer.infrastructure.external.wingest.converter.TrimmedStringConverter;
import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Embeddable;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

/**
 * @Embeddable that groups every {@link CustomerEntity} column NOT sourced
 * from a domain VO / Customer component.
 *
 * <p>After the cleanup documented in
 * {@code customer/docs/customer-entity-non-mapped-columns.md}, the
 * columns that previously lived here with no domain source (a long
 * tail of Wingest bookkeeping fields) have been removed from the JPA
 * mirror. Only 31 columns remain — those listed below, which either:
 *
 * <ul>
 *   <li>Are populated by {@code CustomerEntityMapper.applyOthersFields}
 *       today ({@code bloquear ← active}, {@code obs ← notes},
 *       {@code fecalt ← registrationDate}).</li>
 *   <li>Are "A considerar" — columns where the historical project or the
 *       current bridge assigns a value distinct from the DDL default,
 *       and whose final disposition is decided in a later iteration.</li>
 *   <li>Are "Candidatos a sincronización futura" — columns kept here so
 *       that, when Datom's domain supplies the source, only the mapper
 *       needs a new setter (the field, {@code @Column} and getter/setter
 *       are already in place).</li>
 * </ul>
 *
 * <p>Every other column of the Wingest {@code clientes} table (102 in
 * total — 31 here + 2 moved to {@code CustomerEntityPaymentMethod}
 * in the installment-schedule refactor + 5 there originally for
 * forpag/diapag*) was removed: its DDL {@code DEFAULT} applies when
 * Hibernate omits the column from the generated INSERT/UPDATE. The
 * list of removed columns is documented at
 * {@code customer/docs/customer-entity-non-mapped-columns.md}.
 *
 * <h2>DDL parity</h2>
 * Every field carries the same {@code @Column} declaration as in the
 * Wingest DDL — column name, nullability, length / precision / scale and
 * {@code @Convert(TrimmedStringConverter.class)} treatment are preserved
 * verbatim. Hibernate flattens this embeddable into the parent's table
 * ({@code clientes}) on INSERT, UPDATE and SELECT.
 *
 * <h2>Constructor defaults</h2>
 * Four datetime fields are constructor-initialised so a freshly built
 * entity is valid out-of-the-box (interpretation B per engram #507 —
 * the bridge always sets explicit values):
 * <ul>
 *   <li>3 audit fields ({@code fecalt, ts, comts})
 *       → {@link LocalDateTime#now()}; Hibernate's
 *       {@code @UpdateTimestamp} on {@code comts} overrides the
 *       constructor value on UPDATE. ({@code tsenvsrv} /
 *       {@code fecclinac} removed — see non-mapped-columns.md §3
 *       Region 18; the DDL default applies.)</li>
 *   <li>1 sentinel field ({@code mandatofecfir})
 *       → {@code LocalDateTime.of(1900, 1, 1, 0, 0)} matching the DB
 *       DEFAULT '19000101' (sales statistics live in Datom, not
 *       Wingest; the bridge does not write {@code priven}/{@code ultven}
 *       in normal operation — both fields have since been removed from
 *       the JPA mirror, see the non-mapped-columns doc).</li>
 * </ul>
 */
@Embeddable
public class CustomerEntityOthersFields {

    public CustomerEntityOthersFields() {
        // ----- Region 2 — Identificación / Fiscal -----
        // (tipivacli and tipivacl2 moved to CustomerEntityIdentification —
        //  tipivacli mapped from vatRegime, tipivacl2 mapped from residenceType)

        // ----- Region 3 — Tipo / Clasificación -----
        this.tarcli = 6;
        this.bloquear = false;

        // ----- Region 8 — Contacto / Persona-Login -----
        // (login removed: bridge does NOT sync LOGIN — Datom allows one
        //  cliente to have several web accounts with different permissions.
        //  The DDL column keeps its NOT NULL '' DB default; the field disappears
        //  from the JPA mirror.
        //  codter removed too: moved to CustomerEntityIdentification — mapped
        //  from groupCode by CustomerEntityMapper.resolveCodter.)
        // (codter moved — see CustomerEntityIdentification)

        // ----- Region 9 — Comercial / Representantes (extra) -----
        // (codtra removed: bridge does NOT sync CODTRA — no shipments are
        //  made from the External ERP. The DDL column keeps its NOT NULL 0
        //  DB default; the field disappears from the JPA mirror.)

        // ----- Region 12 — Comercial / Configuración (extra) -----
        // (codzon removed: bridge does NOT sync CODZON — no source-of-truth on
        //  the Datom domain. The DDL column keeps its NOT NULL '' DB default;
        //  the field disappears from the JPA mirror. See non-mapped-columns.md §3.)
        // coddiv: populated by CustomerEntityMapper.applyOthersFields from
        // customer.commercial().currency(). The "three spaces" default below
        // matches the Wingest DDL empty-value convention that represents
        // EUR (the base currency); explicit codes are '002' for USD and
        // '003' for GBP. See CustomerEntityMapper.resolveCoddiv for the
        // full mapping table.
        this.serfac = 1;           // DDL: serfac numeric(2,0) DEFAULT 1
        this.coddiv = "   ";       // DDL: coddiv char(3) DEFAULT ''  (= three spaces in char(N))

        // ----- Region 13 — Pago / Método y Condiciones (extra) -----
        // (pripag + numpag moved to CustomerEntityPaymentMethod — they are
        //  populated from the CustomerPaymentMethod VO. entpag stays here
        //  because the domain does not model it today.)
        this.entpag = 0;
        this.nopagini1 = "";
        this.nopagfin1 = "";

        // ----- Region 14 — Banco -----
        this.codban = "";
        this.nomban = "";
        this.calban = "";
        this.codposban = "";
        this.compte = "";
        this.iban = "";
        this.swift = "";
        this.mandatonum = "";
        this.mandatofecfir = LocalDateTime.of(1900, 1, 1, 0, 0);  // DDL: '19000101'

        // ----- Region 15 — Crédito / Riesgo (extra) -----
        this.numpolcre = "";
        this.diascob = 0;
        this.dudoso = false;

        // ----- Region 17 — Web / Portal -----
        this.codidi = "";

        // ----- Region 18 — Fechas / Auditoría -----
        // (tsenvsrv + fecclinac removed: bridge does NOT sync those audit
        //  datetimes — no source-of-truth on the Datom domain. The DDL
        //  columns keep their DEFAULT getdate(); the fields disappear from
        //  the JPA mirror. See non-mapped-columns.md §3 Region 18.)
        LocalDateTime now = LocalDateTime.now();    // DDL: DEFAULT getdate()
        this.fecalt = now;
        this.ts = now;
        this.comts = now;

        // ----- Region 20 — Libres -----
        this.libre1 = "";

        // ----- Region 21 — Observaciones -----
        this.obs = "";
        this.obsint = "";

        // ----- Region 24 — Flags e-factura -----
        // (esvies removed — see CustomerEntityIdentification; mapped from
        //  identificationType by CustomerEntityMapper.applyIdentification)
    }

    // =========================================================================
    // 2. Identificación / Fiscal (regiva + tipodni + tipivacl2 + tipivacli
    //    all live in CustomerEntityIdentification — nothing remains here for
    //    Region 2 after the RF-4 fiscal cleanup + the moves of tipivacl2 /
    //    tipivacli to the Identification subclass embeddable)
    // =========================================================================

    // =========================================================================
    // 3. Tipo / Clasificación (2 fields — tipcli lives in
    //    CustomerEntityCommercial via @Embedded below)
    // =========================================================================
    @Column(name = "TARCLI", nullable = false, precision = 2, scale = 0)
    private Integer tarcli;

    @Column(name = "BLOQUEAR", nullable = false)
    private boolean bloquear;

    // =========================================================================
    // 8. Contacto / Persona-Login (percon lives in CustomerEntityContact via
    //    @Embedded below; login removed because the bridge does NOT sync
    //    LOGIN — Datom allows one cliente to have several web accounts with
    //    different permissions. The DDL column keeps its NOT NULL '' DB
    //    default; the field disappears from the JPA mirror. codter also
    //    moved to CustomerEntityIdentification — mapped from groupCode by
    //    CustomerEntityMapper.resolveCodter.)
    // =========================================================================

    // =========================================================================
    // 9. Comercial / Representantes (codrep lives in CustomerEntityCommercial;
    //    codtra removed because the bridge does NOT sync CODTRA — no shipments
    //    are made from the External ERP. The DDL column keeps its NOT NULL 0
    //    DB default; the field disappears from the JPA mirror.)
    // =========================================================================
    // 12. Comercial / Configuración (3 fields — tipfac and tippor live in
    //     CustomerEntityCommercial via @Embedded below; coddiv is populated
    //     by CustomerEntityMapper.applyOthersFields from the
    //     customer.commercial().currency() VO. Mapping table:
    //       Currency.EUR → '   ' (three spaces — Wingest empty-sentinel
    //                            for the base currency)
    //       Currency.USD → '002'
    //       Currency.GBP → '003'
    //     The mapping lives in CustomerEntityMapper.resolveCoddiv; the
    //     VO is ERP-agnostic per ADR-002 §5.)
    // =========================================================================
    @Column(name = "SERFAC", nullable = false, precision = 2, scale = 0)
    private Integer serfac;

    // (codzon removed — bridge does NOT sync CODZON. See non-mapped-columns.md §3
    //  Region 12 for the canonical reference; the DDL default applies.)

    @Convert(converter = TrimmedStringConverter.class)
    @Column(name = "CODDIV", nullable = false, length = 3)
    private String coddiv;

    // =========================================================================
    // 13. Pago / Método y Condiciones (3 fields — forpag, diapag1, diapag2,
    //     pripag and numpag live in CustomerEntityPaymentMethod via
    //     @Embedded below)
    //
    //     Mapping: entpag is not modelled in the domain today; nopagini1
    //     and nopagfin1 are Datom-side calendar windows the bridge may
    //     sync in a future iteration (see customer-entity-non-mapped-columns.md
    //     §4.1). They stay here so the JPA mirror + DDL parity are
    //     preserved without a future migration.
    // =========================================================================
    @Column(name = "ENTPAG", nullable = false, precision = 3, scale = 0)
    private Integer entpag;

    @Convert(converter = TrimmedStringConverter.class)
    @Column(name = "NOPAGINI1", nullable = false, length = 5)
    private String nopagini1;

    @Convert(converter = TrimmedStringConverter.class)
    @Column(name = "NOPAGFIN1", nullable = false, length = 5)
    private String nopagfin1;

    // =========================================================================
    // 14. Banco (9 fields — mandatofecfir is the FIRST LocalDateTime field;
    //     constructor body initializes it to 1900-01-01 sentinel per #507)
    // =========================================================================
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

    // =========================================================================
    // 15. Crédito / Riesgo (3 fields — riecon lives in
    //     CustomerEntityCommercial via @Embedded below)
    // =========================================================================
    @Convert(converter = TrimmedStringConverter.class)
    @Column(name = "NUMPOLCRE", nullable = false, length = 15)
    private String numpolcre;

    @Column(name = "DIASCOB", nullable = false, precision = 3, scale = 0)
    private Integer diascob;

    @Column(name = "DUDOSO", nullable = false)
    private boolean dudoso;

    // =========================================================================
    // 17. Web / Portal (1 field — codidi is the language code)
    // =========================================================================
    @Convert(converter = TrimmedStringConverter.class)
    @Column(name = "CODIDI", nullable = false, length = 3)
    private String codidi;

    // =========================================================================
    // 18. Fechas / Auditoría (3 fields — all constructor-defaulted to
    //     LocalDateTime.now(); comts carries @UpdateTimestamp so Hibernate
    //     overwrites on UPDATE; interpretation B per #507 — bridge always
    //     sets explicit values, DB defaults are for native Wingest clients.
    //     tsenvsrv + fecclinac removed — see non-mapped-columns.md §3 Region 18)
    // =========================================================================
    @Column(name = "FECALT", nullable = false)
    private LocalDateTime fecalt;

    @Column(name = "TS", nullable = false)
    private LocalDateTime ts;

    @UpdateTimestamp
    @Column(name = "COMTS", nullable = false)
    private LocalDateTime comts;

    // (tsenvsrv + fecclinac removed — bridge does NOT sync those audit
    //  datetimes. See non-mapped-columns.md §3 Region 18; the DDL default
    //  applies.)

    // =========================================================================
    // 20. Libres (1 field — libre1 is the only Wingest free-form user field
    //     kept here after the cleanup; libre2..libre5 were removed)
    // =========================================================================
    @Column(name = "LIBRE1", nullable = false, length = 50)
    private String libre1;

    // =========================================================================
    // 21. Observaciones (2 fields — aviso/avisoadm/avisopick were removed;
    //     obs + obsint remain. obs is mapped by the bridge; obsint is
    //     "A considerar" — historically written by setUsuprop in the
    //     legacy project but the current bridge does not touch it.)
    // =========================================================================
    @Column(name = "OBS", nullable = false, length = 1048576)
    private String obs;

    @Column(name = "OBSINT", nullable = false, length = 1048576)
    private String obsint;

    // =========================================================================
    // 24. Flags e-factura (esvies moved to CustomerEntityIdentification —
    //     mapped from identificationType by CustomerEntityMapper.applyIdentification;
    //     the other 13 boolean flags were removed previously.)
    // =========================================================================

    public Integer getTarcli() { return tarcli; }
    public void setTarcli(Integer tarcli) { this.tarcli = tarcli; }

    public boolean isBloquear() { return bloquear; }
    public void setBloquear(boolean bloquear) { this.bloquear = bloquear; }

    public Integer getSerfac() { return serfac; }
    public void setSerfac(Integer serfac) { this.serfac = serfac; }

    public String getCoddiv() { return coddiv; }
    public void setCoddiv(String coddiv) { this.coddiv = coddiv; }

    public Integer getEntpag() { return entpag; }
    public void setEntpag(Integer entpag) { this.entpag = entpag; }

    public String getNopagini1() { return nopagini1; }
    public void setNopagini1(String nopagini1) { this.nopagini1 = nopagini1; }

    public String getNopagfin1() { return nopagfin1; }
    public void setNopagfin1(String nopagfin1) { this.nopagfin1 = nopagfin1; }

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

    // (tsenvsrv + fecclinac removed — bridge does NOT sync those audit
    //  datetimes. See non-mapped-columns.md §3 Region 18.)

    public String getLibre1() { return libre1; }
    public void setLibre1(String libre1) { this.libre1 = libre1; }

    public String getObs() { return obs; }
    public void setObs(String obs) { this.obs = obs; }

    public String getObsint() { return obsint; }
    public void setObsint(String obsint) { this.obsint = obsint; }
}