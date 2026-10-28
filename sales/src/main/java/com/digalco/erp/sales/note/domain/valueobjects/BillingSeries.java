package com.digalco.erp.sales.note.domain.valueobjects;

import com.digalco.erp.sales.note.domain.exception.InvalidSalesNoteValueException;

import java.util.Optional;

public enum BillingSeries {

    MAIN(1, "Main"),
    RECTIFYING(2, "Rectifying"),
    REVERSE_CHARGE(3, "Reverse charge");

    private final int code;

    private final String description;

    BillingSeries(int code, String description) {
        this.code = code;
        this.description = description;
    }

    public int code() {
        return code;
    }

    public String description() {
        return description;
    }

    public static Optional<BillingSeries> findByCode(int code) {
        for (BillingSeries series : values()) {
            if (series.code == code) {
                return Optional.of(series);
            }
        }
        return Optional.empty();
    }

    public static BillingSeries fromCode(int code) {
        return findByCode(code).orElseThrow(() -> new InvalidSalesNoteValueException(
                "billingSeries", String.valueOf(code), "unknown billing series code"));
    }
}
