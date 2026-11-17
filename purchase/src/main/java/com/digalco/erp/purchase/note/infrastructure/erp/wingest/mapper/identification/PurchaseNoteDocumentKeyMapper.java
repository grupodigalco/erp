package com.digalco.erp.purchase.note.infrastructure.erp.wingest.mapper.identification;

import java.util.Locale;

// The single builder of the document key of a purchase note. The audit snapshot and the read by
// date range build the key here, so both sides of the batch always agree on it (ADR-045).
public final class PurchaseNoteDocumentKeyMapper {

    // The document key of the note: the exercise as the ERP stores it and the number of the note.
    private static final int EXERCISE_DIGITS = 2;
    private static final int NUMBER_DIGITS = 6;

    private PurchaseNoteDocumentKeyMapper() {
    }

    public static String toDocumentKey(Integer storedExercise, Integer number) {
        String exercise = storedExercise == null
                ? "null"
                : String.format(Locale.ROOT, "%0" + EXERCISE_DIGITS + "d", storedExercise);
        String noteNumber = number == null
                ? "null"
                : String.format(Locale.ROOT, "%0" + NUMBER_DIGITS + "d", number);
        return exercise + "/" + noteNumber;
    }
}
