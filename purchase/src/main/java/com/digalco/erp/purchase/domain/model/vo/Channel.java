package com.digalco.erp.purchase.domain.model.vo;

public record Channel(String value) {

    private static final int MAX_LENGTH = 2;

    public Channel {
        // Compact constructor intentionally empty. See ADR-007.
    }

    public static Channel create(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new IllegalArgumentException("channel must not be blank");
        }
        String trimmed = raw.trim();
        if (trimmed.length() > MAX_LENGTH) {
            throw new IllegalArgumentException("channel must have at most 2 characters: " + trimmed);
        }
        return new Channel(trimmed);
    }
}
