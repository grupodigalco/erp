package com.digalco.erp.provider.infrastructure.erp.wingest.mapper.others;

import com.digalco.erp.provider.domain.entities.Provider;
import com.digalco.erp.provider.infrastructure.erp.wingest.entity.ProviderEntity;
import com.digalco.erp.provider.infrastructure.erp.wingest.testutil.ProviderMother;
import com.digalco.erp.shared.domain.valueobjects.temporal.RegistrationDate;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("ProviderOthersMapper (audit ts/comts + bloquear mirror + obs collapse + resolveRegistrationDate + resolveNotes)")
class ProviderOthersMapperTest {

    // ====================================================================
    // toEntity — Provider aggregate → ProviderEntityOthersFields embeddable
    //
    // El método SIEMPRE escribe:
    //   ts       ← LocalDateTime.now()                  (audit stamp, refreshed per call)
    //   comts    ← LocalDateTime.now()                  (same as ts; @UpdateTimestamp refreshes on UPDATE)
    //   bloquear ← customer.active()                     (mirrors the active flag)
    //   obs      ← customer.notes() != null ? notes : "" (null notes collapse to "")
    // Y NO TOCA las otras 18 columnas (aviso, pagweb, codidi, cuecon,
    // cueconser, acc, codean, condentr, horarioent, desope, 7 booleans,
    // 2 BigDecimals — DDL defaults).
    // ====================================================================

    @Nested
    @DisplayName("toEntity: stamp ts at every apply (audit)")
    class ToEntityTs {

        @Test
        @DisplayName("ts sits between the before/after captures — mapper-stamped (not constructor default)")
        void toEntity_sets_ts_to_localDateTime_now() throws Exception {
            ProviderEntity entity = new ProviderEntity();
            // 5 ms gap so a stamp on the correct monotonic clock is
            // distinguishable from the constructor default that lives
            // before the gap.
            Thread.sleep(5);
            LocalDateTime preApply = LocalDateTime.now();

            ProviderOthersMapper.toEntity(entity, ProviderMother.aValidProvider().build());

            LocalDateTime postApply = LocalDateTime.now();

            assertThat(entity.getOthersFields().getTs())
                    .as("toEntity must stamp ts freshly on every call (>= preApply, <= postApply)")
                    .isAfterOrEqualTo(preApply)
                    .isBeforeOrEqualTo(postApply)
                    .isAfter(preApply.minus(5, ChronoUnit.MILLIS));
        }

        @Test
        @DisplayName("comts sits between the before/after captures — mapper-stamped (interpretation B)")
        void toEntity_sets_comts_to_localDateTime_now() throws Exception {
            ProviderEntity entity = new ProviderEntity();
            Thread.sleep(5);
            LocalDateTime preApply = LocalDateTime.now();

            ProviderOthersMapper.toEntity(entity, ProviderMother.aValidProvider().build());

            LocalDateTime postApply = LocalDateTime.now();

            assertThat(entity.getOthersFields().getComts())
                    .as("toEntity must stamp comts freshly on every call (interpretation B — Hibernate @UpdateTimestamp refreshes on UPDATE)")
                    .isAfterOrEqualTo(preApply)
                    .isBeforeOrEqualTo(postApply);
        }

        @Test
        @DisplayName("Two consecutive applies on fresh entities produce strictly increasing ts (refresh on every call)")
        void toEntity_two_consecutive_applies_produce_increasing_ts() throws Exception {
            ProviderEntity first = new ProviderEntity();
            ProviderEntity second = new ProviderEntity();
            Provider input = ProviderMother.aValidProvider().build();

            ProviderOthersMapper.toEntity(first, input);
            Thread.sleep(5);
            ProviderOthersMapper.toEntity(second, input);

            LocalDateTime firstTs = first.getOthersFields().getTs();
            LocalDateTime secondTs = second.getOthersFields().getTs();

            assertThat(secondTs)
                    .as("each toEntity must stamp ts freshly — second stamp strictly after the first")
                    .isAfter(firstTs);
        }
    }

    @Nested
    @DisplayName("toEntity: bloquear ← customer.active() (mirror — provider does NOT invert on read)")
    class ToEntityBloquear {

        @Test
        @DisplayName("active=true → bloquear=true (mirrors the provider active flag)")
        void toEntity_bloquear_mirrors_provider_active_flag_true() {
            ProviderEntity entity = new ProviderEntity();

            ProviderOthersMapper.toEntity(entity, ProviderMother.aValidProvider().withActive(true).build());

            assertThat(entity.getOthersFields().isBloquear())
                    .as("bloquear must mirror provider.active() — true in, true out (no inversion on the apply path)")
                    .isTrue();
        }

        @Test
        @DisplayName("active=false → bloquear=false (mirrors the provider active flag)")
        void toEntity_bloquear_mirrors_provider_active_flag_false() {
            ProviderEntity entity = new ProviderEntity();

            ProviderOthersMapper.toEntity(entity, ProviderMother.aValidProvider().withActive(false).build());

            assertThat(entity.getOthersFields().isBloquear())
                    .as("bloquear must mirror provider.active() — false in, false out (no inversion on the apply path)")
                    .isFalse();
        }
    }

    @Nested
    @DisplayName("toEntity: obs ← customer.notes() (null-safe collapse to \"\")")
    class ToEntityObs {

        @Test
        @DisplayName("notes present → obs stores the verbatim content (DDL varchar(MAX))")
        void toEntity_obs_persists_customer_notes_verbatim() {
            ProviderEntity entity = new ProviderEntity();
            String notes = "Proveedor VIP, contactar por la mañana";

            ProviderOthersMapper.toEntity(entity, ProviderMother.aValidProvider().withNotes(notes).build());

            assertThat(entity.getOthersFields().getObs())
                    .as("obs mirrors customer.notes() verbatim when the VO has content")
                    .isEqualTo(notes);
        }

        @Test
        @DisplayName("notes null → obs stores empty string (DDL NOT NULL, never null on the wire)")
        void toEntity_obs_collapses_null_notes_to_empty_string() {
            ProviderEntity entity = new ProviderEntity();

            ProviderOthersMapper.toEntity(entity, ProviderMother.aValidProvider().withNotes(null).build());

            assertThat(entity.getOthersFields().getObs())
                    .as("a null notes must collapse to '' on the write path — DDL NOT NULL contract")
                    .isEqualTo("");
        }
    }

    @Nested
    @DisplayName("toEntity: 18 untouched fields stay at the entity's constructor defaults")
    class ToEntityUntouchedFields {

        @Test
        @DisplayName("display/audit strings (aviso, pagweb, codidi, cuecon, cueconser, acc, codean, condentr, horarioent, desope) stay at default ''")
        void toEntity_display_strings_stay_at_default() {
            ProviderEntity entity = new ProviderEntity();

            ProviderOthersMapper.toEntity(entity, ProviderMother.aValidProvider().build());

            assertThat(entity.getOthersFields().getAviso()).isEqualTo("");
            assertThat(entity.getOthersFields().getPagweb()).isEqualTo("");
            assertThat(entity.getOthersFields().getCodidi()).isEqualTo("");
            assertThat(entity.getOthersFields().getCuecon()).isEqualTo("");
            assertThat(entity.getOthersFields().getCueconser()).isEqualTo("");
            assertThat(entity.getOthersFields().getAcc()).isEqualTo("");
            assertThat(entity.getOthersFields().getCodean()).isEqualTo("");
            assertThat(entity.getOthersFields().getCondentr()).isEqualTo("");
            assertThat(entity.getOthersFields().getHorarioent()).isEqualTo("");
            assertThat(entity.getOthersFields().getDesope()).isEqualTo("");
        }

        @Test
        @DisplayName("boolean flags (nocontab, obsoleto, duarel, ipnr, scrap, prorrata) stay at default false")
        void toEntity_boolean_flags_stay_at_default() {
            ProviderEntity entity = new ProviderEntity();

            ProviderOthersMapper.toEntity(entity, ProviderMother.aValidProvider().build());

            assertThat(entity.getOthersFields().isNocontab()).isFalse();
            assertThat(entity.getOthersFields().isObsoleto()).isFalse();
            assertThat(entity.getOthersFields().isDuarel()).isFalse();
            assertThat(entity.getOthersFields().isIpnr()).isFalse();
            assertThat(entity.getOthersFields().isScrap()).isFalse();
            assertThat(entity.getOthersFields().isProrrata()).isFalse();
        }

        @Test
        @DisplayName("numerics (mincompra, codprofis) stay at default ZERO")
        void toEntity_numerics_stay_at_default() {
            ProviderEntity entity = new ProviderEntity();

            ProviderOthersMapper.toEntity(entity, ProviderMother.aValidProvider().build());

            assertThat(entity.getOthersFields().getMincompra()).isEqualByComparingTo(java.math.BigDecimal.ZERO);
            assertThat(entity.getOthersFields().getCodprofis()).isEqualByComparingTo(java.math.BigDecimal.ZERO);
        }
    }

    // ====================================================================
    // resolveRegistrationDate — bypass canonical (ADR-007)
    //
    // The provider entity has no fecalt column. The natural source for
    // "registration date" is `ts` (the create-time audit stamp), which is
    // written on every toEntity. The read path uses the bypass canonical
    // `new RegistrationDate(...)` for legacy tolerance.
    // ====================================================================

    @Nested
    @DisplayName("resolveRegistrationDate: ts → RegistrationDate (bypass canonical)")
    class ResolveRegistrationDate {

        @Test
        @DisplayName("ts persisted on the entity projects into registrationDate().dateTime().value()")
        void resolveRegistrationDate_persists_ts_into_dateTime_value() {
            LocalDateTime stored = LocalDateTime.of(2024, 6, 15, 9, 30);
            ProviderEntity entity = new ProviderEntity();
            entity.getOthersFields().setTs(stored);

            RegistrationDate registrationDate = ProviderOthersMapper.resolveRegistrationDate(entity.getOthersFields());

            assertThat(registrationDate)
                    .as("resolveRegistrationDate must return a non-null VO when ts is set")
                    .isNotNull();
            assertThat(registrationDate.dateTime().value())
                    .as("the VO carries the persisted ts verbatim (no validation re-run)")
                    .isEqualTo(stored);
        }
    }

    // ====================================================================
    // resolveNotes — obs → notes (blank/null/whitespace collapse to null)
    //
    // El read path deriva notes desde el valor persistido en OBS. Un OBS
    // blank (DDL default, nunca escrito) colapsa a null — distinto del
    // apply path que escribe "" para notes null. La rama usa isBlank() —
    // whitespace-only también colapsa.
    // ====================================================================

    @Nested
    @DisplayName("resolveNotes: obs → notes (blank/null/whitespace collapse to null)")
    class ResolveNotes {

        @Test
        @DisplayName("OBS with content projects verbatim into notes")
        void resolveNotes_obs_with_content_projects_to_notes() {
            ProviderEntity entity = new ProviderEntity();
            entity.getOthersFields().setObs("Proveedor VIP, contactar por la mañana");

            assertThat(ProviderOthersMapper.resolveNotes(entity.getOthersFields()))
                    .as("OBS content must project into notes verbatim")
                    .isEqualTo("Proveedor VIP, contactar por la mañana");
        }

        @Test
        @DisplayName("OBS blank ('') collapses to null (DDL default / never written)")
        void resolveNotes_blank_obs_collapses_to_null() {
            ProviderEntity entity = new ProviderEntity();
            entity.getOthersFields().setObs("");

            assertThat(ProviderOthersMapper.resolveNotes(entity.getOthersFields()))
                    .as("A blank OBS must NOT surface as '' — collapse to null on the read path")
                    .isNull();
        }

        @Test
        @DisplayName("OBS whitespace-only ('   ') collapses to null (treat as 'no notes')")
        void resolveNotes_whitespace_obs_collapses_to_null() {
            ProviderEntity entity = new ProviderEntity();
            entity.getOthersFields().setObs("   ");

            assertThat(ProviderOthersMapper.resolveNotes(entity.getOthersFields()))
                    .as("Whitespace-only OBS must collapse to null — isBlank() is the trigger")
                    .isNull();
        }

        @Test
        @DisplayName("OBS null collapses to null (defensivo)")
        void resolveNotes_null_obs_collapses_to_null() {
            ProviderEntity entity = new ProviderEntity();
            entity.getOthersFields().setObs(null);

            assertThat(ProviderOthersMapper.resolveNotes(entity.getOthersFields()))
                    .as("A null OBS must collapse to null — no NPE on the read path")
                    .isNull();
        }
    }
}
