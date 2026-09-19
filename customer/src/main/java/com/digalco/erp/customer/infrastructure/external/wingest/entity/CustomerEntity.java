package com.digalco.erp.customer.infrastructure.external.wingest.entity;

import com.digalco.erp.customer.infrastructure.external.wingest.converter.TrimmedStringConverter;
import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.UpdateTimestamp;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * JPA mirror of the Wingest SQL Server {@code clientes} table — 163 mapped columns
 * across 25 logical regions. Lives in {@code infrastructure/external/wingest/entity/}
 * per ADR-004 §2.2 + §2.6 (the entity is adapter-specific because its column
 * names mirror the Wingest DDL verbatim).
 *
 * <h2>Annotation conventions</h2>
 *
 * <ul>
 *   <li>{@code @Id} only on {@code codcli} (REQ-CE-002). No {@code @GeneratedValue}
 *       — Datom supplies the natural client code.</li>
 *   <li>{@code @Convert(TrimmedStringConverter.class)} on all 43 {@code char(N)}
 *       fields (REQ-CE-006). Varchar fields MUST NOT have {@code @Convert}.</li>
 *   <li>{@code @UpdateTimestamp} (org.hibernate.annotations) on {@code comts} only
 *       (REQ-CE-007) — Hibernate stamps the JVM-clock LocalDateTime on every
 *       UPDATE. Other write paths (Wingest native clients) may diverge in
 *       clock source; accepted per session 2026-09-18.</li>
 *   <li>All 8 datetime fields ({@code fecalt}, {@code ts}, {@code comts},
 *       {@code tsenvsrv}, {@code fecclinac}, {@code priven}, {@code ultven},
 *       {@code mandatofecfir}) are constructor-defaulted and writable from
 *       Java. NO {@code @Generated(INSERT)}, NO {@code @ColumnDefault} (per
 *       interpretation B, engram #507). See constructor javadoc for the
 *       exact split: 5 audit fields &rarr; {@code LocalDateTime.now()}; 3 sentinel
 *       fields &rarr; {@code LocalDateTime.of(1900, 1, 1, 0, 0)} matching the DB
 *       DEFAULT '19000101'.</li>
 * </ul>
 *
 * <h2>Excluded columns (3)</h2>
 *
 * The following DDL columns are NOT mapped to Java fields and MUST NOT appear
 * in generated INSERT/UPDATE SQL:
 *
 * <ul>
 *   <li>{@code IDRECNO} — {@code int IDENTITY(1,1)} — Wingest internal
 *       surrogate key; the bridge never queries it.</li>
 *   <li>{@code UTS} — {@code timestamp} (SQL Server {@code rowversion}) —
 *       binary; no clean Java representation.</li>
 *   <li>{@code CODTIP} — {@code char(3) DEFAULT 'CLI'} — always 'CLI';
 *       Wingest-schema discriminator, not a domain concept.</li>
 * </ul>
 *
 * <h2>Date semantics</h2>
 *
 * The constructor body initializes 8 datetime fields with safe defaults so the
 * entity is valid out-of-the-box. The deferred {@code CustomerEntityMapper}
 * (in the {@code wingest-customer-adapter} change) overrides these with
 * real Datom values. Sales statistics ({@code priven}, {@code ultven}) live in
 * Datom, not Wingest — the bridge does not write these fields in normal
 * operation; the sentinel 1900-01-01 default signals "no value yet" and
 * matches the DB DEFAULT.
 *
 * <h2>Field naming convention</h2>
 *
 * Java field names are LOWERCASE Wingest column names verbatim:
 * {@code CODCLI} &rarr; {@code codcli}, {@code CIF} &rarr; {@code cif},
 * {@code MANDATOFECFIR} &rarr; {@code mandatofecfir}, etc. Snake_case DDL
 * columns ({@code CODSER_SEUR}, {@code CODPRO_SEUR}, {@code MANDATOFECFIR})
 * are mapped via {@code @Column(name = "...")} — the Java identifier is
 * camelCase ({@code codserSeur}, {@code codproSeur},
 * {@code mandatofecfir}); the DB column is UPPER_SNAKE_CASE.
 *
 * <h2>Test profile (H2 in-memory)</h2>
 *
 * The 29 IT scenarios in {@code CustomerEntityMappingIT} use H2 in
 * {@code MODE=MSSQLServer} via the test profile in
 * {@code app/src/main/resources/application-test.yml}. MSSQL activation
 * (the {@code wingest-customer-adapter} change) will replace this with
 * Testcontainers MSSQL.
 */
@Entity
@Table(name = "clientes")
public class CustomerEntity {

    public CustomerEntity() {
        // Hibernate requires a no-arg constructor.
        // Interpretation B (engram #507): the bridge is NEVER a passive
        // consumer; it always sets explicit values. The constructor provides
        // safe defaults so the entity is valid out-of-the-box. The mapper
        // (deferred to wingest-customer-adapter) overrides these with real
        // Datom values.
        //
        // 5 audit datetime fields — initialized to "now" so a freshly built
        // entity is always valid. Hibernate's @UpdateTimestamp on comts
        // overrides the constructor value on UPDATE.
        LocalDateTime now = LocalDateTime.now();
        this.fecalt = now;
        this.ts = now;
        this.comts = now;
        this.tsenvsrv = now;
        this.fecclinac = now;
        // 3 sentinel datetime fields (DB DEFAULT '19000101' / BD-side
        // "no value yet"). The bridge doesn't write these — sales stats live
        // in Datom, not Wingest.
        LocalDateTime sentinel = LocalDateTime.of(1900, 1, 1, 0, 0);
        this.mandatofecfir = sentinel;  // added in TASK-012 (Banco region)
        this.priven = sentinel;
        this.ultven = sentinel;
    }

    // =========================================================================
    // 1. Identificación / PK (4 fields)
    // =========================================================================
    @Id
    @Column(name = "CODCLI", nullable = false, precision = 7, scale = 0)
    private Integer codcli;

    @Column(name = "NOM", nullable = false, length = 120)
    private String nom;

    @Column(name = "NOMCOM", nullable = false, length = 50)
    private String nomcom;

    @Convert(converter = TrimmedStringConverter.class)
    @Column(name = "CIF", nullable = false, length = 20)
    private String cif;

    // =========================================================================
    // 2. Identificación / Fiscal (12 fields)
    // =========================================================================
    @Convert(converter = TrimmedStringConverter.class)
    @Column(name = "TIPIVACLI", nullable = false, length = 1)
    private String tipivacli;

    @Column(name = "TIPIVACL2", nullable = false, precision = 1, scale = 0)
    private Integer tipivacl2;

    @Convert(converter = TrimmedStringConverter.class)
    @Column(name = "REGIVA", nullable = false, length = 3)
    private String regiva;

    @Convert(converter = TrimmedStringConverter.class)
    @Column(name = "IDTAX1", nullable = false, length = 5)
    private String idtax1;

    @Convert(converter = TrimmedStringConverter.class)
    @Column(name = "IDTAX2", nullable = false, length = 5)
    private String idtax2;

    @Convert(converter = TrimmedStringConverter.class)
    @Column(name = "IDTAX3", nullable = false, length = 5)
    private String idtax3;

    @Column(name = "TIPODNI", nullable = false, precision = 1, scale = 0)
    private Integer tipodni;

    @Column(name = "IRPFBASTOT", nullable = false, precision = 1, scale = 0)
    private Integer irpfbastot;

    @Convert(converter = TrimmedStringConverter.class)
    @Column(name = "CODACT", nullable = false, length = 12)
    private String codact;

    @Convert(converter = TrimmedStringConverter.class)
    @Column(name = "CODEAN", nullable = false, length = 13)
    private String codean;

    @Column(name = "REGMERC", nullable = false, length = 50)
    private String regmerc;

    @Column(name = "ACTIVIDAD", nullable = false, length = 75)
    private String actividad;

    // =========================================================================
    // 3. Tipo / Clasificación (10 fields)
    // =========================================================================
    @Convert(converter = TrimmedStringConverter.class)
    @Column(name = "TIPCLI", nullable = false, length = 5)
    private String tipcli;

    @Column(name = "TARCLI", nullable = false, precision = 2, scale = 0)
    private Integer tarcli;

    @Column(name = "ACTCOM", nullable = false)
    private boolean actcom;

    @Column(name = "GRUFAC", nullable = false)
    private boolean grufac;

    @Column(name = "ENVIADO", nullable = false)
    private boolean enviado;

    @Column(name = "ESPECIAL", nullable = false)
    private boolean especial;

    @Column(name = "BLOQUEAR", nullable = false)
    private boolean bloquear;

    @Column(name = "CLIINT", nullable = false)
    private boolean cliint;

    @Column(name = "INPARARAN", nullable = false)
    private boolean inpararan;

    @Column(name = "PUNVER", nullable = false)
    private boolean punver;

    // =========================================================================
    // 4. Dirección / Principal (7 fields)
    // =========================================================================
    @Column(name = "CAL1", nullable = false, length = 100)
    private String cal1;

    @Column(name = "CAL2", nullable = false, length = 100)
    private String cal2;

    @Convert(converter = TrimmedStringConverter.class)
    @Column(name = "CODPOS", nullable = false, length = 10)
    private String codpos;

    @Column(name = "POB", nullable = false, length = 50)
    private String pob;

    @Column(name = "CODPAIS", nullable = false)
    private Integer codpais;

    @Column(name = "ESTADO", nullable = false, length = 25)
    private String estado;

    @Column(name = "PAIS", nullable = false, length = 25)
    private String pais;

    // =========================================================================
    // 5. Dirección / Envío (6 fields)
    // =========================================================================
    @Convert(converter = TrimmedStringConverter.class)
    @Column(name = "CALENV", nullable = false, length = 100)
    private String calenv;

    @Column(name = "CALENV2", nullable = false, length = 100)
    private String calenv2;

    @Convert(converter = TrimmedStringConverter.class)
    @Column(name = "CODPOSENV", nullable = false, length = 10)
    private String codposenv;

    @Column(name = "POBENV", nullable = false, length = 25)
    private String pobenv;

    @Convert(converter = TrimmedStringConverter.class)
    @Column(name = "LATITUDENV", nullable = false, length = 15)
    private String latitudenv;

    @Convert(converter = TrimmedStringConverter.class)
    @Column(name = "LONGITUDENV", nullable = false, length = 15)
    private String longitudenv;

    // =========================================================================
    // 6. Dirección / Geolocalización (4 fields — ordgeo1/2 are Long, the ONLY
    //    Long-typed numeric(N,0) fields in the entity, where N ≥ 10)
    // =========================================================================
    @Convert(converter = TrimmedStringConverter.class)
    @Column(name = "LATITUD", nullable = false, length = 15)
    private String latitud;

    @Convert(converter = TrimmedStringConverter.class)
    @Column(name = "LONGITUD", nullable = false, length = 15)
    private String longitud;

    @Column(name = "ORDGEO1", nullable = false, precision = 19, scale = 0)
    private Long ordgeo1;

    @Column(name = "ORDGEO2", nullable = false, precision = 19, scale = 0)
    private Long ordgeo2;

    // =========================================================================
    // 7. Contacto / Teléfono-Fax-Email (6 fields)
    // =========================================================================
    @Convert(converter = TrimmedStringConverter.class)
    @Column(name = "TEL1", nullable = false, length = 20)
    private String tel1;

    @Convert(converter = TrimmedStringConverter.class)
    @Column(name = "TEL2", nullable = false, length = 20)
    private String tel2;

    @Convert(converter = TrimmedStringConverter.class)
    @Column(name = "FAX", nullable = false, length = 20)
    private String fax;

    @Convert(converter = TrimmedStringConverter.class)
    @Column(name = "FAXPED", nullable = false, length = 20)
    private String faxped;

    @Convert(converter = TrimmedStringConverter.class)
    @Column(name = "TELEX", nullable = false, length = 12)
    private String telex;

    @Column(name = "EMAIL", nullable = false, length = 100)
    private String email;

    // =========================================================================
    // 8. Contacto / Persona-Login (6 fields — incl. NEW codter added in spec
    //    revision)
    // =========================================================================
    @Column(name = "PERCON", nullable = false, length = 50)
    private String percon;

    @Convert(converter = TrimmedStringConverter.class)
    @Column(name = "ACC", nullable = false, length = 15)
    private String acc;

    @Column(name = "LOGIN", nullable = false, length = 50)
    private String login;

    @Convert(converter = TrimmedStringConverter.class)
    @Column(name = "PWD", nullable = false, length = 8)
    private String pwd;

    @Convert(converter = TrimmedStringConverter.class)
    @Column(name = "CODUSU", nullable = false, length = 4)
    private String codusu;

    @Convert(converter = TrimmedStringConverter.class)
    @Column(name = "CODTER", nullable = false, length = 12)
    private String codter;

    // =========================================================================
    // 9. Comercial / Representantes (6 fields — all Integer; codtra is the
    //    transportista code, NOT a doc-related field)
    // =========================================================================
    @Column(name = "CODREP", nullable = false, precision = 7, scale = 0)
    private Integer codrep;

    @Column(name = "CODREP2", nullable = false, precision = 7, scale = 0)
    private Integer codrep2;

    @Column(name = "CODREP3", nullable = false, precision = 7, scale = 0)
    private Integer codrep3;

    @Column(name = "CODTRA", nullable = false, precision = 7, scale = 0)
    private Integer codtra;

    @Column(name = "CODRUTA", nullable = false, precision = 4, scale = 0)
    private Integer codruta;

    @Column(name = "RECORRIDO", nullable = false, precision = 7, scale = 0)
    private Integer recorrido;

    // =========================================================================
    // 10. Comercial / Comisiones (5 fields — ALL BigDecimal; first BigDecimal
    //     slice in the entity. precision=5 scale=2 per Wingest DDL)
    // =========================================================================
    @Column(name = "TANCOM", nullable = false, precision = 5, scale = 2)
    private BigDecimal tancom;

    @Column(name = "TANCOM2", nullable = false, precision = 5, scale = 2)
    private BigDecimal tancom2;

    @Column(name = "TANCOM3", nullable = false, precision = 5, scale = 2)
    private BigDecimal tancom3;

    @Column(name = "TANGASFIN", nullable = false, precision = 5, scale = 2)
    private BigDecimal tangasfin;

    @Column(name = "TANIRPF", nullable = false, precision = 5, scale = 2)
    private BigDecimal tanirpf;

    // =========================================================================
    // 11. Comercial / Descuentos (8 fields — 5 Integer codes + 3 BigDecimal
    //     descuento percentages; tandesco1/2 are precision=6 scale=2, the
    //     larger scale in the entity so far)
    // =========================================================================
    @Column(name = "CODDESFAC", nullable = false, precision = 3, scale = 0)
    private Integer coddesfac;

    @Column(name = "CODDESPRO", nullable = false, precision = 3, scale = 0)
    private Integer coddespro;

    @Column(name = "CODPREESP", nullable = false, precision = 3, scale = 0)
    private Integer codpreesp;

    @Column(name = "CODPROM", nullable = false, precision = 3, scale = 0)
    private Integer codprom;

    @Column(name = "PROMESP", nullable = false, precision = 1, scale = 0)
    private Integer promesp;

    @Column(name = "TANDESPRO", nullable = false, precision = 5, scale = 2)
    private BigDecimal tandespro;

    @Column(name = "TANDESCO1", nullable = false, precision = 6, scale = 2)
    private BigDecimal tandesco1;

    @Column(name = "TANDESCO2", nullable = false, precision = 6, scale = 2)
    private BigDecimal tandesco2;

    // =========================================================================
    // 12. Comercial / Configuración (10 fields — tipfac is the billing type
    //     (mapped to BillingType by deferred mapper); cuecon is the cuenta
    //     contable, NOT a doc number)
    // =========================================================================
    @Convert(converter = TrimmedStringConverter.class)
    @Column(name = "TIPFAC", nullable = false, length = 2)
    private String tipfac;

    @Column(name = "TIPPOR", nullable = false, length = 75)
    private String tippor;

    @Column(name = "SERFAC", nullable = false, precision = 2, scale = 0)
    private Integer serfac;

    @Column(name = "COPFAC", nullable = false, precision = 2, scale = 0)
    private Integer copfac;

    @Column(name = "COPALB", nullable = false, precision = 2, scale = 0)
    private Integer copalb;

    @Convert(converter = TrimmedStringConverter.class)
    @Column(name = "CANAL", nullable = false, length = 2)
    private String canal;

    @Convert(converter = TrimmedStringConverter.class)
    @Column(name = "CODDIV", nullable = false, length = 3)
    private String coddiv;

    @Convert(converter = TrimmedStringConverter.class)
    @Column(name = "CODZON", nullable = false, length = 5)
    private String codzon;

    @Convert(converter = TrimmedStringConverter.class)
    @Column(name = "BORNOSERVM", nullable = false, length = 4)
    private String bornoservm;

    @Convert(converter = TrimmedStringConverter.class)
    @Column(name = "CUECON", nullable = false, length = 15)
    private String cuecon;

    // =========================================================================
    // 13. Pago / Método y Condiciones (8 fields — payment method + payment
    //     terms; forpag maps to PaymentMethod enum via deferred mapper)
    // =========================================================================
    @Convert(converter = TrimmedStringConverter.class)
    @Column(name = "FORPAG", nullable = false, length = 2)
    private String forpag;

    @Column(name = "PRIPAG", nullable = false, precision = 3, scale = 0)
    private Integer pripag;

    @Column(name = "NUMPAG", nullable = false, precision = 3, scale = 0)
    private Integer numpag;

    @Column(name = "ENTPAG", nullable = false, precision = 3, scale = 0)
    private Integer entpag;

    @Column(name = "DIAPAG1", nullable = false, precision = 2, scale = 0)
    private Integer diapag1;

    @Column(name = "DIAPAG2", nullable = false, precision = 2, scale = 0)
    private Integer diapag2;

    @Convert(converter = TrimmedStringConverter.class)
    @Column(name = "NOPAGINI1", nullable = false, length = 5)
    private String nopagini1;

    @Convert(converter = TrimmedStringConverter.class)
    @Column(name = "NOPAGFIN1", nullable = false, length = 5)
    private String nopagfin1;

    // =========================================================================
    // 14. Banco (9 fields — incl. mandatofecfir, the FIRST LocalDateTime field;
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
    // 15. Crédito / Riesgo (4 fields — riecon is numeric(19,6), the BIGGEST
    //     scale in the entity; numpolcre is the nº póliza de crédito)
    // =========================================================================
    @Column(name = "RIECON", nullable = false, precision = 19, scale = 6)
    private BigDecimal riecon;

    @Convert(converter = TrimmedStringConverter.class)
    @Column(name = "NUMPOLCRE", nullable = false, length = 15)
    private String numpolcre;

    @Column(name = "DIASCOB", nullable = false, precision = 3, scale = 0)
    private Integer diascob;

    @Column(name = "DUDOSO", nullable = false)
    private boolean dudoso;

    // =========================================================================
    // 16. Almacén / Origen (3 fields — codalm is the warehouse code, origen is
    //     the origin; bornoserv is a flag for burofax-no-service)
    // =========================================================================
    @Convert(converter = TrimmedStringConverter.class)
    @Column(name = "CODALM", nullable = false, length = 5)
    private String codalm;

    @Convert(converter = TrimmedStringConverter.class)
    @Column(name = "ORIGEN", nullable = false, length = 4)
    private String origen;

    @Column(name = "BORNOSERV", nullable = false)
    private boolean bornoserv;

// =========================================================================
    // 17. Web / Portal (4 fields — codidi is the language code, pagweb the
    //    web page; webderech/webnivel are access levels)
    // =========================================================================
    @Convert(converter = TrimmedStringConverter.class)
    @Column(name = "CODIDI", nullable = false, length = 3)
    private String codidi;

    @Column(name = "WEBDERECH", nullable = false, precision = 2, scale = 0)
    private Integer webderech;

    @Column(name = "WEBNIVEL", nullable = false, precision = 2, scale = 0)
    private Integer webnivel;

    @Column(name = "PAGWEB", nullable = false, length = 100)
    private String pagweb;

    // =========================================================================
    // 18. Fechas / Auditoría (5 fields — all constructor-defaulted to
    //     LocalDateTime.now(); comts carries @UpdateTimestamp so Hibernate
    //     overwrites on UPDATE; interpretation B per #507 — bridge always
    //     sets explicit values, DB defaults are for native Wingest clients)
    // =========================================================================
    @Column(name = "FECALT", nullable = false)
    private LocalDateTime fecalt;

    @Column(name = "TS", nullable = false)
    private LocalDateTime ts;

    @UpdateTimestamp
    @Column(name = "COMTS", nullable = false)
    private LocalDateTime comts;

    @Column(name = "TSENVSRV", nullable = false)
    private LocalDateTime tsenvsrv;

    @Column(name = "FECCLINAC", nullable = false)
    private LocalDateTime fecclinac;

    // =========================================================================
    // 19. Fechas / Ventas (2 fields — constructor-defaulted to sentinel
    //     1900-01-01T00:00 matching the DB DEFAULT '19000101' per #507;
    //     sales statistics live in Datom, not Wingest — the bridge does not
    //     write these fields in normal operation)
    // =========================================================================
    @Column(name = "PRIVEN", nullable = false)
    private LocalDateTime priven;

    @Column(name = "ULTVEN", nullable = false)
    private LocalDateTime ultven;

    // =========================================================================
    // 20. Libres (5 varchar(50) — Wingest free-form user fields; the bridge
    //     passes them through transparently)
    // =========================================================================
    @Column(name = "LIBRE1", nullable = false, length = 50)
    private String libre1;

    @Column(name = "LIBRE2", nullable = false, length = 50)
    private String libre2;

    @Column(name = "LIBRE3", nullable = false, length = 50)
    private String libre3;

    @Column(name = "LIBRE4", nullable = false, length = 50)
    private String libre4;

    @Column(name = "LIBRE5", nullable = false, length = 50)
    private String libre5;

    // =========================================================================
    // 21. Observaciones (5 varchar(MAX) — long-form text fields. The Wingest
    //     DDL declares varchar(MAX); we approximate as length=1048576 (1MB) per
    //     design open question #3 (H2 + MSSQL both accept this; production
    //     schema owned by Wingest is the source of truth)
    // =========================================================================
    @Column(name = "OBS", nullable = false, length = 1048576)
    private String obs;

    @Column(name = "AVISO", nullable = false, length = 1048576)
    private String aviso;

    @Column(name = "AVISOADM", nullable = false, length = 1048576)
    private String avisoadm;

    @Column(name = "OBSINT", nullable = false, length = 1048576)
    private String obsint;

    @Column(name = "AVISOPICK", nullable = false, length = 1048576)
    private String avisopick;

    // =========================================================================
    // 22. Formatos documentos (4 varchar(50) — per-document print format
    //     templates; the bridge passes them through transparently)
    // =========================================================================
    @Column(name = "FORMATOFAC", nullable = false, length = 50)
    private String formatofac;

    @Column(name = "FORMATOALB", nullable = false, length = 50)
    private String formatoalb;

    @Column(name = "FORMATOPED", nullable = false, length = 50)
    private String formatoped;

    @Column(name = "FORMATOPRE", nullable = false, length = 50)
    private String formatopre;

    // =========================================================================
    // 23. Custom-extra (4 fields: 1 varchar(MAX) usuprop + 3 varchar)
    // =========================================================================
    @Column(name = "USUPROP", nullable = false, length = 1048576)
    private String usuprop;

    @Column(name = "HORARIOENT", nullable = false, length = 50)
    private String horarioent;

    @Column(name = "ETIFRX", nullable = false, length = 50)
    private String etifrx;

    @Column(name = "EMAILFAC", nullable = false, length = 100)
    private String emailfac;

    // =========================================================================
    // 24. Flags e-factura (14 boolean fields — all e-invoicing flags;
    //     the bridge passes them through transparently)
    // =========================================================================
    @Column(name = "IVAINCV", nullable = false)
    private boolean ivaincv;

    @Column(name = "FACMAIL", nullable = false)
    private boolean facmail;

    @Column(name = "FORFAC", nullable = false)
    private boolean forfac;

    @Column(name = "FACFIRDIG", nullable = false)
    private boolean facfirdig;

    @Column(name = "FACTURAE", nullable = false)
    private boolean facturae;

    @Column(name = "FORINT", nullable = false)
    private boolean forint;

    @Column(name = "FACCLIFAC", nullable = false)
    private boolean facclifac;

    @Column(name = "ALBMAIL", nullable = false)
    private boolean albmail;

    @Column(name = "ALBNOVAL", nullable = false)
    private boolean albnoval;

    @Column(name = "ENTPAR", nullable = false)
    private boolean entpar;

    @Column(name = "SCRAP", nullable = false)
    private boolean scrap;

    @Column(name = "PACKING", nullable = false)
    private boolean packing;

    @Column(name = "OBSOLETO", nullable = false)
    private boolean obsoleto;

    @Column(name = "ESVIES", nullable = false)
    private boolean esvies;

    // =========================================================================
    // 25. Otros (12 fields — final region; mixed types; snake_case columns
    //     CODSER_SEUR/CODPRO_SEUR mapped to camelCase codserSeur/codproSeur;
    //     condentr was renamed from typo codentr in spec #502 revision;
    //     codclifac and siiclasope were ADDED in spec #502 revision)
    // =========================================================================
    @Convert(converter = TrimmedStringConverter.class)
    @Column(name = "CONDENTR", nullable = false, length = 4)
    private String condentr;

    @Column(name = "MARGENSTOCK", nullable = false, precision = 3, scale = 0)
    private Integer margenstock;

    @Column(name = "CODOPE", nullable = false, precision = 7, scale = 0)
    private Integer codope;

    @Column(name = "CODSER_SEUR", nullable = false, precision = 4, scale = 0)
    private Integer codserSeur;

    @Column(name = "CODPRO_SEUR", nullable = false, precision = 4, scale = 0)
    private Integer codproSeur;

    @Column(name = "CONRIE", nullable = false)
    private boolean conrie;

    @Column(name = "INCHSCODE", nullable = false)
    private boolean inchscode;

    @Column(name = "EDITABLE", nullable = false)
    private boolean editable;

    @Column(name = "IPNR", nullable = false)
    private boolean ipnr;

    @Column(name = "DESOPE", nullable = false, length = 200)
    private String desope;

    @Column(name = "CODCLIFAC", nullable = false, precision = 7, scale = 0)
    private Integer codclifac;

    @Column(name = "SIICLASOPE", nullable = false, precision = 1, scale = 0)
    private Integer siiclasope;

    public Integer getCodcli() { return codcli; }
    public void setCodcli(Integer codcli) { this.codcli = codcli; }

    public String getNom() { return nom; }
    public void setNom(String nom) { this.nom = nom; }

    public String getNomcom() { return nomcom; }
    public void setNomcom(String nomcom) { this.nomcom = nomcom; }

    public String getCif() { return cif; }
    public void setCif(String cif) { this.cif = cif; }

    public String getTipivacli() { return tipivacli; }
    public void setTipivacli(String tipivacli) { this.tipivacli = tipivacli; }

    public Integer getTipivacl2() { return tipivacl2; }
    public void setTipivacl2(Integer tipivacl2) { this.tipivacl2 = tipivacl2; }

    public String getRegiva() { return regiva; }
    public void setRegiva(String regiva) { this.regiva = regiva; }

    public String getIdtax1() { return idtax1; }
    public void setIdtax1(String idtax1) { this.idtax1 = idtax1; }

    public String getIdtax2() { return idtax2; }
    public void setIdtax2(String idtax2) { this.idtax2 = idtax2; }

    public String getIdtax3() { return idtax3; }
    public void setIdtax3(String idtax3) { this.idtax3 = idtax3; }

    public Integer getTipodni() { return tipodni; }
    public void setTipodni(Integer tipodni) { this.tipodni = tipodni; }

    public Integer getIrpfbastot() { return irpfbastot; }
    public void setIrpfbastot(Integer irpfbastot) { this.irpfbastot = irpfbastot; }

    public String getCodact() { return codact; }
    public void setCodact(String codact) { this.codact = codact; }

    public String getCodean() { return codean; }
    public void setCodean(String codean) { this.codean = codean; }

    public String getRegmerc() { return regmerc; }
    public void setRegmerc(String regmerc) { this.regmerc = regmerc; }

    public String getActividad() { return actividad; }
    public void setActividad(String actividad) { this.actividad = actividad; }

    public String getTipcli() { return tipcli; }
    public void setTipcli(String tipcli) { this.tipcli = tipcli; }

    public Integer getTarcli() { return tarcli; }
    public void setTarcli(Integer tarcli) { this.tarcli = tarcli; }

    public boolean isActcom() { return actcom; }
    public void setActcom(boolean actcom) { this.actcom = actcom; }

    public boolean isGrufac() { return grufac; }
    public void setGrufac(boolean grufac) { this.grufac = grufac; }

    public boolean isEnviado() { return enviado; }
    public void setEnviado(boolean enviado) { this.enviado = enviado; }

    public boolean isEspecial() { return especial; }
    public void setEspecial(boolean especial) { this.especial = especial; }

    public boolean isBloquear() { return bloquear; }
    public void setBloquear(boolean bloquear) { this.bloquear = bloquear; }

    public boolean isCliint() { return cliint; }
    public void setCliint(boolean cliint) { this.cliint = cliint; }

    public boolean isInpararan() { return inpararan; }
    public void setInpararan(boolean inpararan) { this.inpararan = inpararan; }

    public boolean isPunver() { return punver; }
    public void setPunver(boolean punver) { this.punver = punver; }

    public String getCal1() { return cal1; }
    public void setCal1(String cal1) { this.cal1 = cal1; }

    public String getCal2() { return cal2; }
    public void setCal2(String cal2) { this.cal2 = cal2; }

    public String getCodpos() { return codpos; }
    public void setCodpos(String codpos) { this.codpos = codpos; }

    public String getPob() { return pob; }
    public void setPob(String pob) { this.pob = pob; }

    public Integer getCodpais() { return codpais; }
    public void setCodpais(Integer codpais) { this.codpais = codpais; }

    public String getEstado() { return estado; }
    public void setEstado(String estado) { this.estado = estado; }

    public String getPais() { return pais; }
    public void setPais(String pais) { this.pais = pais; }

    public String getCalenv() { return calenv; }
    public void setCalenv(String calenv) { this.calenv = calenv; }

    public String getCalenv2() { return calenv2; }
    public void setCalenv2(String calenv2) { this.calenv2 = calenv2; }

    public String getCodposenv() { return codposenv; }
    public void setCodposenv(String codposenv) { this.codposenv = codposenv; }

    public String getPobenv() { return pobenv; }
    public void setPobenv(String pobenv) { this.pobenv = pobenv; }

    public String getLatitudenv() { return latitudenv; }
    public void setLatitudenv(String latitudenv) { this.latitudenv = latitudenv; }

    public String getLongitudenv() { return longitudenv; }
    public void setLongitudenv(String longitudenv) { this.longitudenv = longitudenv; }

    public String getLatitud() { return latitud; }
    public void setLatitud(String latitud) { this.latitud = latitud; }

    public String getLongitud() { return longitud; }
    public void setLongitud(String longitud) { this.longitud = longitud; }

    public Long getOrdgeo1() { return ordgeo1; }
    public void setOrdgeo1(Long ordgeo1) { this.ordgeo1 = ordgeo1; }

    public Long getOrdgeo2() { return ordgeo2; }
    public void setOrdgeo2(Long ordgeo2) { this.ordgeo2 = ordgeo2; }

    public String getTel1() { return tel1; }
    public void setTel1(String tel1) { this.tel1 = tel1; }

    public String getTel2() { return tel2; }
    public void setTel2(String tel2) { this.tel2 = tel2; }

    public String getFax() { return fax; }
    public void setFax(String fax) { this.fax = fax; }

    public String getFaxped() { return faxped; }
    public void setFaxped(String faxped) { this.faxped = faxped; }

    public String getTelex() { return telex; }
    public void setTelex(String telex) { this.telex = telex; }

    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }

    public String getPercon() { return percon; }
    public void setPercon(String percon) { this.percon = percon; }

    public String getAcc() { return acc; }
    public void setAcc(String acc) { this.acc = acc; }

    public String getLogin() { return login; }
    public void setLogin(String login) { this.login = login; }

    public String getPwd() { return pwd; }
    public void setPwd(String pwd) { this.pwd = pwd; }

    public String getCodusu() { return codusu; }
    public void setCodusu(String codusu) { this.codusu = codusu; }

    public String getCodter() { return codter; }
    public void setCodter(String codter) { this.codter = codter; }

    public Integer getCodrep() { return codrep; }
    public void setCodrep(Integer codrep) { this.codrep = codrep; }

    public Integer getCodrep2() { return codrep2; }
    public void setCodrep2(Integer codrep2) { this.codrep2 = codrep2; }

    public Integer getCodrep3() { return codrep3; }
    public void setCodrep3(Integer codrep3) { this.codrep3 = codrep3; }

    public Integer getCodtra() { return codtra; }
    public void setCodtra(Integer codtra) { this.codtra = codtra; }

    public Integer getCodruta() { return codruta; }
    public void setCodruta(Integer codruta) { this.codruta = codruta; }

    public Integer getRecorrido() { return recorrido; }
    public void setRecorrido(Integer recorrido) { this.recorrido = recorrido; }

    public BigDecimal getTancom() { return tancom; }
    public void setTancom(BigDecimal tancom) { this.tancom = tancom; }

    public BigDecimal getTancom2() { return tancom2; }
    public void setTancom2(BigDecimal tancom2) { this.tancom2 = tancom2; }

    public BigDecimal getTancom3() { return tancom3; }
    public void setTancom3(BigDecimal tancom3) { this.tancom3 = tancom3; }

    public BigDecimal getTangasfin() { return tangasfin; }
    public void setTangasfin(BigDecimal tangasfin) { this.tangasfin = tangasfin; }

    public BigDecimal getTanirpf() { return tanirpf; }
    public void setTanirpf(BigDecimal tanirpf) { this.tanirpf = tanirpf; }

    public Integer getCoddesfac() { return coddesfac; }
    public void setCoddesfac(Integer coddesfac) { this.coddesfac = coddesfac; }

    public Integer getCoddespro() { return coddespro; }
    public void setCoddespro(Integer coddespro) { this.coddespro = coddespro; }

    public Integer getCodpreesp() { return codpreesp; }
    public void setCodpreesp(Integer codpreesp) { this.codpreesp = codpreesp; }

    public Integer getCodprom() { return codprom; }
    public void setCodprom(Integer codprom) { this.codprom = codprom; }

    public Integer getPromesp() { return promesp; }
    public void setPromesp(Integer promesp) { this.promesp = promesp; }

    public BigDecimal getTandespro() { return tandespro; }
    public void setTandespro(BigDecimal tandespro) { this.tandespro = tandespro; }

    public BigDecimal getTandesco1() { return tandesco1; }
    public void setTandesco1(BigDecimal tandesco1) { this.tandesco1 = tandesco1; }

    public BigDecimal getTandesco2() { return tandesco2; }
    public void setTandesco2(BigDecimal tandesco2) { this.tandesco2 = tandesco2; }

    public String getTipfac() { return tipfac; }
    public void setTipfac(String tipfac) { this.tipfac = tipfac; }

    public String getTippor() { return tippor; }
    public void setTippor(String tippor) { this.tippor = tippor; }

    public Integer getSerfac() { return serfac; }
    public void setSerfac(Integer serfac) { this.serfac = serfac; }

    public Integer getCopfac() { return copfac; }
    public void setCopfac(Integer copfac) { this.copfac = copfac; }

    public Integer getCopalb() { return copalb; }
    public void setCopalb(Integer copalb) { this.copalb = copalb; }

    public String getCanal() { return canal; }
    public void setCanal(String canal) { this.canal = canal; }

    public String getCoddiv() { return coddiv; }
    public void setCoddiv(String coddiv) { this.coddiv = coddiv; }

    public String getCodzon() { return codzon; }
    public void setCodzon(String codzon) { this.codzon = codzon; }

    public String getBornoservm() { return bornoservm; }
    public void setBornoservm(String bornoservm) { this.bornoservm = bornoservm; }

    public String getCuecon() { return cuecon; }
    public void setCuecon(String cuecon) { this.cuecon = cuecon; }

    public String getForpag() { return forpag; }
    public void setForpag(String forpag) { this.forpag = forpag; }

    public Integer getPripag() { return pripag; }
    public void setPripag(Integer pripag) { this.pripag = pripag; }

    public Integer getNumpag() { return numpag; }
    public void setNumpag(Integer numpag) { this.numpag = numpag; }

    public Integer getEntpag() { return entpag; }
    public void setEntpag(Integer entpag) { this.entpag = entpag; }

    public Integer getDiapag1() { return diapag1; }
    public void setDiapag1(Integer diapag1) { this.diapag1 = diapag1; }

    public Integer getDiapag2() { return diapag2; }
    public void setDiapag2(Integer diapag2) { this.diapag2 = diapag2; }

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

    public BigDecimal getRiecon() { return riecon; }
    public void setRiecon(BigDecimal riecon) { this.riecon = riecon; }

    public String getNumpolcre() { return numpolcre; }
    public void setNumpolcre(String numpolcre) { this.numpolcre = numpolcre; }

    public Integer getDiascob() { return diascob; }
    public void setDiascob(Integer diascob) { this.diascob = diascob; }

    public boolean isDudoso() { return dudoso; }
    public void setDudoso(boolean dudoso) { this.dudoso = dudoso; }

    public String getCodalm() { return codalm; }
    public void setCodalm(String codalm) { this.codalm = codalm; }

    public String getOrigen() { return origen; }
    public void setOrigen(String origen) { this.origen = origen; }

    public boolean isBornoserv() { return bornoserv; }
    public void setBornoserv(boolean bornoserv) { this.bornoserv = bornoserv; }

    public String getCodidi() { return codidi; }
    public void setCodidi(String codidi) { this.codidi = codidi; }

    public Integer getWebderech() { return webderech; }
    public void setWebderech(Integer webderech) { this.webderech = webderech; }

    public Integer getWebnivel() { return webnivel; }
    public void setWebnivel(Integer webnivel) { this.webnivel = webnivel; }

    public String getPagweb() { return pagweb; }
    public void setPagweb(String pagweb) { this.pagweb = pagweb; }

    public LocalDateTime getFecalt() { return fecalt; }
    public void setFecalt(LocalDateTime fecalt) { this.fecalt = fecalt; }

    public LocalDateTime getTs() { return ts; }
    public void setTs(LocalDateTime ts) { this.ts = ts; }

    public LocalDateTime getComts() { return comts; }
    public void setComts(LocalDateTime comts) { this.comts = comts; }

    public LocalDateTime getTsenvsrv() { return tsenvsrv; }
    public void setTsenvsrv(LocalDateTime tsenvsrv) { this.tsenvsrv = tsenvsrv; }

    public LocalDateTime getFecclinac() { return fecclinac; }
    public void setFecclinac(LocalDateTime fecclinac) { this.fecclinac = fecclinac; }

    public LocalDateTime getPriven() { return priven; }
    public void setPriven(LocalDateTime priven) { this.priven = priven; }

    public LocalDateTime getUltven() { return ultven; }
    public void setUltven(LocalDateTime ultven) { this.ultven = ultven; }

    public String getLibre1() { return libre1; }
    public void setLibre1(String libre1) { this.libre1 = libre1; }

    public String getLibre2() { return libre2; }
    public void setLibre2(String libre2) { this.libre2 = libre2; }

    public String getLibre3() { return libre3; }
    public void setLibre3(String libre3) { this.libre3 = libre3; }

    public String getLibre4() { return libre4; }
    public void setLibre4(String libre4) { this.libre4 = libre4; }

    public String getLibre5() { return libre5; }
    public void setLibre5(String libre5) { this.libre5 = libre5; }

    public String getObs() { return obs; }
    public void setObs(String obs) { this.obs = obs; }

    public String getAviso() { return aviso; }
    public void setAviso(String aviso) { this.aviso = aviso; }

    public String getAvisoadm() { return avisoadm; }
    public void setAvisoadm(String avisoadm) { this.avisoadm = avisoadm; }

    public String getObsint() { return obsint; }
    public void setObsint(String obsint) { this.obsint = obsint; }

    public String getAvisopick() { return avisopick; }
    public void setAvisopick(String avisopick) { this.avisopick = avisopick; }

    public String getFormatofac() { return formatofac; }
    public void setFormatofac(String formatofac) { this.formatofac = formatofac; }

    public String getFormatoalb() { return formatoalb; }
    public void setFormatoalb(String formatoalb) { this.formatoalb = formatoalb; }

    public String getFormatoped() { return formatoped; }
    public void setFormatoped(String formatoped) { this.formatoped = formatoped; }

    public String getFormatopre() { return formatopre; }
    public void setFormatopre(String formatopre) { this.formatopre = formatopre; }

    public String getUsuprop() { return usuprop; }
    public void setUsuprop(String usuprop) { this.usuprop = usuprop; }

    public String getHorarioent() { return horarioent; }
    public void setHorarioent(String horarioent) { this.horarioent = horarioent; }

    public String getEtifrx() { return etifrx; }
    public void setEtifrx(String etifrx) { this.etifrx = etifrx; }

    public String getEmailfac() { return emailfac; }
    public void setEmailfac(String emailfac) { this.emailfac = emailfac; }

    public boolean isIvaincv() { return ivaincv; }
    public void setIvaincv(boolean ivaincv) { this.ivaincv = ivaincv; }

    public boolean isFacmail() { return facmail; }
    public void setFacmail(boolean facmail) { this.facmail = facmail; }

    public boolean isForfac() { return forfac; }
    public void setForfac(boolean forfac) { this.forfac = forfac; }

    public boolean isFacfirdig() { return facfirdig; }
    public void setFacfirdig(boolean facfirdig) { this.facfirdig = facfirdig; }

    public boolean isFacturae() { return facturae; }
    public void setFacturae(boolean facturae) { this.facturae = facturae; }

    public boolean isForint() { return forint; }
    public void setForint(boolean forint) { this.forint = forint; }

    public boolean isFacclifac() { return facclifac; }
    public void setFacclifac(boolean facclifac) { this.facclifac = facclifac; }

    public boolean isAlbmail() { return albmail; }
    public void setAlbmail(boolean albmail) { this.albmail = albmail; }

    public boolean isAlbnoval() { return albnoval; }
    public void setAlbnoval(boolean albnoval) { this.albnoval = albnoval; }

    public boolean isEntpar() { return entpar; }
    public void setEntpar(boolean entpar) { this.entpar = entpar; }

    public boolean isScrap() { return scrap; }
    public void setScrap(boolean scrap) { this.scrap = scrap; }

    public boolean isPacking() { return packing; }
    public void setPacking(boolean packing) { this.packing = packing; }

    public boolean isObsoleto() { return obsoleto; }
    public void setObsoleto(boolean obsoleto) { this.obsoleto = obsoleto; }

    public boolean isEsvies() { return esvies; }
    public void setEsvies(boolean esvies) { this.esvies = esvies; }

    public String getCondentr() { return condentr; }
    public void setCondentr(String condentr) { this.condentr = condentr; }

    public Integer getMargenstock() { return margenstock; }
    public void setMargenstock(Integer margenstock) { this.margenstock = margenstock; }

    public Integer getCodope() { return codope; }
    public void setCodope(Integer codope) { this.codope = codope; }

    public Integer getCodserSeur() { return codserSeur; }
    public void setCodserSeur(Integer codserSeur) { this.codserSeur = codserSeur; }

    public Integer getCodproSeur() { return codproSeur; }
    public void setCodproSeur(Integer codproSeur) { this.codproSeur = codproSeur; }

    public boolean isConrie() { return conrie; }
    public void setConrie(boolean conrie) { this.conrie = conrie; }

    public boolean isInchscode() { return inchscode; }
    public void setInchscode(boolean inchscode) { this.inchscode = inchscode; }

    public boolean isEditable() { return editable; }
    public void setEditable(boolean editable) { this.editable = editable; }

    public boolean isIpnr() { return ipnr; }
    public void setIpnr(boolean ipnr) { this.ipnr = ipnr; }

    public String getDesope() { return desope; }
    public void setDesope(String desope) { this.desope = desope; }

    public Integer getCodclifac() { return codclifac; }
    public void setCodclifac(Integer codclifac) { this.codclifac = codclifac; }

    public Integer getSiiclasope() { return siiclasope; }
    public void setSiiclasope(Integer siiclasope) { this.siiclasope = siiclasope; }
}
