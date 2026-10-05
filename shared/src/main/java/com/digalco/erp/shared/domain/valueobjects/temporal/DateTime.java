package com.digalco.erp.shared.domain.valueobjects.temporal;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.ResolverStyle;
import java.util.Objects;

public record DateTime(LocalDateTime value) {

    public static final String FORMAT = "dd-MM-yyyy HH:mm:ss";

    private static final DateTimeFormatter FORMATTER =
            DateTimeFormatter.ofPattern("dd-MM-uuuu HH:mm:ss")
                    .withResolverStyle(ResolverStyle.STRICT);

    public static DateTime of(LocalDateTime value) {
        return value == null ? null : new DateTime(value);
    }

    public static DateTime of(String text) {
        return text == null ? null
                : of(LocalDateTime.parse(text, FORMATTER));
    }

    public static DateTime now() {
        return of(LocalDateTime.now());
    }

    public String formatted() {
        return Objects.requireNonNull(value, "value").format(FORMATTER);
    }
}