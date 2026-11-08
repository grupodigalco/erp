package com.digalco.erp.provider.infrastructure.erp.wingest.entity;

import com.digalco.erp.provider.testutil.Provider3366;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Function;

public final class ProviderEntityMother {

    private static final Map<String, Function<ProviderEntity, Object>> EMBEDDABLE_ACCESSORS = Map.of(
            "identification", ProviderEntity::getIdentification,
            "commercial",      ProviderEntity::getCommercial,
            "paymentMethod",   ProviderEntity::getPaymentMethod,
            "contact",         ProviderEntity::getContact,
            "address",         ProviderEntity::getAddress,
            "othersFields",    ProviderEntity::getOthersFields
    );

    private final Map<String, Object> overrides = new HashMap<>();
    private final Map<String, Object> defaults = defaultFieldValues();

    private ProviderEntityMother() {
    }

    public static ProviderEntityMother aValidProvider() {
        return new ProviderEntityMother();
    }

    public static ProviderEntityMother chgMeridianAg() {
        return aValidProvider();
    }

    public ProviderEntityMother with(String key, Object value) {
        overrides.put(key, value);
        return this;
    }

    public ProviderEntity build() {
        ProviderEntity e = new ProviderEntity();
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
                    Function<ProviderEntity, Object> accessor = EMBEDDABLE_ACCESSORS.get(prefix);
                    if (accessor == null) {
                        throw new IllegalStateException(
                                "ProviderEntityMother references unknown embeddable prefix '"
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
                        "ProviderEntityMother references field '" + key
                                + "' which doesn't exist on its target class. "
                                + "Update the defaults map when fields are renamed/moved.",
                        ex);
            } catch (IllegalAccessException ex) {
                throw new IllegalStateException("Cannot set field " + key, ex);
            }
        }
        return e;
    }

    // The defaults reproduce the seeded physical row of the real provider
    // 3366 / CHG-Meridian AG (test-support/src/main/resources/seed/wingest-proveedo.sql).
    private static Map<String, Object> defaultFieldValues() {
        Map<String, Object> d = new HashMap<>();

        d.put("codpro", Provider3366.CODE);

        d.put("identification.nom", Provider3366.LEGAL_NAME);
        d.put("identification.cif", Provider3366.CIF_COLUMN);
        d.put("identification.tipodni", 1);
        d.put("identification.tipivacl2", 2);
        d.put("identification.tipiva", "M");
        d.put("identification.regiva", "");
        d.put("identification.tanirpf", BigDecimal.ZERO);
        d.put("identification.tangasfin", BigDecimal.ZERO);
        d.put("identification.irpfbastot", 1);
        d.put("identification.gfinbastot", 1);
        d.put("identification.codter", "");

        d.put("commercial.tippor", Provider3366.SHIPPING_SERVICE);
        d.put("commercial.tandespro", BigDecimal.ZERO);
        d.put("commercial.tandescom", BigDecimal.ZERO);
        d.put("commercial.codpun", 0);
        d.put("commercial.estiso", "0");
        d.put("commercial.envped", false);
        d.put("commercial.trans", false);
        d.put("commercial.actcom", false);
        d.put("commercial.punver", false);
        d.put("commercial.acreedor", false);

        d.put("paymentMethod.forpag", Provider3366.PAYMENT_METHOD_CODE);
        d.put("paymentMethod.diapag1", 0);
        d.put("paymentMethod.diapag2", 0);
        d.put("paymentMethod.pripag", 0);
        d.put("paymentMethod.entpag", 0);
        d.put("paymentMethod.numpag", 0);
        d.put("paymentMethod.coddiv", "   ");

        d.put("contact.tel1", Provider3366.PHONE);
        d.put("contact.tel2", "");
        d.put("contact.email", Provider3366.EMAIL);
        d.put("contact.percon", Provider3366.CONTACT_PERSON);

        d.put("address.call1", Provider3366.STREET);
        d.put("address.call2", Provider3366.CITY);
        d.put("address.codpos", Provider3366.POSTAL_CODE);
        d.put("address.usuprop", Provider3366.USUPROP);

        d.put("othersFields.obs", "");
        d.put("othersFields.aviso", "");
        d.put("othersFields.pagweb", "");
        d.put("othersFields.codidi", "");
        d.put("othersFields.cuecon", "");
        d.put("othersFields.cueconser", "");
        d.put("othersFields.acc", "");
        d.put("othersFields.codean", "");
        d.put("othersFields.condentr", "");
        d.put("othersFields.horarioent", "");
        d.put("othersFields.desope", "");
        d.put("othersFields.bloquear", false);
        d.put("othersFields.nocontab", false);
        d.put("othersFields.obsoleto", false);
        d.put("othersFields.duarel", false);
        d.put("othersFields.ipnr", false);
        d.put("othersFields.scrap", false);
        d.put("othersFields.prorrata", false);
        d.put("othersFields.mincompra", BigDecimal.ZERO);
        d.put("othersFields.codprofis", BigDecimal.ZERO);
        // Fixed timestamps keep tests reproducible (constructor defaults are
        // LocalDateTime.now() — the Mother pins deterministic values for the
        // round-trip tests so they don't race the wall clock).
        d.put("othersFields.ts", LocalDateTime.of(2024, 1, 1, 12, 0, 0));
        d.put("othersFields.comts", LocalDateTime.of(2024, 1, 1, 12, 0, 0));

        return d;
    }

    public ProviderEntityMother withCodpro(int codpro) { return with("codpro", codpro); }

    public ProviderEntityMother withNom(String nom) { return with("identification.nom", nom); }
    public ProviderEntityMother withCif(String cif) { return with("identification.cif", cif); }
    public ProviderEntityMother withTipodni(Integer tipodni) { return with("identification.tipodni", tipodni); }
    public ProviderEntityMother withTipivacl2(Integer tipivacl2) { return with("identification.tipivacl2", tipivacl2); }
    public ProviderEntityMother withTipiva(String tipiva) { return with("identification.tipiva", tipiva); }
    public ProviderEntityMother withRegiva(String regiva) { return with("identification.regiva", regiva); }
    public ProviderEntityMother withTanirpf(BigDecimal tanirpf) { return with("identification.tanirpf", tanirpf); }
    public ProviderEntityMother withTangasfin(BigDecimal tangasfin) { return with("identification.tangasfin", tangasfin); }
    public ProviderEntityMother withIrpfbastot(Integer irpfbastot) { return with("identification.irpfbastot", irpfbastot); }
    public ProviderEntityMother withGfinbastot(Integer gfinbastot) { return with("identification.gfinbastot", gfinbastot); }
    public ProviderEntityMother withCodter(String codter) { return with("identification.codter", codter); }

    public ProviderEntityMother withTippor(String tippor) { return with("commercial.tippor", tippor); }
    public ProviderEntityMother withTandespro(BigDecimal tandespro) { return with("commercial.tandespro", tandespro); }
    public ProviderEntityMother withTandescom(BigDecimal tandescom) { return with("commercial.tandescom", tandescom); }
    public ProviderEntityMother withCodpun(Integer codpun) { return with("commercial.codpun", codpun); }
    public ProviderEntityMother withEstiso(String estiso) { return with("commercial.estiso", estiso); }
    public ProviderEntityMother withEnvped(boolean envped) { return with("commercial.envped", envped); }
    public ProviderEntityMother withTrans(boolean trans) { return with("commercial.trans", trans); }
    public ProviderEntityMother withActcom(boolean actcom) { return with("commercial.actcom", actcom); }
    public ProviderEntityMother withPunver(boolean punver) { return with("commercial.punver", punver); }
    public ProviderEntityMother withAcreedor(boolean acreedor) { return with("commercial.acreedor", acreedor); }

    public ProviderEntityMother withForpag(String forpag) { return with("paymentMethod.forpag", forpag); }
    public ProviderEntityMother withDiapag1(Integer diapag1) { return with("paymentMethod.diapag1", diapag1); }
    public ProviderEntityMother withDiapag2(Integer diapag2) { return with("paymentMethod.diapag2", diapag2); }
    public ProviderEntityMother withPripag(Integer pripag) { return with("paymentMethod.pripag", pripag); }
    public ProviderEntityMother withEntpag(Integer entpag) { return with("paymentMethod.entpag", entpag); }
    public ProviderEntityMother withNumpag(Integer numpag) { return with("paymentMethod.numpag", numpag); }
    public ProviderEntityMother withCoddiv(String coddiv) { return with("paymentMethod.coddiv", coddiv); }

    public ProviderEntityMother withTel1(String tel1) { return with("contact.tel1", tel1); }
    public ProviderEntityMother withTel2(String tel2) { return with("contact.tel2", tel2); }
    public ProviderEntityMother withEmail(String email) { return with("contact.email", email); }
    public ProviderEntityMother withPercon(String percon) { return with("contact.percon", percon); }

    public ProviderEntityMother withCall1(String call1) { return with("address.call1", call1); }
    public ProviderEntityMother withCall2(String call2) { return with("address.call2", call2); }
    public ProviderEntityMother withCodpos(String codpos) { return with("address.codpos", codpos); }
    public ProviderEntityMother withUsuprop(String usuprop) { return with("address.usuprop", usuprop); }

    public ProviderEntityMother withObs(String obs) { return with("othersFields.obs", obs); }
    public ProviderEntityMother withAviso(String aviso) { return with("othersFields.aviso", aviso); }
    public ProviderEntityMother withPagweb(String pagweb) { return with("othersFields.pagweb", pagweb); }
    public ProviderEntityMother withCodidi(String codidi) { return with("othersFields.codidi", codidi); }
    public ProviderEntityMother withCuecon(String cuecon) { return with("othersFields.cuecon", cuecon); }
    public ProviderEntityMother withCueconser(String cueconser) { return with("othersFields.cueconser", cueconser); }
    public ProviderEntityMother withAcc(String acc) { return with("othersFields.acc", acc); }
    public ProviderEntityMother withCodean(String codean) { return with("othersFields.codean", codean); }
    public ProviderEntityMother withCondentr(String condentr) { return with("othersFields.condentr", condentr); }
    public ProviderEntityMother withHorarioent(String horarioent) { return with("othersFields.horarioent", horarioent); }
    public ProviderEntityMother withDesope(String desope) { return with("othersFields.desope", desope); }
    public ProviderEntityMother withBloquear(boolean bloquear) { return with("othersFields.bloquear", bloquear); }
    public ProviderEntityMother withNocontab(boolean nocontab) { return with("othersFields.nocontab", nocontab); }
    public ProviderEntityMother withObsoleto(boolean obsoleto) { return with("othersFields.obsoleto", obsoleto); }
    public ProviderEntityMother withDuarel(boolean duarel) { return with("othersFields.duarel", duarel); }
    public ProviderEntityMother withIpnr(boolean ipnr) { return with("othersFields.ipnr", ipnr); }
    public ProviderEntityMother withScrap(boolean scrap) { return with("othersFields.scrap", scrap); }
    public ProviderEntityMother withProrrata(boolean prorrata) { return with("othersFields.prorrata", prorrata); }
    public ProviderEntityMother withMincompra(BigDecimal mincompra) { return with("othersFields.mincompra", mincompra); }
    public ProviderEntityMother withCodprofis(BigDecimal codprofis) { return with("othersFields.codprofis", codprofis); }
    public ProviderEntityMother withTs(LocalDateTime ts) { return with("othersFields.ts", ts); }
    public ProviderEntityMother withComts(LocalDateTime comts) { return with("othersFields.comts", comts); }
}
