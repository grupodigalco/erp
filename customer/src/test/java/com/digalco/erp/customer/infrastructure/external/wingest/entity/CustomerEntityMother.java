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
 * {@code with(String, Object)} setter use an explicit
 * {@code <embeddable>.<fieldName>} prefix (e.g. {@code "identification.nom"},
 * {@code "commercial.tipfac"}, {@code "othersFields.tarcli"}). The bare
 * {@code codcli} stays prefix-less because it is the only field declared
 * directly on {@link CustomerEntity}.
 *
 * <p>The previous incarnation did {@code CustomerEntity.class.getDeclaredField(name)}
 * for every key. After Phase 6 the {@code othersFields.*} columns live on
 * the {@code othersFields} embeddable, NOT on {@link CustomerEntity} itself.
 * Reflection now targets the right object: the key prefix routes to one
 * of the six embeddable accessors; the suffix is the field name on the
 * embeddable class. {@link #build()} resolves the target before calling
 * {@code Field.setAccessible(true) + Field.set(target, value)}.
 *
 * <h2>Updated post RF-4 column cleanup</h2>
 *
 * 100 bookkeeping columns that had no domain source were removed from
 * the JPA mirror of {@code CustomerEntity} (see
 * {@code customer/docs/customer-entity-non-mapped-columns.md}). The
 * defaults map and the {@code withXxx(...)} convenience methods for
 * those columns are gone too. Convenience constructors that stay cover
 * every persistent column in {@code CustomerEntity} that the bridge ever
 * intends to populate (today + the 14 candidates + the 22 still being
 * considered).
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
 * <p>This class is test-only and lives under {@code src/test/java};
 * production code never imports it.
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
        d.put("identification.tipivacl2", 1);    // SPAIN default fallback
        d.put("identification.tipivacli", "M");  // VAT-regime default fallback
        d.put("identification.codter", "");      // group-code default fallback
        d.put("identification.esvies", false); // identificationType != NIF_IVA default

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
        d.put("paymentMethod.pripag", 0);
        d.put("paymentMethod.numpag", 1);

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

        // ----- CustomerEntityOthersFields — surviving after RF-4 cleanup -----
        d.put("othersFields.tarcli", 6);
        d.put("othersFields.bloquear", false);
        d.put("othersFields.serfac", 1);    // DEFAULT 1 per DDL
        d.put("othersFields.coddiv", "   "); // DDL DEFAULT '' rendered as 3 spaces — base currency (EUR)
        // (codzon removed: bridge does NOT sync CODZON — see non-mapped-columns.md §3)
        // (pripag + numpag moved to CustomerEntityPaymentMethod — they are
        //  populated from the CustomerPaymentMethod VO via applyPaymentMethod.)
        d.put("othersFields.entpag", 0);
        d.put("othersFields.nopagini1", "00001");
        d.put("othersFields.nopagfin1", "00099");
        d.put("othersFields.codban", "BANCODFT00001");
        d.put("othersFields.nomban", "BANCO DEFAULT NOMBRE");
        d.put("othersFields.calban", "CALLE BANCO 1");
        d.put("othersFields.codposban", "28001");
        d.put("othersFields.compte", "CUENTA-BANCO-DEFAULT");
        d.put("othersFields.iban", "ES0000000000000000000000");
        d.put("othersFields.swift", "SWIFTDEF001");
        d.put("othersFields.mandatonum", "MANDATO-DEFAULT");
        d.put("othersFields.mandatofecfir", LocalDateTime.of(1900, 1, 1, 0, 0));
        d.put("othersFields.numpolcre", "POL-00000000001");
        d.put("othersFields.diascob", 0);
        d.put("othersFields.dudoso", false);
        d.put("othersFields.codidi", "ESP");
        d.put("othersFields.fecalt", LocalDateTime.of(2024, 1, 1, 12, 0, 0));
        d.put("othersFields.ts", LocalDateTime.of(2024, 1, 1, 12, 0, 0));
        d.put("othersFields.comts", LocalDateTime.of(2024, 1, 1, 12, 0, 0));
        // (tsenvsrv + fecclinac removed: bridge does NOT sync those audit
        //  datetimes — see non-mapped-columns.md §3 Region 18)
        d.put("othersFields.libre1", "LIBRE1-DEFAULT");
        d.put("othersFields.obs", "DEFAULT OBSERVACIONES");
        d.put("othersFields.obsint", "DEFAULT OBS INTERNO");
        // (esvies moved to identification — see CustomerEntityIdentification)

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
    public CustomerEntityMother withTipivacl2(Integer tipivacl2) { return with("identification.tipivacl2", tipivacl2); }
    public CustomerEntityMother withTipivacli(String tipivacli) { return with("identification.tipivacli", tipivacli); }
    public CustomerEntityMother withCodter(String codter) { return with("identification.codter", codter); }
    public CustomerEntityMother withEsvies(boolean esvies) { return with("identification.esvies", esvies); }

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
    public CustomerEntityMother withPripag(Integer pripag) { return with("paymentMethod.pripag", pripag); }
    public CustomerEntityMother withNumpag(Integer numpag) { return with("paymentMethod.numpag", numpag); }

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

    // othersFields — Region 3
    public CustomerEntityMother withTarcli(Integer tarcli) { return with("othersFields.tarcli", tarcli); }
    public CustomerEntityMother withBloquear(boolean bloquear) { return with("othersFields.bloquear", bloquear); }

    // othersFields — Region 8
    // (withLogin removed: bridge does NOT sync LOGIN — Datom allows one
    //  cliente to have several web accounts with different permissions.
    //  withCodter lives in the "identification" block — moved when codter
    //  moved from CustomerEntityOthersFields to CustomerEntityIdentification.)

    // othersFields — Region 9
    // (withCodtra removed: bridge does NOT sync CODTRA — no shipments
    //  are made from the External ERP.)

    // othersFields — Region 12
    public CustomerEntityMother withSerfac(Integer serfac) { return with("othersFields.serfac", serfac); }
    public CustomerEntityMother withCoddiv(String coddiv) { return with("othersFields.coddiv", coddiv); }
    // (withCodzon removed: bridge does NOT sync CODZON — see non-mapped-columns.md §3)

    // othersFields — Region 13
    // (withPripag + withNumpag moved to the paymentMethod block — those
    //  columns now live on CustomerEntityPaymentMethod.)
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

    // othersFields — Region 15 (Crédito)
    public CustomerEntityMother withNumpolcre(String numpolcre) { return with("othersFields.numpolcre", numpolcre); }
    public CustomerEntityMother withDiascob(Integer diascob) { return with("othersFields.diascob", diascob); }
    public CustomerEntityMother withDudoso(boolean dudoso) { return with("othersFields.dudoso", dudoso); }

    // othersFields — Region 17 (Web)
    public CustomerEntityMother withCodidi(String codidi) { return with("othersFields.codidi", codidi); }

    // othersFields — Region 18 (Audit datetime)
    public CustomerEntityMother withFecalt(LocalDateTime fecalt) { return with("othersFields.fecalt", fecalt); }
    public CustomerEntityMother withTs(LocalDateTime ts) { return with("othersFields.ts", ts); }
    public CustomerEntityMother withComts(LocalDateTime comts) { return with("othersFields.comts", comts); }
    // (withTsenvsrv + withFecclinac removed: bridge does NOT sync those audit
    //  datetimes — see non-mapped-columns.md §3 Region 18)

    // othersFields — Region 20 (Libres — solo libre1 sobrevive)
    public CustomerEntityMother withLibre1(String libre1) { return with("othersFields.libre1", libre1); }

    // othersFields — Region 21 (Observaciones — solo obs y obsint sobreviven)
    public CustomerEntityMother withObs(String obs) { return with("othersFields.obs", obs); }
    public CustomerEntityMother withObsint(String obsint) { return with("othersFields.obsint", obsint); }

    // othersFields — Region 24 (e-factura flags — esvies moved to identification;
    //     no othersFields flag now lives in this embeddable)
}