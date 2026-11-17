package com.digalco.erp.purchase.note.domain.model.vo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.digalco.erp.purchase.note.domain.exception.InvalidPurchaseNoteException;
import com.digalco.erp.shared.domain.valueobjects.fiscal.Exercise;
import com.digalco.erp.shared.domain.valueobjects.fiscal.NoteNumber;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("PurchaseNoteId value object")
class PurchaseNoteIdTest {

    @Test
    @DisplayName("the identity of the note is its exercise and its number")
    void theIdentityOfTheNoteIsItsExerciseAndItsNumber() {
        PurchaseNoteId id = PurchaseNoteId.create(Exercise.create(2026), NoteNumber.create(42));

        assertThat(id.exercise().value()).isEqualTo(2026);
        assertThat(id.number().value()).isEqualTo(42);
    }

    @Test
    @DisplayName("the identity is built from the plain numbers of the exercise and the note")
    void theIdentityIsBuiltFromThePlainNumbersOfTheExerciseAndTheNote() {
        PurchaseNoteId id = PurchaseNoteId.create(2026, 42);

        assertThat(id.exercise().value()).isEqualTo(2026);
        assertThat(id.number().value()).isEqualTo(42);
    }

    @Test
    @DisplayName("an absent exercise is rejected")
    void anAbsentExerciseIsRejected() {
        assertThatThrownBy(() -> PurchaseNoteId.create(null, NoteNumber.create(42)))
                .isInstanceOf(InvalidPurchaseNoteException.class)
                .hasMessageContaining("id.exercise");
    }

    @Test
    @DisplayName("an absent number is rejected")
    void anAbsentNumberIsRejected() {
        assertThatThrownBy(() -> PurchaseNoteId.create(Exercise.create(2026), null))
                .isInstanceOf(InvalidPurchaseNoteException.class)
                .hasMessageContaining("id.number");
    }
}
