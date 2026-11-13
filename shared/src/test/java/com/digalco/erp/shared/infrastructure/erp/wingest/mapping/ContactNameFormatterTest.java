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
    @DisplayName("null first → empty string (no 'null' literal)")
    void format_null_first_collapses_to_empty_string() {
        assertThat(ContactNameFormatter.format(null, "Pérez"))
                .as("a null first name collapses to '' — the formatter never emits the literal 'null'")
                .isEmpty();
    }
}
