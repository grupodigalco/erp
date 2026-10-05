package com.digalco.erp.shared.domain.valueobjects.temporal;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.ResolverStyle;
import java.util.Objects;

public record Date(LocalDate value) {

    public static final String FORMAT = "dd-MM-yyyy";

    private static final DateTimeFormatter FORMATTER =
            DateTimeFormatter.ofPattern("dd-MM-uuuu")
                    .withResolverStyle(ResolverStyle.STRICT);

    public static Date of(LocalDate value) {
        return value == null ? null : new Date(value);
    }

    public static Date of(String text) {
        return text == null ? null : of(LocalDate.parse(text, FORMATTER));
    }

    public static Date today() {
        return of(LocalDate.now());
    }

    public String formatted() {
        return Objects.requireNonNull(value, "value").format(FORMATTER);
    }
}