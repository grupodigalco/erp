package com.digalco.erp.customer.domain.valueobjects;

import com.digalco.erp.shared.domain.exception.InvalidNameException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link Activity}.
 * <p>
 * The VO mirrors {@code TradeName} semantics: verbatim, non-null,
 * non-blank. The list of activities is open and may change upstream —
 * the VO validates <em>shape</em>, not <em>content</em>.
 */
@DisplayName("Activity value object")
class ActivityTest {

    @Nested
    @DisplayName("valid construction")
    class ValidConstruction {

        @Test
        @DisplayName("typical value is accepted verbatim (\"Empresa\")")
        void typical_accepted() {
            Activity activity = new Activity("Empresa");
            assertThat(activity.value()).isEqualTo("Empresa");
        }

        @Test
        @DisplayName("multi-word value preserved verbatim (\"Organismo Público\")")
        void multiWord_accepted() {
            Activity activity = new Activity("Organismo Público");
            assertThat(activity.value()).isEqualTo("Organismo Público");
        }

        @Test
        @DisplayName("value with leading/trailing spaces kept verbatim (no trim)")
        void padded_keptVerbatim() {
            Activity activity = new Activity("  Particular  ");
            assertThat(activity.value()).isEqualTo("  Particular  ");
        }
    }

    @Nested
    @DisplayName("invariant violations")
    class InvariantViolations {

        @Test
        @DisplayName("null throws InvalidNameException with fieldName=activity")
        void null_rejected() {
            assertThatThrownBy(() -> new Activity(null))
                    .isInstanceOf(InvalidNameException.class)
                    .satisfies(ex -> assertThat(((InvalidNameException) ex).fieldName())
                            .isEqualTo("activity"));
        }

        @ParameterizedTest
        @NullAndEmptySource
        @ValueSource(strings = {" ", "   ", "\t", "\n"})
        @DisplayName("blank strings throw InvalidNameException")
        void blank_rejected(String input) {
            assertThatThrownBy(() -> new Activity(input))
                    .isInstanceOf(InvalidNameException.class);
        }
    }

    @Test
    @DisplayName("Two Activity instances with the same value are equal (record semantics)")
    void equality_byValue() {
        assertThat(new Activity("Particular")).isEqualTo(new Activity("Particular"));
        assertThat(new Activity("Particular").hashCode())
                .isEqualTo(new Activity("Particular").hashCode());
    }
}