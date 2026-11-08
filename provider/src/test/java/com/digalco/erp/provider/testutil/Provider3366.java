package com.digalco.erp.provider.testutil;

import com.digalco.erp.shared.application.projection.PaymentMethodProjection;
import com.digalco.erp.shared.application.projection.PostalCodeProjection;
import com.digalco.erp.shared.infrastructure.erp.wingest.commercial.TipporColumnLabels;

// Canonical fixture of the real Wingest provider 3366 / CHG-Meridian AG (DE).
// It mirrors the seed row of
// test-support/src/main/resources/seed/wingest-proveedo.sql and must never
// drift from it: the seed is the ground truth of the physical row.
public final class Provider3366 {

    public static final int CODE = 3366;
    public static final String LEGAL_NAME = "CHG-Meridian AG";
    public static final String TRADE_NAME = "CHG-Meridian";
    public static final String VAT_NUMBER = "146349520";
    public static final String CIF_COLUMN = "DE146349520";
    public static final String COUNTRY_CODE = "DE";
    public static final String COUNTRY_NAME = "ALEMANIA";
    public static final String POSTAL_CODE = "DE-64521";
    public static final String CITY = "GROB-GERAU";
    public static final String PROVINCE = "Hessen";
    public static final String STREET = "Technologie- und Servicezentrum - Wasserweg 2";
    public static final String PHONE = "497515030";
    public static final String EMAIL = "christian.samorey@chg-meridian.com";
    public static final String CONTACT_PERSON = "Christian Samorey";
    public static final String CONTACT_FIRST_NAME = "Christian";
    public static final String CONTACT_LAST_NAME = "Samorey";
    public static final String PAYMENT_METHOD_CODE = "XI";
    public static final String PAYMENT_METHOD_NAME = "Transferencia Internac. UE";
    // The shipping-service label the canonical row stores in TIPPOR. It is a
    // Wingest catalogue label, so it is reused from the shared owner instead
    // of being duplicated here.
    public static final String SHIPPING_SERVICE = TipporColumnLabels.PORTES_PAGADOS;
    public static final String USUPROP = LEGAL_NAME + "\n"
            + STREET + "\n"
            + POSTAL_CODE + " " + CITY + "\n"
            + PROVINCE + " (" + COUNTRY_NAME + ")";

    public static final PostalCodeProjection POPULATION =
            new PostalCodeProjection(POSTAL_CODE, CITY, PROVINCE, COUNTRY_NAME, COUNTRY_CODE);

    public static final PaymentMethodProjection PAYMENT_METHOD =
            new PaymentMethodProjection(PAYMENT_METHOD_CODE, PAYMENT_METHOD_NAME, false);

    private Provider3366() {
    }
}
