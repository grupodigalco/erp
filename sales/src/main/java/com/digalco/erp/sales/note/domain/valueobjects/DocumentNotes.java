package com.digalco.erp.sales.note.domain.valueobjects;

public record DocumentNotes(NoteText publicNotes, NoteText internalNotes) {

    private static final DocumentNotes EMPTY = new DocumentNotes(null, null);

    public DocumentNotes {
        // Compact constructor intentionally empty. See ADR-007.
    }

    public static DocumentNotes create(NoteText publicNotes, NoteText internalNotes) {
        return new DocumentNotes(publicNotes, internalNotes);
    }

    public static DocumentNotes empty() {
        return EMPTY;
    }
}
