package com.digalco.erp.shared.infrastructure.erp.wingest.mapping;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("ContactNameFormatter (first + ' ' + last composition)")
class ContactNameFormatterTest {

    @Test
    @DisplayName("first + last → 'first last' (joined by a single space)")
    void format_first_and_last_joins_with_single_space() {
        assertThat(ContactNameFormatter.format("Juan", "Pérez"))
                .as("Both names present: join with exactly one space — no trailing space, no extra spaces")
                .isEqualTo("Juan Pérez");
    }

    @Test
    @DisplayName("blank last (' ') collapses to first only — no trailing space")
    void format_blank_last_collapses_to_first_only() {
        assertThat(ContactNameFormatter.format("Juan", " "))
                .as("A whitespace-only last name must collapse to first verbatim — no trailing space")
                .isEqualTo("Juan");
    }

    @Test
    @DisplayName("empty last ('') collapses to first only (matches the blank branch)")
    void format_empty_last_collapses_to_first_only() {
        assertThat(ContactNameFormatter.format("Juan", ""))
                .as("An empty last name must collapse to first verbatim (same code path as the blank branch)")
                .isEqualTo("Juan");
    }

    @Test
    @DisplayName("only the last name → the last name alone (the surname is never dropped)")
    void format_only_last_returns_the_last_name() {
        assertThat(ContactNameFormatter.format(null, "Pérez"))
                .as("a null first name must not discard the last name — the last name is the whole name")
                .isEqualTo("Pérez");
    }

    @Test
    @DisplayName("only the last name (blank first) → the last name alone")
    void format_blank_first_returns_the_last_name() {
        assertThat(ContactNameFormatter.format("   ", "Pérez"))
                .as("a blank first name is absence — the last name is the whole name")
                .isEqualTo("Pérez");
    }

    @Test
    @DisplayName("only the first name → the first name alone")
    void format_only_first_returns_the_first_name() {
        assertThat(ContactNameFormatter.format("Juan", null))
                .as("a null last name collapses to the first name verbatim")
                .isEqualTo("Juan");
    }

    @Test
    @DisplayName("both absent → empty string (no 'null' literal)")
    void format_both_null_collapses_to_empty_string() {
        assertThat(ContactNameFormatter.format(null, null))
                .as("no name at all collapses to '' — the formatter never emits the literal 'null'")
                .isEmpty();
    }

    @Test
    @DisplayName("both blank → empty string")
    void format_both_blank_collapses_to_empty_string() {
        assertThat(ContactNameFormatter.format(" ", "  "))
                .as("two blank names collapse to '' — never a lone space")
                .isEmpty();
    }

    @Test
    @DisplayName("the formatter does NOT trim — a trailing space in the first name is preserved")
    void format_does_not_trim_the_first_name() {
        assertThat(ContactNameFormatter.format("Juan ", "Pérez"))
                .as("trimming belongs to the mapper (ADR-007 §3.2), never to the formatter — "
                        + "the trailing space survives and the two values are joined by exactly one space")
                .isEqualTo("Juan  Pérez");
    }

    @Test
    @DisplayName("the formatter does NOT trim — a leading space in the first name is preserved")
    void format_does_not_trim_the_leading_space() {
        assertThat(ContactNameFormatter.format(" Juan", "Pérez"))
                .as("trimming belongs to the mapper (ADR-007 §3.2), never to the formatter — "
                        + "the leading space survives verbatim")
                .isEqualTo(" Juan Pérez");
    }
}
