package com.digalco.erp.customer.infrastructure.external.wingest.entity;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;

/**
 * Object Mother for {@link CustomerEntity}.
 *
 * <p>Provides a builder that starts from a "valid baseline" entity with sensible
 * defaults for every NOT NULL field, so each IT scenario only overrides the
 * fields it actually cares about.
 *
 * <p>Usage:
 * <pre>
 * CustomerEntity e = CustomerEntityMother.aValidCustomer()
 *     .withCodcli(1234567)
 *     .withTipcli("PAR")
 *     .withActcom(true)
 *     .build();
 * </pre>
 *
 * <p>The defaults cover Regions 1, 2, and 3 (currently 26 fields). Future regions
 * MUST update {@link #DEFAULTS} when added — the test that asserts
 * "all NOT NULL fields covered" lives in TASK-021.
 *
 * <p>This class is test-only and lives under {@code src/test/java}. Production code
 * never imports it.
 */
public final class CustomerEntityMother {

    private final Map<String, Object> overrides = new HashMap<>();
    private final Map<String, Object> defaults = defaultFieldValues();

    private CustomerEntityMother() {}

    public static CustomerEntityMother aValidCustomer() {
        return new CustomerEntityMother();
    }

    public CustomerEntityMother with(String fieldName, Object value) {
        overrides.put(fieldName, value);
        return this;
    }

    public CustomerEntityMother withCodcli(int codcli) { return with("codcli", codcli); }
    public CustomerEntityMother withNom(String nom) { return with("nom", nom); }
    public CustomerEntityMother withNomcom(String nomcom) { return with("nomcom", nomcom); }
    public CustomerEntityMother withCif(String cif) { return with("cif", cif); }

    public CustomerEntityMother withTipivacli(String tipivacli) { return with("tipivacli", tipivacli); }
    public CustomerEntityMother withTipivacl2(Integer tipivacl2) { return with("tipivacl2", tipivacl2); }
    public CustomerEntityMother withRegiva(String regiva) { return with("regiva", regiva); }
    public CustomerEntityMother withIdtax1(String idtax1) { return with("idtax1", idtax1); }
    public CustomerEntityMother withIdtax2(String idtax2) { return with("idtax2", idtax2); }
    public CustomerEntityMother withIdtax3(String idtax3) { return with("idtax3", idtax3); }
    public CustomerEntityMother withTipodni(Integer tipodni) { return with("tipodni", tipodni); }
    public CustomerEntityMother withIrpfbastot(Integer irpfbastot) { return with("irpfbastot", irpfbastot); }
    public CustomerEntityMother withCodact(String codact) { return with("codact", codact); }
    public CustomerEntityMother withCodean(String codean) { return with("codean", codean); }
    public CustomerEntityMother withRegmerc(String regmerc) { return with("regmerc", regmerc); }
    public CustomerEntityMother withActividad(String actividad) { return with("actividad", actividad); }

    public CustomerEntityMother withTipcli(String tipcli) { return with("tipcli", tipcli); }
    public CustomerEntityMother withTarcli(Integer tarcli) { return with("tarcli", tarcli); }
    public CustomerEntityMother withActcom(boolean actcom) { return with("actcom", actcom); }
    public CustomerEntityMother withGrufac(boolean grufac) { return with("grufac", grufac); }
    public CustomerEntityMother withEnviado(boolean enviado) { return with("enviado", enviado); }
    public CustomerEntityMother withEspecial(boolean especial) { return with("especial", especial); }
    public CustomerEntityMother withBloquear(boolean bloquear) { return with("bloquear", bloquear); }
    public CustomerEntityMother withCliint(boolean cliint) { return with("cliint", cliint); }
    public CustomerEntityMother withInpararan(boolean inpararan) { return with("inpararan", inpararan); }
    public CustomerEntityMother withPunver(boolean punver) { return with("punver", punver); }

    public CustomerEntityMother withCal1(String cal1) { return with("cal1", cal1); }
    public CustomerEntityMother withCal2(String cal2) { return with("cal2", cal2); }
    public CustomerEntityMother withCodpos(String codpos) { return with("codpos", codpos); }
    public CustomerEntityMother withPob(String pob) { return with("pob", pob); }
    public CustomerEntityMother withCodpais(Integer codpais) { return with("codpais", codpais); }
    public CustomerEntityMother withEstado(String estado) { return with("estado", estado); }
    public CustomerEntityMother withPais(String pais) { return with("pais", pais); }

    public CustomerEntityMother withCalenv(String calenv) { return with("calenv", calenv); }
    public CustomerEntityMother withCalenv2(String calenv2) { return with("calenv2", calenv2); }
    public CustomerEntityMother withCodposenv(String codposenv) { return with("codposenv", codposenv); }
    public CustomerEntityMother withPobenv(String pobenv) { return with("pobenv", pobenv); }
    public CustomerEntityMother withLatitudenv(String latitudenv) { return with("latitudenv", latitudenv); }
    public CustomerEntityMother withLongitudenv(String longitudenv) { return with("longitudenv", longitudenv); }

    public CustomerEntityMother withLatitud(String latitud) { return with("latitud", latitud); }
    public CustomerEntityMother withLongitud(String longitud) { return with("longitud", longitud); }
    public CustomerEntityMother withOrdgeo1(Long ordgeo1) { return with("ordgeo1", ordgeo1); }
    public CustomerEntityMother withOrdgeo2(Long ordgeo2) { return with("ordgeo2", ordgeo2); }

    public CustomerEntityMother withTel1(String tel1) { return with("tel1", tel1); }
    public CustomerEntityMother withTel2(String tel2) { return with("tel2", tel2); }
    public CustomerEntityMother withFax(String fax) { return with("fax", fax); }
    public CustomerEntityMother withFaxped(String faxped) { return with("faxped", faxped); }
    public CustomerEntityMother withTelex(String telex) { return with("telex", telex); }
    public CustomerEntityMother withEmail(String email) { return with("email", email); }

    public CustomerEntityMother withPercon(String percon) { return with("percon", percon); }
    public CustomerEntityMother withAcc(String acc) { return with("acc", acc); }
    public CustomerEntityMother withLogin(String login) { return with("login", login); }
    public CustomerEntityMother withPwd(String pwd) { return with("pwd", pwd); }
    public CustomerEntityMother withCodusu(String codusu) { return with("codusu", codusu); }
    public CustomerEntityMother withCodter(String codter) { return with("codter", codter); }

    public CustomerEntityMother withCodrep(Integer codrep) { return with("codrep", codrep); }
    public CustomerEntityMother withCodrep2(Integer codrep2) { return with("codrep2", codrep2); }
    public CustomerEntityMother withCodrep3(Integer codrep3) { return with("codrep3", codrep3); }
    public CustomerEntityMother withCodtra(Integer codtra) { return with("codtra", codtra); }
    public CustomerEntityMother withCodruta(Integer codruta) { return with("codruta", codruta); }
    public CustomerEntityMother withRecorrido(Integer recorrido) { return with("recorrido", recorrido); }

    public CustomerEntityMother withTancom(BigDecimal tancom) { return with("tancom", tancom); }
    public CustomerEntityMother withTancom2(BigDecimal tancom2) { return with("tancom2", tancom2); }
    public CustomerEntityMother withTancom3(BigDecimal tancom3) { return with("tancom3", tancom3); }
    public CustomerEntityMother withTangasfin(BigDecimal tangasfin) { return with("tangasfin", tangasfin); }
    public CustomerEntityMother withTanirpf(BigDecimal tanirpf) { return with("tanirpf", tanirpf); }

    public CustomerEntityMother withCoddesfac(Integer coddesfac) { return with("coddesfac", coddesfac); }
    public CustomerEntityMother withCoddespro(Integer coddespro) { return with("coddespro", coddespro); }
    public CustomerEntityMother withCodpreesp(Integer codpreesp) { return with("codpreesp", codpreesp); }
    public CustomerEntityMother withCodprom(Integer codprom) { return with("codprom", codprom); }
    public CustomerEntityMother withPromesp(Integer promesp) { return with("promesp", promesp); }
    public CustomerEntityMother withTandespro(BigDecimal tandespro) { return with("tandespro", tandespro); }
    public CustomerEntityMother withTandesco1(BigDecimal tandesco1) { return with("tandesco1", tandesco1); }
    public CustomerEntityMother withTandesco2(BigDecimal tandesco2) { return with("tandesco2", tandesco2); }

    public CustomerEntityMother withTipfac(String tipfac) { return with("tipfac", tipfac); }
    public CustomerEntityMother withTippor(String tippor) { return with("tippor", tippor); }
    public CustomerEntityMother withSerfac(Integer serfac) { return with("serfac", serfac); }
    public CustomerEntityMother withCopfac(Integer copfac) { return with("copfac", copfac); }
    public CustomerEntityMother withCopalb(Integer copalb) { return with("copalb", copalb); }
    public CustomerEntityMother withCanal(String canal) { return with("canal", canal); }
    public CustomerEntityMother withCoddiv(String coddiv) { return with("coddiv", coddiv); }
    public CustomerEntityMother withCodzon(String codzon) { return with("codzon", codzon); }
    public CustomerEntityMother withBornoservm(String bornoservm) { return with("bornoservm", bornoservm); }
    public CustomerEntityMother withCuecon(String cuecon) { return with("cuecon", cuecon); }

    public CustomerEntityMother withForpag(String forpag) { return with("forpag", forpag); }
    public CustomerEntityMother withPripag(Integer pripag) { return with("pripag", pripag); }
    public CustomerEntityMother withNumpag(Integer numpag) { return with("numpag", numpag); }
    public CustomerEntityMother withEntpag(Integer entpag) { return with("entpag", entpag); }
    public CustomerEntityMother withDiapag1(Integer diapag1) { return with("diapag1", diapag1); }
    public CustomerEntityMother withDiapag2(Integer diapag2) { return with("diapag2", diapag2); }
    public CustomerEntityMother withNopagini1(String nopagini1) { return with("nopagini1", nopagini1); }
    public CustomerEntityMother withNopagfin1(String nopagfin1) { return with("nopagfin1", nopagfin1); }

    public CustomerEntityMother withCodban(String codban) { return with("codban", codban); }
    public CustomerEntityMother withNomban(String nomban) { return with("nomban", nomban); }
    public CustomerEntityMother withCalban(String calban) { return with("calban", calban); }
    public CustomerEntityMother withCodposban(String codposban) { return with("codposban", codposban); }
    public CustomerEntityMother withCompte(String compte) { return with("compte", compte); }
    public CustomerEntityMother withIban(String iban) { return with("iban", iban); }
    public CustomerEntityMother withSwift(String swift) { return with("swift", swift); }
    public CustomerEntityMother withMandatonum(String mandatonum) { return with("mandatonum", mandatonum); }
    public CustomerEntityMother withMandatofecfir(LocalDateTime mandatofecfir) { return with("mandatofecfir", mandatofecfir); }

    public CustomerEntityMother withRiecon(BigDecimal riecon) { return with("riecon", riecon); }
    public CustomerEntityMother withNumpolcre(String numpolcre) { return with("numpolcre", numpolcre); }
    public CustomerEntityMother withDiascob(Integer diascob) { return with("diascob", diascob); }
    public CustomerEntityMother withDudoso(boolean dudoso) { return with("dudoso", dudoso); }

    public CustomerEntityMother withCodalm(String codalm) { return with("codalm", codalm); }
    public CustomerEntityMother withOrigen(String origen) { return with("origen", origen); }
    public CustomerEntityMother withBornoserv(boolean bornoserv) { return with("bornoserv", bornoserv); }

    public CustomerEntityMother withCodidi(String codidi) { return with("codidi", codidi); }
    public CustomerEntityMother withWebderech(Integer webderech) { return with("webderech", webderech); }
    public CustomerEntityMother withWebnivel(Integer webnivel) { return with("webnivel", webnivel); }
    public CustomerEntityMother withPagweb(String pagweb) { return with("pagweb", pagweb); }

    public CustomerEntityMother withFecalt(LocalDateTime fecalt) { return with("fecalt", fecalt); }
    public CustomerEntityMother withTs(LocalDateTime ts) { return with("ts", ts); }
    public CustomerEntityMother withComts(LocalDateTime comts) { return with("comts", comts); }
    public CustomerEntityMother withTsenvsrv(LocalDateTime tsenvsrv) { return with("tsenvsrv", tsenvsrv); }
    public CustomerEntityMother withFecclinac(LocalDateTime fecclinac) { return with("fecclinac", fecclinac); }
    public CustomerEntityMother withPriven(LocalDateTime priven) { return with("priven", priven); }
    public CustomerEntityMother withUltven(LocalDateTime ultven) { return with("ultven", ultven); }

    public CustomerEntityMother withLibre1(String libre1) { return with("libre1", libre1); }
    public CustomerEntityMother withLibre2(String libre2) { return with("libre2", libre2); }
    public CustomerEntityMother withLibre3(String libre3) { return with("libre3", libre3); }
    public CustomerEntityMother withLibre4(String libre4) { return with("libre4", libre4); }
    public CustomerEntityMother withLibre5(String libre5) { return with("libre5", libre5); }

    public CustomerEntityMother withObs(String obs) { return with("obs", obs); }
    public CustomerEntityMother withAviso(String aviso) { return with("aviso", aviso); }
    public CustomerEntityMother withAvisoadm(String avisoadm) { return with("avisoadm", avisoadm); }
    public CustomerEntityMother withObsint(String obsint) { return with("obsint", obsint); }
    public CustomerEntityMother withAvisopick(String avisopick) { return with("avisopick", avisopick); }

    public CustomerEntityMother withFormatofac(String formatofac) { return with("formatofac", formatofac); }
    public CustomerEntityMother withFormatoalb(String formatoalb) { return with("formatoalb", formatoalb); }
    public CustomerEntityMother withFormatoped(String formatoped) { return with("formatoped", formatoped); }
    public CustomerEntityMother withFormatopre(String formatopre) { return with("formatopre", formatopre); }

    public CustomerEntityMother withUsuprop(String usuprop) { return with("usuprop", usuprop); }
    public CustomerEntityMother withHorarioent(String horarioent) { return with("horarioent", horarioent); }
    public CustomerEntityMother withEtifrx(String etifrx) { return with("etifrx", etifrx); }
    public CustomerEntityMother withEmailfac(String emailfac) { return with("emailfac", emailfac); }

    public CustomerEntityMother withIvaincv(boolean ivaincv) { return with("ivaincv", ivaincv); }
    public CustomerEntityMother withFacmail(boolean facmail) { return with("facmail", facmail); }
    public CustomerEntityMother withForfac(boolean forfac) { return with("forfac", forfac); }
    public CustomerEntityMother withFacfirdig(boolean facfirdig) { return with("facfirdig", facfirdig); }
    public CustomerEntityMother withFacturae(boolean facturae) { return with("facturae", facturae); }
    public CustomerEntityMother withForint(boolean forint) { return with("forint", forint); }
    public CustomerEntityMother withFacclifac(boolean facclifac) { return with("facclifac", facclifac); }
    public CustomerEntityMother withAlbmail(boolean albmail) { return with("albmail", albmail); }
    public CustomerEntityMother withAlbnoval(boolean albnoval) { return with("albnoval", albnoval); }
    public CustomerEntityMother withEntpar(boolean entpar) { return with("entpar", entpar); }
    public CustomerEntityMother withScrap(boolean scrap) { return with("scrap", scrap); }
    public CustomerEntityMother withPacking(boolean packing) { return with("packing", packing); }
    public CustomerEntityMother withObsoleto(boolean obsoleto) { return with("obsoleto", obsoleto); }
    public CustomerEntityMother withEsvies(boolean esvies) { return with("esvies", esvies); }

    public CustomerEntityMother withCondentr(String condentr) { return with("condentr", condentr); }
    public CustomerEntityMother withMargenstock(Integer margenstock) { return with("margenstock", margenstock); }
    public CustomerEntityMother withCodope(Integer codope) { return with("codope", codope); }
    public CustomerEntityMother withCodserSeur(Integer codserSeur) { return with("codserSeur", codserSeur); }
    public CustomerEntityMother withCodproSeur(Integer codproSeur) { return with("codproSeur", codproSeur); }

    public CustomerEntityMother withConrie(boolean conrie) { return with("conrie", conrie); }
    public CustomerEntityMother withInchscode(boolean inchscode) { return with("inchscode", inchscode); }
    public CustomerEntityMother withEditable(boolean editable) { return with("editable", editable); }
    public CustomerEntityMother withIpnr(boolean ipnr) { return with("ipnr", ipnr); }
    public CustomerEntityMother withDesope(String desope) { return with("desope", desope); }
    public CustomerEntityMother withCodclifac(Integer codclifac) { return with("codclifac", codclifac); }
    public CustomerEntityMother withSiiclasope(Integer siiclasope) { return with("siiclasope", siiclasope); }

    public CustomerEntity build() {
        // Apply defaults first, then overrides
        Map<String, Object> merged = new HashMap<>(defaults);
        merged.putAll(overrides);

        CustomerEntity e = new CustomerEntity();
        for (Map.Entry<String, Object> entry : merged.entrySet()) {
            try {
                java.lang.reflect.Field f = CustomerEntity.class.getDeclaredField(entry.getKey());
                f.setAccessible(true);
                f.set(e, entry.getValue());
            } catch (NoSuchFieldException ex) {
                throw new IllegalStateException(
                    "CustomerEntityMother references field '" + entry.getKey()
                        + "' which doesn't exist on CustomerEntity. "
                        + "Update the defaults map when fields are added/renamed.",
                    ex);
            } catch (IllegalAccessException ex) {
                throw new IllegalStateException("Cannot set field " + entry.getKey(), ex);
            }
        }
        return e;
    }

    private static Map<String, Object> defaultFieldValues() {
        Map<String, Object> d = new HashMap<>();

        // Region 1 — Identificación / PK
        d.put("codcli", 999999);  // overridden by every test via withCodcli
        d.put("nom", "DEFAULT NOMBRE S.L.");
        d.put("nomcom", "DEFAULT NOMBRE COMERCIAL");
        d.put("cif", "B00000000");

        // Region 2 — Identificación / Fiscal
        d.put("tipivacli", "M");
        d.put("tipivacl2", 1);
        d.put("regiva", "R1");
        d.put("idtax1", "DT01");
        d.put("idtax2", "DT02");
        d.put("idtax3", "DT03");
        d.put("tipodni", 1);
        d.put("irpfbastot", 1);
        d.put("codact", "DEFAULT_ACT");   // 11 chars — fits char(12), TrimmedStringConverter trims any trailing space
        d.put("codean", "8400000000017");
        d.put("regmerc", "DEFAULT REGISTRO MERCANTIL");
        d.put("actividad", "DEFAULT ACTIVIDAD");

        // Region 3 — Tipo / Clasificación
        d.put("tipcli", "PAR");
        d.put("tarcli", 6);
        d.put("actcom", false);
        d.put("grufac", false);
        d.put("enviado", false);
        d.put("especial", false);
        d.put("bloquear", false);
        d.put("cliint", false);
        d.put("inpararan", false);
        d.put("punver", false);

        // Region 4 — Dirección / Principal
        d.put("cal1", "CALLE DEFAULT 1, 1");
        d.put("cal2", "CALLE DEFAULT 2, 2");
        d.put("codpos", "28001");
        d.put("pob", "MADRID");
        d.put("codpais", 1);
        d.put("estado", "MADRID");
        d.put("pais", "ESPAÑA");

        // Region 5 — Dirección / Envío
        d.put("calenv", "ENVIO DEFAULT 1");
        d.put("calenv2", "ENVIO DEFAULT 2");
        d.put("codposenv", "28002");
        d.put("pobenv", "BARCELONA");
        d.put("latitudenv", "40.4168N");
        d.put("longitudenv", "3.7038W");

        // Region 6 — Dirección / Geolocalización
        d.put("latitud", "0.0000N");
        d.put("longitud", "0.0000E");
        d.put("ordgeo1", 0L);
        d.put("ordgeo2", 0L);

        // Region 7 — Contacto / Teléfono-Fax-Email
        d.put("tel1", "+34 900 000 001");
        d.put("tel2", "+34 900 000 002");
        d.put("fax", "+34 900 000 003");
        d.put("faxped", "+34 900 000 004");
        d.put("telex", "TLX12345");
        d.put("email", "default@example.com");

        // Region 8 — Contacto / Persona-Login (incl. NEW codter)
        d.put("percon", "PERSONA DE CONTACTO DEFAULT");
        d.put("acc", "CUENTA-DEFAULT");
        d.put("login", "default.user");
        d.put("pwd", "PWD");
        d.put("codusu", "USR");
        d.put("codter", "TERRDEFAULT");

        // Region 9 — Comercial / Representantes
        d.put("codrep", 0);
        d.put("codrep2", 0);
        d.put("codrep3", 0);
        d.put("codtra", 0);
        d.put("codruta", 0);
        d.put("recorrido", 0);

        // Region 10 — Comercial / Comisiones (BigDecimal defaults)
        d.put("tancom", new BigDecimal("0.00"));
        d.put("tancom2", new BigDecimal("0.00"));
        d.put("tancom3", new BigDecimal("0.00"));
        d.put("tangasfin", new BigDecimal("0.00"));
        d.put("tanirpf", new BigDecimal("0.00"));

        // Region 11 — Comercial / Descuentos
        d.put("coddesfac", 0);
        d.put("coddespro", 0);
        d.put("codpreesp", 0);
        d.put("codprom", 0);
        d.put("promesp", 0);
        d.put("tandespro", new BigDecimal("0.00"));
        d.put("tandesco1", new BigDecimal("0.00"));
        d.put("tandesco2", new BigDecimal("0.00"));

        // Region 12 — Comercial / Configuración
        d.put("tipfac", "E");                     // 1 char — BillingType enum value
        d.put("tippor", "EN FACTURA");
        d.put("serfac", 1);                       // DEFAULT 1 per DDL
        d.put("copfac", 0);
        d.put("copalb", 0);
        d.put("canal", "01");                     // 2 chars
        d.put("coddiv", "DIV");                   // 3 chars
        d.put("codzon", "ZONA");                  // 5 chars
        d.put("bornoservm", "BSRV");              // 4 chars
        d.put("cuecon", "CTA-CONTABLE");          // 12 chars (within char(15))

        // Region 13 — Pago / Método y Condiciones
        d.put("forpag", "00");              // char(2) — payment method default
        d.put("pripag", 0);
        d.put("numpag", 1);
        d.put("entpag", 0);
        d.put("diapag1", 0);
        d.put("diapag2", 0);
        d.put("nopagini1", "00001");       // char(5)
        d.put("nopagfin1", "00099");       // char(5)

        // Region 14 — Banco (incl. mandatofecfir constructor sentinel)
        d.put("codban", "BANCODFT00001");   // char(13) — exactly 12 chars; converter trims padding
        d.put("nomban", "BANCO DEFAULT NOMBRE");
        d.put("calban", "CALLE BANCO 1");
        d.put("codposban", "28001");
        d.put("compte", "CUENTA-BANCO-DEFAULT");
        d.put("iban", "ES0000000000000000000000");
        d.put("swift", "SWIFTDEF001");   // char(11) — exactly fills; converter trims padding
        d.put("mandatonum", "MANDATO-DEFAULT");
        d.put("mandatofecfir", LocalDateTime.of(1900, 1, 1, 0, 0));   // matches constructor sentinel

        // Region 15 — Crédito / Riesgo
        d.put("riecon", new BigDecimal("0.000000"));   // scale=6 to match column
        d.put("numpolcre", "POL-00000000001");        // 15 chars exactly
        d.put("diascob", 0);
        d.put("dudoso", false);

        // Region 16 — Almacén / Origen
        d.put("codalm", "ALM01");           // 5 chars exactly
        d.put("origen", "ORIG");            // 4 chars exactly
        d.put("bornoserv", false);

        // Region 17 — Web / Portal
        d.put("codidi", "ESP");              // 3 chars exactly (Spanish default)
        d.put("webderech", 0);
        d.put("webnivel", 0);
        d.put("pagweb", "https://www.example.com");

        // Region 18 — Fechas / Auditoría (5 datetime fields; constructor
        // initializes to LocalDateTime.now(); Mother mirrors that for tests
        // that don't care about the value)
        d.put("fecalt", LocalDateTime.of(2024, 1, 1, 12, 0, 0));  // fixed value so tests are deterministic
        d.put("ts", LocalDateTime.of(2024, 1, 1, 12, 0, 0));
        d.put("comts", LocalDateTime.of(2024, 1, 1, 12, 0, 0));
        d.put("tsenvsrv", LocalDateTime.of(2024, 1, 1, 12, 0, 0));
        d.put("fecclinac", LocalDateTime.of(2024, 1, 1, 12, 0, 0));

        // Region 19 — Fechas / Ventas (2 sentinel datetime fields)
        d.put("priven", LocalDateTime.of(1900, 1, 1, 0, 0));
        d.put("ultven", LocalDateTime.of(1900, 1, 1, 0, 0));

        // Region 20 — Libres (5 varchar(50))
        d.put("libre1", "LIBRE1-DEFAULT");
        d.put("libre2", "LIBRE2-DEFAULT");
        d.put("libre3", "LIBRE3-DEFAULT");
        d.put("libre4", "LIBRE4-DEFAULT");
        d.put("libre5", "LIBRE5-DEFAULT");

        // Region 21 — Observaciones (varchar(MAX) — no length constraint)
        d.put("obs", "DEFAULT OBSERVACIONES");
        d.put("aviso", "DEFAULT AVISO");
        d.put("avisoadm", "DEFAULT AVISO ADMIN");
        d.put("obsint", "DEFAULT OBS INTERNO");
        d.put("avisopick", "DEFAULT AVISO PICKING");

        // Region 22 — Formatos documentos (4 varchar(50))
        d.put("formatofac", "FORMATO FACTURA DEFAULT");
        d.put("formatoalb", "FORMATO ALBARAN DEFAULT");
        d.put("formatoped", "FORMATO PEDIDO DEFAULT");
        d.put("formatopre", "FORMATO PRESUPUESTO DEFAULT");

        // Region 23 — Custom-extra
        d.put("usuprop", "DEFAULT USUARIO PROPIETARIO");
        d.put("horarioent", "HORARIO DEFAULT");
        d.put("etifrx", "ETIQUETA FRX DEFAULT");
        d.put("emailfac", "default.factura@example.com");

        // Region 24 — Flags e-factura (all default false)
        d.put("ivaincv", false);
        d.put("facmail", false);
        d.put("forfac", false);
        d.put("facfirdig", false);
        d.put("facturae", false);
        d.put("forint", false);
        d.put("facclifac", false);
        d.put("albmail", false);
        d.put("albnoval", false);
        d.put("entpar", false);
        d.put("scrap", false);
        d.put("packing", false);
        d.put("obsoleto", false);
        d.put("esvies", false);

        // Region 25 — Otros
        d.put("condentr", "CDEN");             // 4 chars exactly
        d.put("margenstock", 0);
        d.put("codope", 0);
        d.put("codserSeur", 0);
        d.put("codproSeur", 0);
        d.put("conrie", false);
        d.put("inchscode", false);
        d.put("editable", false);
        d.put("ipnr", false);
        d.put("desope", "DESCRIPCION OPERACION DEFAULT");
        d.put("codclifac", 0);                  // NEW in spec #502 revision
        d.put("siiclasope", 0);                 // NEW in spec #502 revision (DEFAULT 1 in DDL but we override)

        return d;
    }
}