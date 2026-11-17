package com.digalco.erp.purchase.note.domain.model.vo;

public record References(NoteReference orderReference, NoteReference customerOrderReference,
                         NoteReference webOrderReference) {

    private static final References EMPTY = new References(null, null, null);

    public References {
        // Compact constructor intentionally empty. See ADR-007.
    }

    public static References create(NoteReference orderReference,
                                    NoteReference customerOrderReference,
                                    NoteReference webOrderReference) {
        return new References(orderReference, customerOrderReference, webOrderReference);
    }

    public static References empty() {
        return EMPTY;
    }
}
