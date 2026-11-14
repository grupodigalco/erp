package com.digalco.erp.sales.note.domain.valueobjects;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.digalco.erp.sales.note.domain.exception.InvalidSalesNoteException;
import com.digalco.erp.sales.note.domain.valueobjects.SalesNoteId;
import com.digalco.erp.shared.domain.valueobjects.fiscal.Exercise;
import com.digalco.erp.shared.domain.valueobjects.fiscal.NoteNumber;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class SalesNoteIdTest {

    @Test
    @DisplayName("create with a null exercise is rejected")
    void create_with_a_null_exercise_is_rejected() {
        assertThatThrownBy(() -> SalesNoteId.create(null, NoteNumber.create(42)))
                .isInstanceOf(InvalidSalesNoteException.class)
                .hasMessageContaining("id.exercise");
    }

    @Test
    @DisplayName("create with a null number is rejected")
    void create_with_a_null_number_is_rejected() {
        assertThatThrownBy(() -> SalesNoteId.create(Exercise.create(2026), null))
                .isInstanceOf(InvalidSalesNoteException.class)
                .hasMessageContaining("id.number");
    }

    @Test
    @DisplayName("create with raw values builds the identity")
    void create_with_raw_values_builds_the_identity() {
        SalesNoteId id = SalesNoteId.create(2026, 42);

        assertThat(id.exercise()).isEqualTo(Exercise.create(2026));
        assertThat(id.number()).isEqualTo(NoteNumber.create(42));
    }

    @Test
    @DisplayName("two identities with the same exercise and number are equal")
    void two_identities_with_the_same_exercise_and_number_are_equal() {
        assertThat(SalesNoteId.create(2026, 42)).isEqualTo(SalesNoteId.create(2026, 42));
    }

    @Test
    @DisplayName("two identities with a different number are not equal")
    void two_identities_with_a_different_number_are_not_equal() {
        assertThat(SalesNoteId.create(2026, 42)).isNotEqualTo(SalesNoteId.create(2026, 43));
    }

    @Test
    @DisplayName("two identities with a different exercise are not equal")
    void two_identities_with_a_different_exercise_are_not_equal() {
        assertThat(SalesNoteId.create(2026, 42)).isNotEqualTo(SalesNoteId.create(2025, 42));
    }
}
