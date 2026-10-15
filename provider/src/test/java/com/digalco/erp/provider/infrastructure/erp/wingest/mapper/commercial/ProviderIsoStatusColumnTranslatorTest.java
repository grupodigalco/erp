package com.digalco.erp.provider.infrastructure.erp.wingest.mapper.commercial;

import com.digalco.erp.provider.domain.valueobjects.IsoStatus;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("ProviderIsoStatusColumnTranslator (IsoStatus ↔ estiso ordinal — inverso estricto)")
class ProviderIsoStatusColumnTranslatorTest {

    @Nested
    @DisplayName("toColumn: IsoStatus enum → ordinal string")
    class ToColumn {

        @ParameterizedTest(name = "IsoStatus.{0} → \"{1}\" (ordinal as string)")
        @CsvSource({
                "NONE, 0",
                "CERTIFICATE_APPROVED, 1",
                "HISTORY_APPROVED, 2",
                "TRIAL_APPROVED, 3",
                "REJECTED_APPROVED, 4",
                "REJECTED, 5"
        })
        @DisplayName("Every enum value projects to its ordinal as a decimal string")
        void every_isoStatus_projects_to_ordinal_string(String enumName, String expected) {
            assertThat(ProviderIsoStatusColumnTranslator.toColumn(IsoStatus.valueOf(enumName)))
                    .as("IsoStatus.%s must project to ordinal=%s", enumName)
                    .isEqualTo(expected);
        }
    }

    @Nested
    @DisplayName("toDomain: string → IsoStatus (read path)")
    class ToDomain {

        @ParameterizedTest(name = "estiso \"{0}\" → IsoStatus.{1}")
        @CsvSource({
                "0, NONE",
                "1, CERTIFICATE_APPROVED",
                "2, HISTORY_APPROVED",
                "3, TRIAL_APPROVED",
                "4, REJECTED_APPROVED",
                "5, REJECTED"
        })
        @DisplayName("Every valid ordinal string (0..5) projects to its corresponding IsoStatus value")
        void every_valid_ordinal_projects_to_isoStatus(String estiso, String enumName) {
            assertThat(ProviderIsoStatusColumnTranslator.toDomain(estiso))
                    .isEqualTo(IsoStatus.valueOf(enumName));
        }

        @Test
        @DisplayName("null estiso throws IllegalStateException — DDL says NOT NULL, null is data corruption")
        void estiso_null_throws_IllegalStateException() {
            assertThatThrownBy(() -> ProviderIsoStatusColumnTranslator.toDomain(null))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("estiso")
                    .hasMessageContaining("null");
        }

        @Test
        @DisplayName("blank estiso ('') throws IllegalStateException — DDL says NOT NULL, blank is data corruption")
        void estiso_blank_throws_IllegalStateException() {
            assertThatThrownBy(() -> ProviderIsoStatusColumnTranslator.toDomain(""))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("estiso");
        }

        @Test
        @DisplayName("whitespace-only estiso ('   ') throws IllegalStateException")
        void estiso_whitespace_throws_IllegalStateException() {
            assertThatThrownBy(() -> ProviderIsoStatusColumnTranslator.toDomain("   "))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("estiso");
        }

        @ParameterizedTest(name = "estiso \"{0}\" (non-numeric) → IllegalStateException")
        @ValueSource(strings = {"abc", "3.5", "1a", "1.0"})
        @DisplayName("Non-numeric estiso values throw IllegalStateException")
        void estiso_non_numeric_throws_IllegalStateException(String estiso) {
            assertThatThrownBy(() -> ProviderIsoStatusColumnTranslator.toDomain(estiso))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("estiso");
        }

        @ParameterizedTest(name = "estiso \"{0}\" (out of range) → IllegalStateException")
        @ValueSource(strings = {"-1", "6", "7", "50", "99"})
        @DisplayName("Out-of-range ordinals (negative, >=6) throw IllegalStateException with the offending value")
        void estiso_out_of_range_throws_IllegalStateException(String estiso) {
            assertThatThrownBy(() -> ProviderIsoStatusColumnTranslator.toDomain(estiso))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("estiso")
                    .hasMessageContaining(estiso);
        }
    }

    @Nested
    @DisplayName("Round-trip: toDomain(toColumn(t)) == t and toColumn(toDomain(n)) == n")
    class RoundTrip {

        @ParameterizedTest(name = "IsoStatus.{0} → estiso → back to {0}")
        @CsvSource({
                "NONE",
                "CERTIFICATE_APPROVED",
                "HISTORY_APPROVED",
                "TRIAL_APPROVED",
                "REJECTED_APPROVED",
                "REJECTED"
        })
        @DisplayName("Every enum value survives a full toColumn + toDomain round-trip")
        void every_isoStatus_round_trips_through_estiso(String enumName) {
            IsoStatus original = IsoStatus.valueOf(enumName);

            String estiso = ProviderIsoStatusColumnTranslator.toColumn(original);
            IsoStatus back = ProviderIsoStatusColumnTranslator.toDomain(estiso);

            assertThat(back).isEqualTo(original);
        }

        @ParameterizedTest(name = "estiso \"{0}\" → IsoStatus → back to \"{0}\"")
        @CsvSource({"0", "1", "2", "3", "4", "5"})
        @DisplayName("Every valid ordinal string survives a full toDomain + toColumn round-trip")
        void every_valid_ordinal_round_trips_through_isoStatus(String estiso) {
            IsoStatus iso = ProviderIsoStatusColumnTranslator.toDomain(estiso);
            String back = ProviderIsoStatusColumnTranslator.toColumn(iso);

            assertThat(back).isEqualTo(estiso);
        }
    }
}