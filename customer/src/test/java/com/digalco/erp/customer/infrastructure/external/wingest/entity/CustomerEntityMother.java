package com.digalco.erp.customer.infrastructure.external.wingest.entity;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Function;

/**
 * Object Mother for {@link CustomerEntity}.
 *
 * <h2>Updated post Phase 6</h2>
 *
 * The keys in {@link #defaultFieldValues()} and the
 * {@code with(String, Object)} setter now use an explicit
 * {@code <embeddable>.<fieldName>} prefix (e.g. {@code "identification.nom"},
 * {@code "commercial.tipfac"}, {@code "othersFields.tarcli"}). The bare
 * {@code codcli} stays prefix-less because it is the only field declared
 * directly on {@link CustomerEntity}.
 *
 * <p>The previous incarnation did {@code CustomerEntity.class.getDeclaredField(name)}
 * for every key. After Phase 6 the 97 {@code othersFields.*} columns plus
 * the 26 columns in the other embeddables live in their respective
 * embeddable classes, NOT on {@link CustomerEntity} itself. Reflection
 * now targets the right object: the key prefix routes to one of the six
 * embeddable accessors; the suffix is the field name on the embeddable
 * class. {@link #build()} resolves the target before calling
 * {@code Field.setAccessible(true) + Field.set(target, value)}.
 *
 * <h2>Usage (unchanged from the caller perspective)</h2>
 * <pre>
 * CustomerEntity e = CustomerEntityMother.aValidCustomer()
 *     .withCodcli(1234567)
 *     .withTipcli("PAR")
 *     .withActcom(true)
 *     .build();
 * </pre>
 *
 * <p>The defaults cover every persistent column in {@link CustomerEntity}
 * (164 NOT NULL columns plus the 3 excluded ones). This class is
 * test-only and lives under {@code src/test/java}; production code
 * never imports it.
 */
public final class CustomerEntityMother {

    /**
     * Prefix → embeddable accessor on {@link CustomerEntity}. The
     * {@code Function} returns the live embeddable instance so the
     * field reflection targets the embeddable's class (where the
     * {@code @Column} annotation actually sits).
     */
    private static final Map<String, Function<CustomerEntity, Object>> EMBEDDABLE_ACCESSORS = Map.of(
            "identification", CustomerEntity::getIdentification,
            "commercial",      CustomerEntity::getCommercial,
            "paymentMethod",   CustomerEntity::getPaymentMethod,
            "contact",         CustomerEntity::getContact,
            "address",         CustomerEntity::getAddress,
            "othersFields",    CustomerEntity::getOthersFields
    );

    private final Map<String, Object> overrides = new HashMap<>();
    private final Map<String, Object> defaults = defaultFieldValues();

    private CustomerEntityMother() {
    }

    public static CustomerEntityMother aValidCustomer() {
        return new CustomerEntityMother();
    }

    /**
     * Low-level setter for callers that want to override a field by its
     * full prefixed key. Most tests use the {@code withXxx(...)}
     * convenience methods below.
     *
     * @param key   the prefixed key, e.g. {@code "identification.nom"},
     *              {@code "othersFields.fecalt"}, or {@code "codcli"}
     *              for the lone direct field on the entity.
     * @param value the value to apply (type-checked at the setter)
     * @return this Mother
     */
    public CustomerEntityMother with(String key, Object value) {
        overrides.put(key, value);
        return this;
    }

    /**
     * Materialise the configured entity. Defaults are applied first,
     * then overrides, then every (key, value) pair is set via reflection
     * on the resolved target object. Unknown prefix → bug. Missing field
     * on the target → bug. Both surface immediately at build time so
     * tests fail loudly instead of silently producing incomplete
     * entities.
     */
    public CustomerEntity build() {
        CustomerEntity e = new CustomerEntity();
        Map<String, Object> merged = new HashMap<>(defaults);
        merged.putAll(overrides);

        for (Map.Entry<String, Object> entry : merged.entrySet()) {
            String key = entry.getKey();
            Object value = entry.getValue();
            try {
                Object target;
                String fieldName;
                int dot = key.indexOf('.');
                if (dot < 0) {
                    target = e;
                    fieldName = key;
                } else {
                    String prefix = key.substring(0, dot);
                    fieldName = key.substring(dot + 1);
                    Function<CustomerEntity, Object> accessor = EMBEDDABLE_ACCESSORS.get(prefix);
                    if (accessor == null) {
                        throw new IllegalStateException(
                                "CustomerEntityMother references unknown embeddable prefix '"
                                        + prefix + "' in key '" + key + "'. "
                                        + "Add the accessor to EMBEDDABLE_ACCESSORS.");
                    }
                    target = accessor.apply(e);
                }
                java.lang.reflect.Field f = target.getClass().getDeclaredField(fieldName);
                f.setAccessible(true);
                f.set(target, value);
            } catch (NoSuchFieldException ex) {
                throw new IllegalStateException(
                        "CustomerEntityMother references field '" + key
                                + "' which doesn't exist on its target class. "
                                + "Update the defaults map when fields are renamed/moved.",
                        ex);
            } catch (IllegalAccessException ex) {
                throw new IllegalStateException("Cannot set field " + key, ex);
            }
        }
        return e;
    }

    private static Map<String, Object> defaultFieldValues() {
        Map<String, Object> d = new HashMap<>();

        // ----- codcli (direct on CustomerEntity) -----
        d.put("codcli", 999999);

        // ----- CustomerEntityIdentification -----
        d.put("identification.nom", "DEFAULT NOMBRE S.L.");
        d.put("identification.nomcom", "DEFAULT NOMBRE COMERCIAL");
        d.put("identification.cif", "B00000000");
        d.put("identification.tipodni", 1);
        d.put("identification.regiva", "R1");
        d.put("identification.tanirpf", new BigDecimal("0.00"));

        // ----- CustomerEntityCommercial -----
        d.put("commercial.tipfac", "E");           // BillingType enum value
        d.put("commercial.riecon", new BigDecimal("0.000000"));
        d.put("commercial.conrie", false);
        d.put("commercial.tipcli", "PAR");
        d.put("commercial.codrep", 0);
        d.put("commercial.tippor", "EN FACTURA");

        // ----- CustomerEntityPaymentMethod -----
        d.put("paymentMethod.forpag", "00");
        d.put("paymentMethod.diapag1", 0);
        d.put("paymentMethod.diapag2", 0);

        // ----- CustomerEntityContact -----
        d.put("contact.tel1", "+34 900 000 001");
        d.put("contact.email", "default@example.com");
        d.put("contact.percon", "PERSONA DE CONTACTO DEFAULT");

        // ----- CustomerEntityAddress -----
        d.put("address.cal1", "CALLE DEFAULT 1, 1");
        d.put("address.cal2", "CALLE DEFAULT 2, 2");
        d.put("address.codpos", "28001");
        d.put("address.pob", "MADRID");
        d.put("address.estado", "MADRID");
        d.put("address.pais", "ESPAÑA");
        d.put("address.usuprop", "DEFAULT USUARIO PROPIETARIO");

        // ----- CustomerEntityOthersFields — Region 2 -----
        d.put("othersFields.tipivacli", "M");
        d.put("othersFields.tipivacl2", 0);
        d.put("othersFields.idtax1", "DT01");
        d.put("othersFields.idtax2", "DT02");
        d.put("othersFields.idtax3", "DT03");
        d.put("othersFields.irpfbastot", 1);
        d.put("othersFields.codact", "DEFAULT_ACT");
        d.put("othersFields.codean", "8400000000017");
        d.put("othersFields.regmerc", "DEFAULT REGISTRO MERCANTIL");
        d.put("othersFields.actividad", "DEFAULT ACTIVIDAD");

        // ----- CustomerEntityOthersFields — Region 3 -----
        d.put("othersFields.tarcli", 6);
        d.put("othersFields.actcom", false);
        d.put("othersFields.grufac", false);
        d.put("othersFields.enviado", false);
        d.put("othersFields.especial", false);
        d.put("othersFields.bloquear", false);
        d.put("othersFields.cliint", false);
        d.put("othersFields.inpararan", false);
        d.put("othersFields.punver", false);

        // ----- CustomerEntityOthersFields — Region 5 (Envío) -----
        d.put("othersFields.calenv", "ENVIO DEFAULT 1");
        d.put("othersFields.calenv2", "ENVIO DEFAULT 2");
        d.put("othersFields.codposenv", "28002");
        d.put("othersFields.pobenv", "BARCELONA");
        d.put("othersFields.latitudenv", "40.4168N");
        d.put("othersFields.longitudenv", "3.7038W");

        // ----- CustomerEntityOthersFields — Region 6 (Geolocalización) -----
        d.put("othersFields.latitud", "0.0000N");
        d.put("othersFields.longitud", "0.0000E");
        d.put("othersFields.ordgeo1", 0L);
        d.put("othersFields.ordgeo2", 0L);

        // ----- CustomerEntityOthersFields — Region 7 (Contacto extra) -----
        d.put("othersFields.tel2", "+34 900 000 002");
        d.put("othersFields.fax", "+34 900 000 003");
        d.put("othersFields.faxped", "+34 900 000 004");
        d.put("othersFields.telex", "TLX12345");

        // ----- CustomerEntityOthersFields — Region 8 (Person-Login) -----
        d.put("othersFields.acc", "CUENTA-DEFAULT");
        d.put("othersFields.login", "default.user");
        d.put("othersFields.pwd", "PWD");
        d.put("othersFields.codusu", "USR");
        d.put("othersFields.codter", "TERRDEFAULT");

        // ----- CustomerEntityOthersFields — Region 9 (Representantes extra) -----
        d.put("othersFields.codrep2", 0);
        d.put("othersFields.codrep3", 0);
        d.put("othersFields.codtra", 0);
        d.put("othersFields.codruta", 0);
        d.put("othersFields.recorrido", 0);

        // ----- CustomerEntityOthersFields — Region 10 (Comisiones extra) -----
        d.put("othersFields.tancom", new BigDecimal("0.00"));
        d.put("othersFields.tancom2", new BigDecimal("0.00"));
        d.put("othersFields.tancom3", new BigDecimal("0.00"));
        d.put("othersFields.tangasfin", new BigDecimal("0.00"));

        // ----- CustomerEntityOthersFields — Region 11 (Descuentos) -----
        d.put("othersFields.coddesfac", 0);
        d.put("othersFields.coddespro", 0);
        d.put("othersFields.codpreesp", 0);
        d.put("othersFields.codprom", 0);
        d.put("othersFields.promesp", 0);
        d.put("othersFields.tandespro", new BigDecimal("0.00"));
        d.put("othersFields.tandesco1", new BigDecimal("0.00"));
        d.put("othersFields.tandesco2", new BigDecimal("0.00"));

        // ----- CustomerEntityOthersFields — Region 12 (Configuración extra) -----
        d.put("othersFields.serfac", 1);    // DEFAULT 1 per DDL
        d.put("othersFields.copfac", 0);
        d.put("othersFields.copalb", 0);
        d.put("othersFields.canal", "01");
        d.put("othersFields.coddiv", "DIV");
        d.put("othersFields.codzon", "ZONA");
        d.put("othersFields.bornoservm", "BSRV");
        d.put("othersFields.cuecon", "CTA-CONTABLE");

        // ----- CustomerEntityOthersFields — Region 13 (Pago extra) -----
        d.put("othersFields.pripag", 0);
        d.put("othersFields.numpag", 1);
        d.put("othersFields.entpag", 0);
        d.put("othersFields.nopagini1", "00001");
        d.put("othersFields.nopagfin1", "00099");

        // ----- CustomerEntityOthersFields — Region 14 (Banco) -----
        d.put("othersFields.codban", "BANCODFT00001");
        d.put("othersFields.nomban", "BANCO DEFAULT NOMBRE");
        d.put("othersFields.calban", "CALLE BANCO 1");
        d.put("othersFields.codposban", "28001");
        d.put("othersFields.compte", "CUENTA-BANCO-DEFAULT");
        d.put("othersFields.iban", "ES0000000000000000000000");
        d.put("othersFields.swift", "SWIFTDEF001");
        d.put("othersFields.mandatonum", "MANDATO-DEFAULT");
        d.put("othersFields.mandatofecfir", LocalDateTime.of(1900, 1, 1, 0, 0));

        // ----- CustomerEntityOthersFields — Region 15 (Crédito extra) -----
        d.put("othersFields.numpolcre", "POL-00000000001");
        d.put("othersFields.diascob", 0);
        d.put("othersFields.dudoso", false);

        // ----- CustomerEntityOthersFields — Region 16 (Almacén) -----
        d.put("othersFields.codalm", "ALM01");
        d.put("othersFields.origen", "ORIG");
        d.put("othersFields.bornoserv", false);

        // ----- CustomerEntityOthersFields — Region 17 (Web) -----
        d.put("othersFields.codidi", "ESP");
        d.put("othersFields.webderech", 0);
        d.put("othersFields.webnivel", 0);
        d.put("othersFields.pagweb", "https://www.example.com");

        // ----- CustomerEntityOthersFields — Region 18 (Audit datetime) -----
        d.put("othersFields.fecalt", LocalDateTime.of(2024, 1, 1, 12, 0, 0));
        d.put("othersFields.ts", LocalDateTime.of(2024, 1, 1, 12, 0, 0));
        d.put("othersFields.comts", LocalDateTime.of(2024, 1, 1, 12, 0, 0));
        d.put("othersFields.tsenvsrv", LocalDateTime.of(2024, 1, 1, 12, 0, 0));
        d.put("othersFields.fecclinac", LocalDateTime.of(2024, 1, 1, 12, 0, 0));

        // ----- CustomerEntityOthersFields — Region 19 (Sentinel datetime) -----
        d.put("othersFields.priven", LocalDateTime.of(1900, 1, 1, 0, 0));
        d.put("othersFields.ultven", LocalDateTime.of(1900, 1, 1, 0, 0));

        // ----- CustomerEntityOthersFields — Region 20 (Libres) -----
        d.put("othersFields.libre1", "LIBRE1-DEFAULT");
        d.put("othersFields.libre2", "LIBRE2-DEFAULT");
        d.put("othersFields.libre3", "LIBRE3-DEFAULT");
        d.put("othersFields.libre4", "LIBRE4-DEFAULT");
        d.put("othersFields.libre5", "LIBRE5-DEFAULT");

        // ----- CustomerEntityOthersFields — Region 21 (Observaciones extra) -----
        d.put("othersFields.obs", "DEFAULT OBSERVACIONES");
        d.put("othersFields.aviso", "DEFAULT AVISO");
        d.put("othersFields.avisoadm", "DEFAULT AVISO ADMIN");
        d.put("othersFields.obsint", "DEFAULT OBS INTERNO");
        d.put("othersFields.avisopick", "DEFAULT AVISO PICKING");

        // ----- CustomerEntityOthersFields — Region 22 (Formatos) -----
        d.put("othersFields.formatofac", "FORMATO FACTURA DEFAULT");
        d.put("othersFields.formatoalb", "FORMATO ALBARAN DEFAULT");
        d.put("othersFields.formatoped", "FORMATO PEDIDO DEFAULT");
        d.put("othersFields.formatopre", "FORMATO PRESUPUESTO DEFAULT");

        // ----- CustomerEntityOthersFields — Region 23 (Custom-extra) -----
        d.put("othersFields.horarioent", "HORARIO DEFAULT");
        d.put("othersFields.etifrx", "ETIQUETA FRX DEFAULT");
        d.put("othersFields.emailfac", "default.factura@example.com");

        // ----- CustomerEntityOthersFields — Region 24 (e-factura flags) -----
        d.put("othersFields.ivaincv", false);
        d.put("othersFields.facmail", false);
        d.put("othersFields.forfac", false);
        d.put("othersFields.facfirdig", false);
        d.put("othersFields.facturae", false);
        d.put("othersFields.forint", false);
        d.put("othersFields.facclifac", false);
        d.put("othersFields.albmail", false);
        d.put("othersFields.albnoval", false);
        d.put("othersFields.entpar", false);
        d.put("othersFields.scrap", false);
        d.put("othersFields.packing", false);
        d.put("othersFields.obsoleto", false);
        d.put("othersFields.esvies", false);

        // ----- CustomerEntityOthersFields — Region 25 (Otros) -----
        d.put("othersFields.condentr", "CDEN");
        d.put("othersFields.margenstock", 0);
        d.put("othersFields.codope", 0);
        d.put("othersFields.codserSeur", 0);
        d.put("othersFields.codproSeur", 0);
        d.put("othersFields.inchscode", true);   // DEFAULT 1 per DDL
        d.put("othersFields.editable", true);    // DEFAULT 1 per DDL
        d.put("othersFields.ipnr", false);
        d.put("othersFields.desope", "DESCRIPCION OPERACION DEFAULT");
        d.put("othersFields.codclifac", 0);
        d.put("othersFields.siiclasope", 1);   // DEFAULT 1 per DDL

        return d;
    }

    // =========================================================================
    // withXxx(...) convenience methods — public API preserved. Each one routes
    // to with(prefixedKey, value). The prefixedKey is "embeddable.fieldName"
    // except for codcli (the lone direct field on the entity).
    // =========================================================================

    // codcli (direct)
    public CustomerEntityMother withCodcli(int codcli) { return with("codcli", codcli); }

    // identification
    public CustomerEntityMother withNom(String nom) { return with("identification.nom", nom); }
    public CustomerEntityMother withNomcom(String nomcom) { return with("identification.nomcom", nomcom); }
    public CustomerEntityMother withCif(String cif) { return with("identification.cif", cif); }
    public CustomerEntityMother withTipodni(Integer tipodni) { return with("identification.tipodni", tipodni); }
    public CustomerEntityMother withRegiva(String regiva) { return with("identification.regiva", regiva); }
    public CustomerEntityMother withTanirpf(BigDecimal tanirpf) { return with("identification.tanirpf", tanirpf); }

    // commercial
    public CustomerEntityMother withTipfac(String tipfac) { return with("commercial.tipfac", tipfac); }
    public CustomerEntityMother withRiecon(BigDecimal riecon) { return with("commercial.riecon", riecon); }
    public CustomerEntityMother withConrie(boolean conrie) { return with("commercial.conrie", conrie); }
    public CustomerEntityMother withTipcli(String tipcli) { return with("commercial.tipcli", tipcli); }
    public CustomerEntityMother withCodrep(Integer codrep) { return with("commercial.codrep", codrep); }
    public CustomerEntityMother withTippor(String tippor) { return with("commercial.tippor", tippor); }

    // paymentMethod
    public CustomerEntityMother withForpag(String forpag) { return with("paymentMethod.forpag", forpag); }
    public CustomerEntityMother withDiapag1(Integer diapag1) { return with("paymentMethod.diapag1", diapag1); }
    public CustomerEntityMother withDiapag2(Integer diapag2) { return with("paymentMethod.diapag2", diapag2); }

    // contact
    public CustomerEntityMother withTel1(String tel1) { return with("contact.tel1", tel1); }
    public CustomerEntityMother withEmail(String email) { return with("contact.email", email); }
    public CustomerEntityMother withPercon(String percon) { return with("contact.percon", percon); }

    // address
    public CustomerEntityMother withCal1(String cal1) { return with("address.cal1", cal1); }
    public CustomerEntityMother withCal2(String cal2) { return with("address.cal2", cal2); }
    public CustomerEntityMother withCodpos(String codpos) { return with("address.codpos", codpos); }
    public CustomerEntityMother withPob(String pob) { return with("address.pob", pob); }
    public CustomerEntityMother withEstado(String estado) { return with("address.estado", estado); }
    public CustomerEntityMother withPais(String pais) { return with("address.pais", pais); }
    public CustomerEntityMother withUsuprop(String usuprop) { return with("address.usuprop", usuprop); }

    // othersFields — Region 2
    public CustomerEntityMother withTipivacli(String tipivacli) { return with("othersFields.tipivacli", tipivacli); }
    public CustomerEntityMother withTipivacl2(Integer tipivacl2) { return with("othersFields.tipivacl2", tipivacl2); }
    public CustomerEntityMother withIdtax1(String idtax1) { return with("othersFields.idtax1", idtax1); }
    public CustomerEntityMother withIdtax2(String idtax2) { return with("othersFields.idtax2", idtax2); }
    public CustomerEntityMother withIdtax3(String idtax3) { return with("othersFields.idtax3", idtax3); }
    public CustomerEntityMother withIrpfbastot(Integer irpfbastot) { return with("othersFields.irpfbastot", irpfbastot); }
    public CustomerEntityMother withCodact(String codact) { return with("othersFields.codact", codact); }
    public CustomerEntityMother withCodean(String codean) { return with("othersFields.codean", codean); }
    public CustomerEntityMother withRegmerc(String regmerc) { return with("othersFields.regmerc", regmerc); }
    public CustomerEntityMother withActividad(String actividad) { return with("othersFields.actividad", actividad); }

    // othersFields — Region 3
    public CustomerEntityMother withTarcli(Integer tarcli) { return with("othersFields.tarcli", tarcli); }
    public CustomerEntityMother withActcom(boolean actcom) { return with("othersFields.actcom", actcom); }
    public CustomerEntityMother withGrufac(boolean grufac) { return with("othersFields.grufac", grufac); }
    public CustomerEntityMother withEnviado(boolean enviado) { return with("othersFields.enviado", enviado); }
    public CustomerEntityMother withEspecial(boolean especial) { return with("othersFields.especial", especial); }
    public CustomerEntityMother withBloquear(boolean bloquear) { return with("othersFields.bloquear", bloquear); }
    public CustomerEntityMother withCliint(boolean cliint) { return with("othersFields.cliint", cliint); }
    public CustomerEntityMother withInpararan(boolean inpararan) { return with("othersFields.inpararan", inpararan); }
    public CustomerEntityMother withPunver(boolean punver) { return with("othersFields.punver", punver); }

    // othersFields — Region 5 (Envío)
    public CustomerEntityMother withCalenv(String calenv) { return with("othersFields.calenv", calenv); }
    public CustomerEntityMother withCalenv2(String calenv2) { return with("othersFields.calenv2", calenv2); }
    public CustomerEntityMother withCodposenv(String codposenv) { return with("othersFields.codposenv", codposenv); }
    public CustomerEntityMother withPobenv(String pobenv) { return with("othersFields.pobenv", pobenv); }
    public CustomerEntityMother withLatitudenv(String latitudenv) { return with("othersFields.latitudenv", latitudenv); }
    public CustomerEntityMother withLongitudenv(String longitudenv) { return with("othersFields.longitudenv", longitudenv); }

    // othersFields — Region 6 (Geolocalización)
    public CustomerEntityMother withLatitud(String latitud) { return with("othersFields.latitud", latitud); }
    public CustomerEntityMother withLongitud(String longitud) { return with("othersFields.longitud", longitud); }
    public CustomerEntityMother withOrdgeo1(Long ordgeo1) { return with("othersFields.ordgeo1", ordgeo1); }
    public CustomerEntityMother withOrdgeo2(Long ordgeo2) { return with("othersFields.ordgeo2", ordgeo2); }

    // othersFields — Region 7 (Contacto extra)
    public CustomerEntityMother withTel2(String tel2) { return with("othersFields.tel2", tel2); }
    public CustomerEntityMother withFax(String fax) { return with("othersFields.fax", fax); }
    public CustomerEntityMother withFaxped(String faxped) { return with("othersFields.faxped", faxped); }
    public CustomerEntityMother withTelex(String telex) { return with("othersFields.telex", telex); }

    // othersFields — Region 8 (Person-Login)
    public CustomerEntityMother withAcc(String acc) { return with("othersFields.acc", acc); }
    public CustomerEntityMother withLogin(String login) { return with("othersFields.login", login); }
    public CustomerEntityMother withPwd(String pwd) { return with("othersFields.pwd", pwd); }
    public CustomerEntityMother withCodusu(String codusu) { return with("othersFields.codusu", codusu); }
    public CustomerEntityMother withCodter(String codter) { return with("othersFields.codter", codter); }

    // othersFields — Region 9 (Representantes extra)
    public CustomerEntityMother withCodrep2(Integer codrep2) { return with("othersFields.codrep2", codrep2); }
    public CustomerEntityMother withCodrep3(Integer codrep3) { return with("othersFields.codrep3", codrep3); }
    public CustomerEntityMother withCodtra(Integer codtra) { return with("othersFields.codtra", codtra); }
    public CustomerEntityMother withCodruta(Integer codruta) { return with("othersFields.codruta", codruta); }
    public CustomerEntityMother withRecorrido(Integer recorrido) { return with("othersFields.recorrido", recorrido); }

    // othersFields — Region 10 (Comisiones extra)
    public CustomerEntityMother withTancom(BigDecimal tancom) { return with("othersFields.tancom", tancom); }
    public CustomerEntityMother withTancom2(BigDecimal tancom2) { return with("othersFields.tancom2", tancom2); }
    public CustomerEntityMother withTancom3(BigDecimal tancom3) { return with("othersFields.tancom3", tancom3); }
    public CustomerEntityMother withTangasfin(BigDecimal tangasfin) { return with("othersFields.tangasfin", tangasfin); }

    // othersFields — Region 11 (Descuentos)
    public CustomerEntityMother withCoddesfac(Integer coddesfac) { return with("othersFields.coddesfac", coddesfac); }
    public CustomerEntityMother withCoddespro(Integer coddespro) { return with("othersFields.coddespro", coddespro); }
    public CustomerEntityMother withCodpreesp(Integer codpreesp) { return with("othersFields.codpreesp", codpreesp); }
    public CustomerEntityMother withCodprom(Integer codprom) { return with("othersFields.codprom", codprom); }
    public CustomerEntityMother withPromesp(Integer promesp) { return with("othersFields.promesp", promesp); }
    public CustomerEntityMother withTandespro(BigDecimal tandespro) { return with("othersFields.tandespro", tandespro); }
    public CustomerEntityMother withTandesco1(BigDecimal tandesco1) { return with("othersFields.tandesco1", tandesco1); }
    public CustomerEntityMother withTandesco2(BigDecimal tandesco2) { return with("othersFields.tandesco2", tandesco2); }

    // othersFields — Region 12 (Configuración extra)
    public CustomerEntityMother withSerfac(Integer serfac) { return with("othersFields.serfac", serfac); }
    public CustomerEntityMother withCopfac(Integer copfac) { return with("othersFields.copfac", copfac); }
    public CustomerEntityMother withCopalb(Integer copalb) { return with("othersFields.copalb", copalb); }
    public CustomerEntityMother withCanal(String canal) { return with("othersFields.canal", canal); }
    public CustomerEntityMother withCoddiv(String coddiv) { return with("othersFields.coddiv", coddiv); }
    public CustomerEntityMother withCodzon(String codzon) { return with("othersFields.codzon", codzon); }
    public CustomerEntityMother withBornoservm(String bornoservm) { return with("othersFields.bornoservm", bornoservm); }
    public CustomerEntityMother withCuecon(String cuecon) { return with("othersFields.cuecon", cuecon); }

    // othersFields — Region 13 (Pago extra)
    public CustomerEntityMother withPripag(Integer pripag) { return with("othersFields.pripag", pripag); }
    public CustomerEntityMother withNumpag(Integer numpag) { return with("othersFields.numpag", numpag); }
    public CustomerEntityMother withEntpag(Integer entpag) { return with("othersFields.entpag", entpag); }
    public CustomerEntityMother withNopagini1(String nopagini1) { return with("othersFields.nopagini1", nopagini1); }
    public CustomerEntityMother withNopagfin1(String nopagfin1) { return with("othersFields.nopagfin1", nopagfin1); }

    // othersFields — Region 14 (Banco)
    public CustomerEntityMother withCodban(String codban) { return with("othersFields.codban", codban); }
    public CustomerEntityMother withNomban(String nomban) { return with("othersFields.nomban", nomban); }
    public CustomerEntityMother withCalban(String calban) { return with("othersFields.calban", calban); }
    public CustomerEntityMother withCodposban(String codposban) { return with("othersFields.codposban", codposban); }
    public CustomerEntityMother withCompte(String compte) { return with("othersFields.compte", compte); }
    public CustomerEntityMother withIban(String iban) { return with("othersFields.iban", iban); }
    public CustomerEntityMother withSwift(String swift) { return with("othersFields.swift", swift); }
    public CustomerEntityMother withMandatonum(String mandatonum) { return with("othersFields.mandatonum", mandatonum); }
    public CustomerEntityMother withMandatofecfir(LocalDateTime mandatofecfir) { return with("othersFields.mandatofecfir", mandatofecfir); }

    // othersFields — Region 15 (Crédito extra)
    public CustomerEntityMother withNumpolcre(String numpolcre) { return with("othersFields.numpolcre", numpolcre); }
    public CustomerEntityMother withDiascob(Integer diascob) { return with("othersFields.diascob", diascob); }
    public CustomerEntityMother withDudoso(boolean dudoso) { return with("othersFields.dudoso", dudoso); }

    // othersFields — Region 16 (Almacén)
    public CustomerEntityMother withCodalm(String codalm) { return with("othersFields.codalm", codalm); }
    public CustomerEntityMother withOrigen(String origen) { return with("othersFields.origen", origen); }
    public CustomerEntityMother withBornoserv(boolean bornoserv) { return with("othersFields.bornoserv", bornoserv); }

    // othersFields — Region 17 (Web)
    public CustomerEntityMother withCodidi(String codidi) { return with("othersFields.codidi", codidi); }
    public CustomerEntityMother withWebderech(Integer webderech) { return with("othersFields.webderech", webderech); }
    public CustomerEntityMother withWebnivel(Integer webnivel) { return with("othersFields.webnivel", webnivel); }
    public CustomerEntityMother withPagweb(String pagweb) { return with("othersFields.pagweb", pagweb); }

    // othersFields — Region 18 (Audit datetime)
    public CustomerEntityMother withFecalt(LocalDateTime fecalt) { return with("othersFields.fecalt", fecalt); }
    public CustomerEntityMother withTs(LocalDateTime ts) { return with("othersFields.ts", ts); }
    public CustomerEntityMother withComts(LocalDateTime comts) { return with("othersFields.comts", comts); }
    public CustomerEntityMother withTsenvsrv(LocalDateTime tsenvsrv) { return with("othersFields.tsenvsrv", tsenvsrv); }
    public CustomerEntityMother withFecclinac(LocalDateTime fecclinac) { return with("othersFields.fecclinac", fecclinac); }

    // othersFields — Region 19 (Sentinel datetime)
    public CustomerEntityMother withPriven(LocalDateTime priven) { return with("othersFields.priven", priven); }
    public CustomerEntityMother withUltven(LocalDateTime ultven) { return with("othersFields.ultven", ultven); }

    // othersFields — Region 20 (Libres)
    public CustomerEntityMother withLibre1(String libre1) { return with("othersFields.libre1", libre1); }
    public CustomerEntityMother withLibre2(String libre2) { return with("othersFields.libre2", libre2); }
    public CustomerEntityMother withLibre3(String libre3) { return with("othersFields.libre3", libre3); }
    public CustomerEntityMother withLibre4(String libre4) { return with("othersFields.libre4", libre4); }
    public CustomerEntityMother withLibre5(String libre5) { return with("othersFields.libre5", libre5); }

    // othersFields — Region 21 (Observaciones extra)
    public CustomerEntityMother withObs(String obs) { return with("othersFields.obs", obs); }
    public CustomerEntityMother withAviso(String aviso) { return with("othersFields.aviso", aviso); }
    public CustomerEntityMother withAvisoadm(String avisoadm) { return with("othersFields.avisoadm", avisoadm); }
    public CustomerEntityMother withObsint(String obsint) { return with("othersFields.obsint", obsint); }
    public CustomerEntityMother withAvisopick(String avisopick) { return with("othersFields.avisopick", avisopick); }

    // othersFields — Region 22 (Formatos)
    public CustomerEntityMother withFormatofac(String formatofac) { return with("othersFields.formatofac", formatofac); }
    public CustomerEntityMother withFormatoalb(String formatoalb) { return with("othersFields.formatoalb", formatoalb); }
    public CustomerEntityMother withFormatoped(String formatoped) { return with("othersFields.formatoped", formatoped); }
    public CustomerEntityMother withFormatopre(String formatopre) { return with("othersFields.formatopre", formatopre); }

    // othersFields — Region 23 (Custom-extra)
    public CustomerEntityMother withHorarioent(String horarioent) { return with("othersFields.horarioent", horarioent); }
    public CustomerEntityMother withEtifrx(String etifrx) { return with("othersFields.etifrx", etifrx); }
    public CustomerEntityMother withEmailfac(String emailfac) { return with("othersFields.emailfac", emailfac); }

    // othersFields — Region 24 (e-factura flags)
    public CustomerEntityMother withIvaincv(boolean ivaincv) { return with("othersFields.ivaincv", ivaincv); }
    public CustomerEntityMother withFacmail(boolean facmail) { return with("othersFields.facmail", facmail); }
    public CustomerEntityMother withForfac(boolean forfac) { return with("othersFields.forfac", forfac); }
    public CustomerEntityMother withFacfirdig(boolean facfirdig) { return with("othersFields.facfirdig", facfirdig); }
    public CustomerEntityMother withFacturae(boolean facturae) { return with("othersFields.facturae", facturae); }
    public CustomerEntityMother withForint(boolean forint) { return with("othersFields.forint", forint); }
    public CustomerEntityMother withFacclifac(boolean facclifac) { return with("othersFields.facclifac", facclifac); }
    public CustomerEntityMother withAlbmail(boolean albmail) { return with("othersFields.albmail", albmail); }
    public CustomerEntityMother withAlbnoval(boolean albnoval) { return with("othersFields.albnoval", albnoval); }
    public CustomerEntityMother withEntpar(boolean entpar) { return with("othersFields.entpar", entpar); }
    public CustomerEntityMother withScrap(boolean scrap) { return with("othersFields.scrap", scrap); }
    public CustomerEntityMother withPacking(boolean packing) { return with("othersFields.packing", packing); }
    public CustomerEntityMother withObsoleto(boolean obsoleto) { return with("othersFields.obsoleto", obsoleto); }
    public CustomerEntityMother withEsvies(boolean esvies) { return with("othersFields.esvies", esvies); }

    // othersFields — Region 25 (Otros)
    public CustomerEntityMother withCondentr(String condentr) { return with("othersFields.condentr", condentr); }
    public CustomerEntityMother withMargenstock(Integer margenstock) { return with("othersFields.margenstock", margenstock); }
    public CustomerEntityMother withCodope(Integer codope) { return with("othersFields.codope", codope); }
    public CustomerEntityMother withCodserSeur(Integer codserSeur) { return with("othersFields.codserSeur", codserSeur); }
    public CustomerEntityMother withCodproSeur(Integer codproSeur) { return with("othersFields.codproSeur", codproSeur); }
    public CustomerEntityMother withInchscode(boolean inchscode) { return with("othersFields.inchscode", inchscode); }
    public CustomerEntityMother withEditable(boolean editable) { return with("othersFields.editable", editable); }
    public CustomerEntityMother withIpnr(boolean ipnr) { return with("othersFields.ipnr", ipnr); }
    public CustomerEntityMother withDesope(String desope) { return with("othersFields.desope", desope); }
    public CustomerEntityMother withCodclifac(Integer codclifac) { return with("othersFields.codclifac", codclifac); }
    public CustomerEntityMother withSiiclasope(Integer siiclasope) { return with("othersFields.siiclasope", siiclasope); }
}