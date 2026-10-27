package com.digalco.erp.customer.infrastructure.erp.wingest.mapper.identification;

import com.digalco.erp.shared.domain.valueobjects.person.PersonType;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("PersonTypeColumnResolver (tipcli ↔ PersonType)")
class PersonTypeColumnResolverTest {

    private static final String TIPCLI_PAR = "PAR";
    private static final String TIPCLI_EMPP = "EMPP";

    // --------------------------------------------------------------------
    // Read path: tipcli → PersonType
    // --------------------------------------------------------------------

    @Nested
    @DisplayName("toDomain: tipcli → PersonType (read path)")
    class ToDomain {

        @Test
        @DisplayName("tipcli = 'PAR' → PersonType.PHYSICAL (case-insensitive canonical)")
        void tipcli_PAR_projects_to_PHYSICAL() {
            assertThat(PersonTypeColumnResolver.toDomain(TIPCLI_PAR))
                    .as("'PAR' is the only Wingest marker that maps to PersonType.PHYSICAL")
                    .isEqualTo(PersonType.PHYSICAL);
        }

        @ParameterizedTest(name = "tipcli = \"{0}\" → PersonType.PHYSICAL (normalization)")
        @ValueSource(strings = {"par", "Par", "pAR", "PAR", " Par ", "  par  ", "\tPAR\n"})
        @DisplayName("tipcli = 'par' / ' PAR ' (trim + uppercase) → PersonType.PHYSICAL (case + whitespace tolerant)")
        void tipcli_lowercase_or_padded_projects_to_PHYSICAL(String tipcli) {
            assertThat(PersonTypeColumnResolver.toDomain(tipcli))
                    .as("'PAR' is normalized: case + surrounding whitespace must collapse to PHYSICAL")
                    .isEqualTo(PersonType.PHYSICAL);
        }

        @ParameterizedTest(name = "tipcli = {0} → PersonType.LEGAL (default fallback)")
        @ValueSource(strings = {"EMP", "EMPP", "DIS", "DIS2", "COL", "ORG", "XYZ", "PARX"})
        @DisplayName("Any non-PAR tipcli (other client classifications) → PersonType.LEGAL")
        void tipcli_non_PAR_projects_to_LEGAL(String tipcli) {
            assertThat(PersonTypeColumnResolver.toDomain(tipcli))
                    .as("Only 'PAR' is PHYSICAL — every other Wingest client type collapses to LEGAL")
                    .isEqualTo(PersonType.LEGAL);
        }

        @ParameterizedTest(name = "tipcli = {0} → PersonType.LEGAL (DDL default / defensive)")
        @NullAndEmptySource
        @ValueSource(strings = {"   "})
        @DisplayName("tipcli null / empty / whitespace-only → PersonType.LEGAL (DDL NOT NULL default '', defensive)")
        void tipcli_null_or_blank_projects_to_LEGAL(String tipcli) {
            assertThat(PersonTypeColumnResolver.toDomain(tipcli))
                    .as("DDL default '' must not crash the read path; only 'PAR' triggers PHYSICAL")
                    .isEqualTo(PersonType.LEGAL);
        }
    }

    // --------------------------------------------------------------------
    // Write path: PersonType → tipcli
    // --------------------------------------------------------------------

    @Nested
    @DisplayName("toTipcli: PersonType → tipcli (write path)")
    class ToTipcli {

        @Test
        @DisplayName("PersonType.PHYSICAL → 'PAR'")
        void physical_projects_to_PAR() {
            assertThat(PersonTypeColumnResolver.toTipcli(PersonType.PHYSICAL))
                    .as("PHYSICAL is the inverse of 'PAR'")
                    .isEqualTo(TIPCLI_PAR);
        }

        @Test
        @DisplayName("PersonType.LEGAL → 'EMPP' (canonical company code)")
        void legal_projects_to_EMPP() {
            assertThat(PersonTypeColumnResolver.toTipcli(PersonType.LEGAL))
                    .as("LEGAL collapses to 'EMPP' (canonical company code in Wingest)")
                    .isEqualTo(TIPCLI_EMPP);
        }
    }

    // --------------------------------------------------------------------
    // Round-trip: every PersonType survives a full toTipcli + toDomain cycle
    // --------------------------------------------------------------------

    @Nested
    @DisplayName("Round-trip: toDomain(toTipcli(p)) == p for every PersonType")
    class RoundTrip {

        @Test
        @DisplayName("PHYSICAL round-trips through toTipcli + toDomain")
        void physical_round_trips() {
            PersonType back = PersonTypeColumnResolver.toDomain(
                    PersonTypeColumnResolver.toTipcli(PersonType.PHYSICAL));
            assertThat(back).isEqualTo(PersonType.PHYSICAL);
        }

        @Test
        @DisplayName("LEGAL round-trips through toTipcli + toDomain")
        void legal_round_trips() {
            PersonType back = PersonTypeColumnResolver.toDomain(
                    PersonTypeColumnResolver.toTipcli(PersonType.LEGAL));
            assertThat(back).isEqualTo(PersonType.LEGAL);
        }
    }
}
