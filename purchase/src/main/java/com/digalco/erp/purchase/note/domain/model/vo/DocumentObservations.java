package com.digalco.erp.purchase.note.domain.model.vo;

public record DocumentObservations(ObservationText publicObservations,
                                    ObservationText internalObservations) {

    private static final DocumentObservations EMPTY = new DocumentObservations(null, null);

    public DocumentObservations {
        // Compact constructor intentionally empty. See ADR-007.
    }

    public static DocumentObservations create(ObservationText publicObservations,
                                              ObservationText internalObservations) {
        return new DocumentObservations(publicObservations, internalObservations);
    }

    public static DocumentObservations empty() {
        return EMPTY;
    }
}
