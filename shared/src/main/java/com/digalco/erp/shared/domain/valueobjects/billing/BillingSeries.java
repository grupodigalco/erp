package com.digalco.erp.shared.domain.valueobjects.billing;

// The billing series of a document. The wire token is the name of the constant, so the public
// REST contract speaks the semantic token of the series and never its physical code.
public enum BillingSeries {

    MAIN,
    RECTIFYING,
    REVERSE_CHARGE
}
