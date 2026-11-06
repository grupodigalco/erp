package com.digalco.erp.sales.note.domain.valueobjects;

// The billing series of a sales note. The wire token is the name of the constant, so the public
// REST contract speaks the semantic token of the series and never its physical code.
public enum BillingSeries {

    MAIN,
    RECTIFYING,
    REVERSE_CHARGE
}
