package com.digalco.erp.customer.infrastructure.erp.wingest.entity;

import com.digalco.erp.shared.infrastructure.erp.wingest.commercial.WingestAgentCode;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Function;

public final class CustomerEntityMother {

    // The code of the canonical test customer of the bridge (GRUPO DIGALCO).
    public static final int CANONICAL_CUSTOMER_CODE = 205;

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

    // The canonical test customer of the bridge: a real Wingest record
    // (205 / 32659953E / GRUPO DIGALCO). The same record is seeded in
    // app/src/main/resources/data.sql for the local runtime, so the fixtures of
    // the other modules point to a customer that really exists in the ERP.
    public static CustomerEntityMother theCanonicalCustomer() {
        return aValidCustomer()
                .withCodcli(CANONICAL_CUSTOMER_CODE)
                .withNom("MARTÍNEZ LÓPEZ, TOMÁS")
                .withNomcom("GRUPO DIGALCO")
                .withCif("32659953E")
                .withTipodni(1)
                .withRegiva("R1")
                .withTanirpf(new BigDecimal("0.00"))
                .withTipivacl2(1)
                .withTipivacli("M")
                .withCodter("")
                .withEsvies(false)
                .withTipfac("DI")
                .withRiecon(new BigDecimal("0.000000"))
                .withConrie(false)
                .withTipcli("DIS")
                .withCodrep(102)
                .withTippor("Portes Pagados")
                .withForpag("G0")
                .withDiapag1(0)
                .withDiapag2(0)
                .withPripag(0)
                .withNumpag(1)
                .withCoddiv("   ")
                .withEntpag(1)
                .withNopagini1("     ")
                .withNopagfin1("     ")
                .withTel1("604038234")
                .withEmail("tomycedeira@gmail.com;tomycar2009@gmail.com")
                .withPercon("MARTÍNEZ, TOMY")
                .withCal1("PZ ALCALDE JOSÉ NAYA, 7 - 4º E")
                .withCal2("ARTEIXO")
                .withCodpos("15690")
                .withPob("")
                .withEstado("")
                .withPais("")
                .withUsuprop("MARTÍNEZ LÓPEZ, TOMÁS\n"
                        + "PZ ALCALDE JOSÉ NAYA, 7 - 4º E(ARTEIXO)\n"
                        + "15690 PONTE DO BA\n"
                        + "CORUÑA, A(ESPAÑA)")
                .withTarcli(1)
                .withBloquear(false)
                .withSerfac(1)
                .withCodban("0030177246")
                .withNomban("")
                .withCalban("")
                .withCodposban("")
                .withCompte("0007488271")
                .withIban("ES7400301772460007488271")
                .withSwift("ESPCESMMXXX")
                .withMandatonum("205")
                .withMandatofecfir(LocalDateTime.of(2018, 1, 15, 0, 0))
                .withNumpolcre("205")
                .withDiascob(0)
                .withDudoso(false)
                .withCodidi("001")
                .withFecalt(LocalDateTime.of(1900, 1, 1, 0, 0))
                .withTs(LocalDateTime.of(2026, 11, 2, 11, 55, 49, 997_000_000))
                .withComts(LocalDateTime.of(2026, 11, 2, 11, 55, 49, 997_000_000))
                .withLibre1("")
                .withObs("Nota")
                .withObsint("{\"country\":\"ESPAÑA\",\"address\":\"PZ ALCALDE JOSÉ NAYA, 7 - 4º E\","
                        + "\"iso\":\"ES\",\"city\":\"PONTE DO BA\",\"phone\":\"604038234\","
                        + "\"postcode\":\"15690\",\"company\":\"MARTÍNEZ LÓPEZ, TOMÁS\",\"nif\":\"32659953E\","
                        + "\"fullname\":\"MARTÍNEZ, TOMY\",\"state\":\"CORUÑA, A\","
                        + "\"email\":\"tomycedeira@gmail.com;tomycar2009@gmail.com\"}");
    }

    public CustomerEntityMother with(String key, Object value) {
        overrides.put(key, value);
        return this;
    }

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

        d.put("codcli", 999999);

        d.put("identification.nom", "DEFAULT NOMBRE S.L.");
        d.put("identification.nomcom", "DEFAULT NOMBRE COMERCIAL");
        d.put("identification.cif", "B00000000");
        d.put("identification.tipodni", 1);
        d.put("identification.regiva", "R1");
        d.put("identification.tanirpf", new BigDecimal("0.00"));
        d.put("identification.tipivacl2", 1);
        d.put("identification.tipivacli", "M");
        d.put("identification.codter", "");
        d.put("identification.esvies", false);

        d.put("commercial.tipfac", "E");
        d.put("commercial.riecon", new BigDecimal("0.000000"));
        d.put("commercial.conrie", false);
        d.put("commercial.tipcli", "PAR");
        d.put("commercial.codrep", WingestAgentCode.NONE.code());
        d.put("commercial.tippor", "EN FACTURA");

        d.put("paymentMethod.forpag", "00");
        d.put("paymentMethod.diapag1", 0);
        d.put("paymentMethod.diapag2", 0);
        d.put("paymentMethod.pripag", 0);
        d.put("paymentMethod.numpag", 1);
        // CODDIV default = Wingest empty-sentinel for EUR (three spaces).
        d.put("paymentMethod.coddiv", "   ");
        d.put("paymentMethod.entpag", 0);
        d.put("paymentMethod.nopagini1", "00001");
        d.put("paymentMethod.nopagfin1", "00099");

        d.put("contact.tel1", "+34 900 000 001");
        d.put("contact.email", "default@example.com");
        d.put("contact.percon", "PERSONA DE CONTACTO DEFAULT");

        d.put("address.cal1", "CALLE DEFAULT 1, 1");
        d.put("address.cal2", "CALLE DEFAULT 2, 2");
        d.put("address.codpos", "28001");
        d.put("address.pob", "MADRID");
        d.put("address.estado", "MADRID");
        d.put("address.pais", "ESPAÑA");
        d.put("address.usuprop", "DEFAULT USUARIO PROPIETARIO");

        d.put("othersFields.tarcli", CustomerEntityOthersFields.DEFAULT_TARCLI);
        d.put("othersFields.bloquear", false);
        d.put("othersFields.serfac", CustomerEntityOthersFields.DEFAULT_SERFAC);
        d.put("othersFields.codban", "BANCODFT00001");
        d.put("othersFields.nomban", "BANCO DEFAULT NOMBRE");
        d.put("othersFields.calban", "CALLE BANCO 1");
        d.put("othersFields.codposban", "28001");
        d.put("othersFields.compte", "CUENTA-BANCO-DEFAULT");
        d.put("othersFields.iban", "ES0000000000000000000000");
        d.put("othersFields.swift", "SWIFTDEF001");
        d.put("othersFields.mandatonum", "MANDATO-DEFAULT");
        // DDL DEFAULT '19000101' — sentinel for "no signed mandate yet".
        d.put("othersFields.mandatofecfir", CustomerEntityOthersFields.LEGACY_NO_MANDATE_DATE);
        d.put("othersFields.numpolcre", "POL-00000000001");
        d.put("othersFields.diascob", 0);
        d.put("othersFields.dudoso", false);
        d.put("othersFields.codidi", "ESP");
        d.put("othersFields.fecalt", LocalDateTime.of(2024, 1, 1, 12, 0, 0));
        d.put("othersFields.ts", LocalDateTime.of(2024, 1, 1, 12, 0, 0));
        d.put("othersFields.comts", LocalDateTime.of(2024, 1, 1, 12, 0, 0));
        d.put("othersFields.libre1", "LIBRE1-DEFAULT");
        d.put("othersFields.obs", "DEFAULT OBSERVACIONES");
        d.put("othersFields.obsint", "DEFAULT OBS INTERNO");

        return d;
    }

    public CustomerEntityMother withCodcli(int codcli) { return with("codcli", codcli); }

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

    public CustomerEntityMother withTipfac(String tipfac) { return with("commercial.tipfac", tipfac); }
    public CustomerEntityMother withRiecon(BigDecimal riecon) { return with("commercial.riecon", riecon); }
    public CustomerEntityMother withConrie(boolean conrie) { return with("commercial.conrie", conrie); }
    public CustomerEntityMother withTipcli(String tipcli) { return with("commercial.tipcli", tipcli); }
    public CustomerEntityMother withCodrep(Integer codrep) { return with("commercial.codrep", codrep); }
    public CustomerEntityMother withTippor(String tippor) { return with("commercial.tippor", tippor); }

    public CustomerEntityMother withForpag(String forpag) { return with("paymentMethod.forpag", forpag); }
    public CustomerEntityMother withDiapag1(Integer diapag1) { return with("paymentMethod.diapag1", diapag1); }
    public CustomerEntityMother withDiapag2(Integer diapag2) { return with("paymentMethod.diapag2", diapag2); }
    public CustomerEntityMother withPripag(Integer pripag) { return with("paymentMethod.pripag", pripag); }
    public CustomerEntityMother withNumpag(Integer numpag) { return with("paymentMethod.numpag", numpag); }

    public CustomerEntityMother withTel1(String tel1) { return with("contact.tel1", tel1); }
    public CustomerEntityMother withEmail(String email) { return with("contact.email", email); }
    public CustomerEntityMother withPercon(String percon) { return with("contact.percon", percon); }

    public CustomerEntityMother withCal1(String cal1) { return with("address.cal1", cal1); }
    public CustomerEntityMother withCal2(String cal2) { return with("address.cal2", cal2); }
    public CustomerEntityMother withCodpos(String codpos) { return with("address.codpos", codpos); }
    public CustomerEntityMother withPob(String pob) { return with("address.pob", pob); }
    public CustomerEntityMother withEstado(String estado) { return with("address.estado", estado); }
    public CustomerEntityMother withPais(String pais) { return with("address.pais", pais); }
    public CustomerEntityMother withUsuprop(String usuprop) { return with("address.usuprop", usuprop); }

    public CustomerEntityMother withTarcli(Integer tarcli) { return with("othersFields.tarcli", tarcli); }
    public CustomerEntityMother withBloquear(boolean bloquear) { return with("othersFields.bloquear", bloquear); }

    public CustomerEntityMother withSerfac(Integer serfac) { return with("othersFields.serfac", serfac); }
    public CustomerEntityMother withCoddiv(String coddiv) { return with("paymentMethod.coddiv", coddiv); }

    public CustomerEntityMother withEntpag(Integer entpag) { return with("paymentMethod.entpag", entpag); }
    public CustomerEntityMother withNopagini1(String nopagini1) { return with("paymentMethod.nopagini1", nopagini1); }
    public CustomerEntityMother withNopagfin1(String nopagfin1) { return with("paymentMethod.nopagfin1", nopagfin1); }

    public CustomerEntityMother withCodban(String codban) { return with("othersFields.codban", codban); }
    public CustomerEntityMother withNomban(String nomban) { return with("othersFields.nomban", nomban); }
    public CustomerEntityMother withCalban(String calban) { return with("othersFields.calban", calban); }
    public CustomerEntityMother withCodposban(String codposban) { return with("othersFields.codposban", codposban); }
    public CustomerEntityMother withCompte(String compte) { return with("othersFields.compte", compte); }
    public CustomerEntityMother withIban(String iban) { return with("othersFields.iban", iban); }
    public CustomerEntityMother withSwift(String swift) { return with("othersFields.swift", swift); }
    public CustomerEntityMother withMandatonum(String mandatonum) { return with("othersFields.mandatonum", mandatonum); }
    public CustomerEntityMother withMandatofecfir(LocalDateTime mandatofecfir) { return with("othersFields.mandatofecfir", mandatofecfir); }

    public CustomerEntityMother withNumpolcre(String numpolcre) { return with("othersFields.numpolcre", numpolcre); }
    public CustomerEntityMother withDiascob(Integer diascob) { return with("othersFields.diascob", diascob); }
    public CustomerEntityMother withDudoso(boolean dudoso) { return with("othersFields.dudoso", dudoso); }

    public CustomerEntityMother withCodidi(String codidi) { return with("othersFields.codidi", codidi); }

    public CustomerEntityMother withFecalt(LocalDateTime fecalt) { return with("othersFields.fecalt", fecalt); }
    public CustomerEntityMother withTs(LocalDateTime ts) { return with("othersFields.ts", ts); }
    public CustomerEntityMother withComts(LocalDateTime comts) { return with("othersFields.comts", comts); }

    public CustomerEntityMother withLibre1(String libre1) { return with("othersFields.libre1", libre1); }

    public CustomerEntityMother withObs(String obs) { return with("othersFields.obs", obs); }
    public CustomerEntityMother withObsint(String obsint) { return with("othersFields.obsint", obsint); }
}