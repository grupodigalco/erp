package com.digalco.erp.provider.domain.valueobjects;

import com.digalco.erp.provider.domain.exception.InvalidIsoStatusException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EmptySource;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("IsoStatus enum")
class IsoStatusTest {

    @Nested
    @DisplayName("fromCode() — round-trip")
    class RoundTrip {

        @ParameterizedTest(name = "{0}.name() → {0}")
        @EnumSource(IsoStatus.class)
        @DisplayName("each enum value resolves back to itself by name()")
        void eachValue_resolvesByName(IsoStatus expected) {
            assertThat(IsoStatus.fromCode(expected.name())).isEqualTo(expected);
        }
    }

    @Nested
    @DisplayName("fromCode() — sentinel (no ISO certification)")
    class Sentinel {

        @ParameterizedTest(name = "blank \"[{0}]\" → NONE")
        @EmptySource
        @ValueSource(strings = {"   ", "\t", "\n"})
        @DisplayName("empty / whitespace-only input → NONE")
        void blankOrWhitespace_isSentinel(String input) {
            assertThat(IsoStatus.fromCode(input)).isEqualTo(IsoStatus.NONE);
        }
    }

    @Nested
    @DisplayName("fromCode() — normalisation")
    class Normalisation {

        @Test
        @DisplayName("lowercase + surrounding whitespace resolves to the matching enum constant")
        void trimsAndUppercases() {
            assertThat(IsoStatus.fromCode("  certificate_approved  "))
                    .isEqualTo(IsoStatus.CERTIFICATE_APPROVED);
        }
    }

    @Nested
    @DisplayName("fromCode() — rejection")
    class Rejection {

        @Test
        @DisplayName("null → InvalidIsoStatusException")
        void null_rejected() {
            assertThatThrownBy(() -> IsoStatus.fromCode(null))
                    .isInstanceOf(InvalidIsoStatusException.class);
        }

        @ParameterizedTest(name = "unknown code \"{0}\" → exception preserving original value")
        @ValueSource(strings = {"NOPE", "solenso", "APROBADO", "FOO_BAR"})
        @DisplayName("unknown / typo code → InvalidIsoStatusException carrying the offending value")
        void unknownCode_rejected(String input) {
            assertThatThrownBy(() -> IsoStatus.fromCode(input))
                    .isInstanceOf(InvalidIsoStatusException.class)
                    .satisfies(ex -> assertThat(((InvalidIsoStatusException) ex).code())
                                    .isEqualTo(input));
        }
    }

    @Nested
    @DisplayName("description()")
    class Description {

        @Test
        @DisplayName("each value exposes its declared description verbatim")
        void description_matchesDeclaration() {
            assertThat(IsoStatus.NONE.description()).isEmpty();
            assertThat(IsoStatus.CERTIFICATE_APPROVED.description()).isEqualTo("Aprovado por certificado/ISO");
            assertThat(IsoStatus.HISTORY_APPROVED.description()).isEqualTo("Aprobado por Histórico");
            assertThat(IsoStatus.TRIAL_APPROVED.description()).isEqualTo("Aprovado por período de prueba");
            assertThat(IsoStatus.REJECTED_APPROVED.description()).isEqualTo("Aprobado por suspenso");
            assertThat(IsoStatus.REJECTED.description()).isEqualTo("Suspenso");
        }
    }
}