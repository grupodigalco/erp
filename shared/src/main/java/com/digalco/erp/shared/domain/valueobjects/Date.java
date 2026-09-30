package com.digalco.erp.shared.domain.valueobjects;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.ResolverStyle;
import java.util.Objects;

/**
 * Calendar date wrapper for the project's canonical format
 * ({@code dd-MM-yyyy}). A thin, immutable wrapper around
 * {@link LocalDate} that centralises the format string so any module
 * can rely on it via {@link #FORMAT}.
 * <p>
 * The factory accepts both {@link LocalDate} and {@code String} (parsed
 * via the canonical format). String parsing is the only validation
 * step; the VO has no opinion on whether a date is "in the past" or
 * "in the future" — those are domain rules that live in a
 * domain-specific VO that <em>composes</em> this one (e.g. a
 * registration-date VO).
 * <p>
 * Future arithmetic methods (e.g. {@code plusDays(int)},
 * {@code minusDays(int)}, {@code isBefore(Date)}, {@code difference})
 * are <em>not</em> implemented yet — they will be added in their own
 * commit when the first use case arrives (YAGNI).
 *
 * <h2>Two construction paths</h2>
 *
 * <ul>
 *   <li>{@link #of(LocalDate)} / {@link #of(String)} — validated, for
 *       DTO → Domain. The {@code String} overload parses via the
 *       canonical format (throws {@code DateTimeParseException} on
 *       malformed input). Both overloads return {@code null} for
 *       {@code null} input.</li>
 *   <li>{@code new Date(value)} — unvalidated, for Entity → Domain. The
 *       canonical constructor accepts any {@link LocalDate} including
 *       {@code null}, wrapping it in a {@code Date} instance. No
 *       parsing, no checks. See ADR-007.</li>
 * </ul>
 *
 * <p>Only mappers may instantiate this VO.</p>
 *
 * @param value the wrapped calendar date
 */
public record Date(LocalDate value) {

    /** Canonical format used everywhere in the app: dd-MM-yyyy. */
    public static final String FORMAT = "dd-MM-yyyy";

    private static final DateTimeFormatter FORMATTER =
            DateTimeFormatter.ofPattern("dd-MM-uuuu")
                    .withResolverStyle(ResolverStyle.STRICT);

    /**
     * Wrap a {@link LocalDate}. {@code null} passes through so callers
     * can model optional dates without sentinel values.
     *
     * @param value the date to wrap (nullable)
     * @return a {@code Date} wrapping {@code value}, or {@code null} when
     *         {@code value} is {@code null}
     */
    public static Date of(LocalDate value) {
        return value == null ? null : new Date(value);
    }

    /**
     * Parse from the canonical format string.
     *
     * @param text a {@code dd-MM-yyyy}-formatted string, or {@code null}
     * @return a {@code Date}, or {@code null} when {@code text} is
     *         {@code null}
     * @throws java.time.format.DateTimeParseException if {@code text}
     *         does not match the canonical format
     */
    public static Date of(String text) {
        return text == null ? null : of(LocalDate.parse(text, FORMATTER));
    }

    /**
     * Current calendar date.
     *
     * @return a {@code Date} wrapping {@link LocalDate#now()}
     */
    public static Date today() {
        return of(LocalDate.now());
    }

    /**
     * Render as the canonical format string.
     *
     * @return the {@code dd-MM-yyyy} representation
     */
    public String formatted() {
        return Objects.requireNonNull(value, "value").format(FORMATTER);
    }
}