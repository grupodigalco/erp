package com.digalco.erp.sales.note.domain.valueobjects;

import com.digalco.erp.sales.note.domain.exception.InvalidSalesNoteException;
import com.digalco.erp.sales.note.domain.exception.InvalidSalesNoteValueException;

public record SerialNumber(String value) {

    // The serial numbers of a line travel in a single text column of the ERP as a list separated by
    // these characters, so a serial that contains one of them would be indistinguishable from two
    // serials once the column is read back.
    private static final char LIST_SEPARATOR_COMMA = ',';

    private static final char LIST_SEPARATOR_SEMICOLON = ';';

    public SerialNumber {
        // Compact constructor intentionally empty. See ADR-007.
    }

    public static SerialNumber create(String value) {
        if (value == null) {
            throw new InvalidSalesNoteException("serialNumber");
        }
        if (value.isEmpty() || value.isBlank()) {
            throw new InvalidSalesNoteValueException("serialNumber", value, "must not be empty");
        }
        if (value.contains(" ")) {
            throw new InvalidSalesNoteValueException("serialNumber", value, "must not contain spaces");
        }
        if (value.indexOf(LIST_SEPARATOR_COMMA) >= 0 || value.indexOf(LIST_SEPARATOR_SEMICOLON) >= 0) {
            throw new InvalidSalesNoteValueException("serialNumber", value,
                    "must not contain a comma or a semicolon");
        }
        return new SerialNumber(value);
    }
}
