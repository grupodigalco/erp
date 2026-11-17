package com.digalco.erp.purchase.note.domain.model.vo;

import com.digalco.erp.purchase.note.domain.exception.InvalidPurchaseNoteException;
import com.digalco.erp.purchase.note.domain.exception.InvalidPurchaseNoteValueException;

public record SerialNumber(String value) {

    // A serial number is a single atomic code: no manufacturer uses a comma or a semicolon inside
    // one, and Datom already applies that rule to the serials it sends, so the bridge applies the
    // same rule in the domain instead of letting a corrupted serial reach the ERP column.
    private static final char FORBIDDEN_COMMA = ',';

    private static final char FORBIDDEN_SEMICOLON = ';';

    public SerialNumber {
        // Compact constructor intentionally empty. See ADR-007.
    }

    public static SerialNumber create(String value) {
        if (value == null) {
            throw new InvalidPurchaseNoteException("serialNumber");
        }
        if (value.isEmpty() || value.isBlank()) {
            throw new InvalidPurchaseNoteValueException("serialNumber", value, "must not be empty");
        }
        if (value.chars().anyMatch(Character::isWhitespace)) {
            throw new InvalidPurchaseNoteValueException("serialNumber", value, "must not contain whitespace");
        }
        if (value.indexOf(FORBIDDEN_COMMA) >= 0 || value.indexOf(FORBIDDEN_SEMICOLON) >= 0) {
            throw new InvalidPurchaseNoteValueException("serialNumber", value,
                    "must not contain a comma or a semicolon");
        }
        return new SerialNumber(value);
    }
}
