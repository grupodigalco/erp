package com.digalco.erp.shared.infrastructure.erp.wingest.mapping;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;

@DisplayName("WingestDateTranslator — the canonical translation between a domain date and a Wingest datetime column")
class WingestDateTranslatorTest {

    @Test
    @DisplayName("A date becomes the start of its day")
    void toColumn_widens_a_date_to_the_start_of_its_day() {
        LocalDateTime column = WingestDateTranslator.toColumn(LocalDate.of(2026, 3, 1));

        assertThat(column).isEqualTo(LocalDateTime.of(2026, 3, 1, 0, 0));
    }

    @Test
    @DisplayName("A missing date becomes a missing column")
    void toColumn_returns_null_for_a_missing_date() {
        assertThat(WingestDateTranslator.toColumn(null)).isNull();
    }

    @Test
    @DisplayName("A missing column becomes a missing date")
    void toDomain_returns_null_for_a_missing_column() {
        assertThat(WingestDateTranslator.toDomain(null)).isNull();
    }

    @Test
    @DisplayName("A column becomes the day it belongs to")
    void toDomain_narrows_a_column_to_its_day() {
        LocalDate day = WingestDateTranslator.toDomain(LocalDateTime.of(2026, 3, 1, 10, 30));

        assertThat(day).isEqualTo(LocalDate.of(2026, 3, 1));
    }

    @Test
    @DisplayName("The added days are applied and the result stays at the start of the day")
    void toColumn_adds_the_days_and_keeps_the_start_of_the_day() {
        LocalDateTime column = WingestDateTranslator.toColumn(LocalDate.of(2026, 3, 1), 30);

        assertThat(column).isEqualTo(LocalDateTime.of(2026, 3, 31, 0, 0));
    }

    @Test
    @DisplayName("A warranty that would run past the representable range is clamped to the last day instead of failing")
    void toColumn_clamps_the_added_days_to_the_representable_range() {
        LocalDateTime column = WingestDateTranslator.toColumn(LocalDate.MAX, 30);

        assertThat(column).isEqualTo(LocalDate.MAX.atStartOfDay());
    }

    @Test
    @DisplayName("The exclusive bound of a day is the start of the next day")
    void exclusiveUpperBound_is_the_start_of_the_next_day() {
        LocalDateTime bound = WingestDateTranslator.exclusiveUpperBound(LocalDate.of(2026, 3, 1));

        assertThat(bound).isEqualTo(LocalDateTime.of(2026, 3, 2, 0, 0));
    }

    @Test
    @DisplayName("The exclusive bound of the last representable day covers the whole day instead of failing")
    void exclusiveUpperBound_covers_the_whole_last_day() {
        LocalDateTime bound = WingestDateTranslator.exclusiveUpperBound(LocalDate.MAX);

        assertThatCode(() -> WingestDateTranslator.exclusiveUpperBound(LocalDate.MAX))
                .doesNotThrowAnyException();
        assertThat(bound).isEqualTo(LocalDateTime.MAX);
    }

    @Test
    @DisplayName("A missing day has no exclusive bound")
    void exclusiveUpperBound_returns_null_for_a_missing_day() {
        assertThat(WingestDateTranslator.exclusiveUpperBound(null)).isNull();
    }

    @Test
    @DisplayName("The snapshot text of a column is the ISO text of its day")
    void toSnapshotText_renders_the_iso_text_of_the_day() {
        String text = WingestDateTranslator.toSnapshotText(LocalDateTime.of(2026, 3, 1, 10, 30));

        assertThat(text).isEqualTo("2026-03-01");
    }

    @Test
    @DisplayName("A missing column has no snapshot text")
    void toSnapshotText_returns_null_for_a_missing_column() {
        assertThat(WingestDateTranslator.toSnapshotText(null)).isNull();
    }
}
