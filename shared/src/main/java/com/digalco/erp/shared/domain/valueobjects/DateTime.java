package com.digalco.erp.shared.domain.valueobjects;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.ResolverStyle;
import java.util.Objects;

/**
 * Calendar-date-and-time wrapper for the project's canonical format
 * ({@code dd-MM-yyyy HH:mm:ss}). A thin, immutable wrapper around
 * {@link LocalDateTime} that centralises the format string so any
 * module can rely on it via {@link #FORMAT}.
 * <p>
 * The factory accepts both {@link LocalDateTime} and {@code String}
 * (parsed via the canonical format). String parsing is the only
 * validation step; the VO has no opinion on whether a timestamp is
 * "in the past" or "in the future" — those are domain rules that live
 * in a domain-specific VO that <em>composes</em> this one (e.g. a
 * registration-date VO).
 * <p>
 * Future arithmetic methods (e.g. {@code plusDays(int)},
 * {@code minusDays(int)}, {@code plus(Duration)}, {@code isBefore},
 * {@code isAfter}, {@code difference}) are <em>not</em> implemented
 * yet — they will be added in their own commit when the first use
 * case arrives (YAGNI).
 *
 * <h2>Two construction paths</h2>
 *
 * <ul>
 *   <li>{@link #of(LocalDateTime)} / {@link #of(String)} — validated,
 *       for DTO → Domain. The {@code String} overload parses via the
 *       canonical format (throws {@code DateTimeParseException} on
 *       malformed input). Both overloads return {@code null} for
 *       {@code null} input.</li>
 *   <li>{@code new DateTime(value)} — unvalidated, for Entity → Domain.
 *       The canonical constructor accepts any {@link LocalDateTime}
 *       including {@code null}, wrapping it in a {@code DateTime}
 *       instance. No parsing, no checks. See ADR-007.</li>
 * </ul>
 *
 * <p>Only mappers may instantiate this VO.</p>
 *
 * @param value the wrapped datetime
 */
public record DateTime(LocalDateTime value) {

    /** Canonical format used everywhere in the app: dd-MM-yyyy HH:mm:ss. */
    public static final String FORMAT = "dd-MM-yyyy HH:mm:ss";

    /**
     * Internal formatter uses {@code uuuu} (proleptic year) so the
     * STRICT resolver style accepts it — {@code yyyy} requires era
     * information which {@link LocalDateTime} does not carry. The
     * output is bit-identical to {@code yyyy} for our use cases.
     */
    private static final DateTimeFormatter FORMATTER =
            DateTimeFormatter.ofPattern("dd-MM-uuuu HH:mm:ss")
                    .withResolverStyle(ResolverStyle.STRICT);

    /**
     * Wrap a {@link LocalDateTime}. {@code null} passes through so
     * callers can model optional datetimes without sentinel values.
     *
     * @param value the datetime to wrap (nullable)
     * @return a {@code DateTime} wrapping {@code value}, or
     *         {@code null} when {@code value} is {@code null}
     */
    public static DateTime of(LocalDateTime value) {
        return value == null ? null : new DateTime(value);
    }

    /**
     * Parse from the canonical format string.
     *
     * @param text a {@code dd-MM-yyyy HH:mm:ss}-formatted string, or
     *             {@code null}
     * @return a {@code DateTime}, or {@code null} when {@code text}
     *         is {@code null}
     * @throws java.time.format.DateTimeParseException if {@code text}
     *         does not match the canonical format
     */
    public static DateTime of(String text) {
        return text == null ? null
                : of(LocalDateTime.parse(text, FORMATTER));
    }

    /**
     * Current datetime.
     *
     * @return a {@code DateTime} wrapping {@link LocalDateTime#now()}
     */
    public static DateTime now() {
        return of(LocalDateTime.now());
    }

    /**
     * Render as the canonical format string.
     *
     * @return the {@code dd-MM-yyyy HH:mm:ss} representation
     */
    public String formatted() {
        return Objects.requireNonNull(value, "value").format(FORMATTER);
    }
}