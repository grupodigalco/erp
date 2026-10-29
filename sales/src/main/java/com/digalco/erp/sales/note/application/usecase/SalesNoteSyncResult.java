package com.digalco.erp.sales.note.application.usecase;

import java.time.Instant;

public record SalesNoteSyncResult(
        int exercise,
        int series,
        int number,
        Instant timestamp,
        Action action
) {

    public enum Action {
        CREATED,
        UPDATED
    }
}
