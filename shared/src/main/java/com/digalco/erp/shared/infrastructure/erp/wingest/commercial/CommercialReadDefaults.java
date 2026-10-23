package com.digalco.erp.shared.infrastructure.erp.wingest.commercial;

import com.digalco.erp.shared.domain.valueobjects.payment.BillingType;
import com.digalco.erp.shared.domain.valueobjects.shipping.TransportType;

// The Wingest read path has no source column mapped back into the domain for
// these two fields, so the mappers apply these documented fallbacks.
public final class CommercialReadDefaults {

    public static final BillingType DEFAULT_BILLING_TYPE = BillingType.MONTHLY;
    public static final TransportType DEFAULT_TRANSPORT_TYPE = TransportType.PAID;

    private CommercialReadDefaults() {
    }
}
