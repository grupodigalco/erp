package com.digalco.erp.provider.infrastructure.erp.wingest.mapper.payment;

import com.digalco.erp.shared.domain.valueobjects.payment.Currency;
import com.digalco.erp.shared.domain.valueobjects.payment.InvalidCurrencyException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("ProviderCurrencyColumnTranslator (Currency ↔ coddiv Wingest code — inverso estricto bidireccional)")
class ProviderCurrencyColumnTranslatorTest {

    private static final String EMPTY_SENTINEL = "   ";

    @Nested
    @DisplayName("toColumn: Currency enum → Wingest 3-char code")
    class ToColumn {

        @Test
        @DisplayName("Currency.EUR projects to three spaces (base-currency empty-sentinel — matches DDL DEFAULT '')")
        void currency_EUR_projects_to_three_spaces() {
            assertThat(ProviderCurrencyColumnTranslator.toColumn(Currency.EUR))
                    .as("EUR must map to the DDL empty-sentinel '   ' (3 spaces)")
                    .isEqualTo(EMPTY_SENTINEL);
        }

        @Test
        @DisplayName("Currency.USD projects to '002'")
        void currency_USD_projects_to_002() {
            assertThat(ProviderCurrencyColumnTranslator.toColumn(Currency.USD))
                    .as("USD must map to Wingest code '002'")
                    .isEqualTo("002");
        }

        @Test
        @DisplayName("Currency.GBP projects to '003'")
        void currency_GBP_projects_to_003() {
            assertThat(ProviderCurrencyColumnTranslator.toColumn(Currency.GBP))
                    .as("GBP must map to Wingest code '003'")
                    .isEqualTo("003");
        }

        @Test
        @DisplayName("null currency projects to three spaces (defensivo — no NPE, mismo sentinel que EUR)")
        void currency_null_projects_to_three_spaces() {
            assertThat(ProviderCurrencyColumnTranslator.toColumn(null))
                    .as("A null Currency must not throw — it falls back to the same empty-sentinel as EUR")
                    .isEqualTo(EMPTY_SENTINEL);
        }

        @Test
        @DisplayName("Each non-null code is exactly 3 chars long (DDL varchar(3) cap)")
        void toColumn_output_is_always_three_chars() {
            assertThat(ProviderCurrencyColumnTranslator.toColumn(Currency.EUR)).hasSize(3);
            assertThat(ProviderCurrencyColumnTranslator.toColumn(Currency.USD)).hasSize(3);
            assertThat(ProviderCurrencyColumnTranslator.toColumn(Currency.GBP)).hasSize(3);
        }
    }

    @Nested
    @DisplayName("toDomain: Wingest 3-char code → Currency enum (inverso estricto de toColumn)")
    class ToDomain {

        @Test
        @DisplayName("'002' → Currency.USD (Wingest code for USD)")
        void toDomain_002_returns_USD() {
            assertThat(ProviderCurrencyColumnTranslator.toDomain("002"))
                    .as("Wingest code '002' must round-trip back to Currency.USD")
                    .isEqualTo(Currency.USD);
        }

        @Test
        @DisplayName("'003' → Currency.GBP (Wingest code for GBP)")
        void toDomain_003_returns_GBP() {
            assertThat(ProviderCurrencyColumnTranslator.toDomain("003"))
                    .as("Wingest code '003' must round-trip back to Currency.GBP")
                    .isEqualTo(Currency.GBP);
        }

        @Test
        @DisplayName("'' (empty string) → Currency.EUR (DDL empty-sentinel after TrimmedStringConverter trims)")
        void toDomain_empty_string_returns_EUR() {
            assertThat(ProviderCurrencyColumnTranslator.toDomain(""))
                    .as("An empty coddiv must collapse to Currency.EUR — DDL DEFAULT '' is the EUR sentinel")
                    .isEqualTo(Currency.EUR);
        }

        @Test
        @DisplayName("'   ' (three spaces) → Currency.EUR (DDL empty-sentinel — same after trim)")
        void toDomain_three_spaces_returns_EUR() {
            assertThat(ProviderCurrencyColumnTranslator.toDomain("   "))
                    .as("Three spaces are the DDL empty-sentinel for EUR; toColumn(EUR) wrote them; toDomain reads them back as EUR")
                    .isEqualTo(Currency.EUR);
        }

        @Test
        @DisplayName("null coddiv → Currency.EUR (defensivo, mismo sintoma que toColumn(null))")
        void toDomain_null_returns_EUR() {
            assertThat(ProviderCurrencyColumnTranslator.toDomain(null))
                    .as("A null coddiv must NOT throw — it falls back to Currency.EUR, mirroring toColumn(null) → '   '")
                    .isEqualTo(Currency.EUR);
        }

        @Test
        @DisplayName("Código Wingest desconocido '999' → InvalidCurrencyException (no es un Currency.fromCode)")
        void toDomain_unknown_code_throws_InvalidCurrencyException() {
            assertThatThrownBy(() -> ProviderCurrencyColumnTranslator.toDomain("999"))
                    .as("An unknown Wingest code must NOT silently default — it raises InvalidCurrencyException")
                    .isInstanceOf(InvalidCurrencyException.class);
        }

        @Test
        @DisplayName("round-trip toColumn(toDomain(x)) is idempotent para los inputs canónicos ('002', '003', '   ')")
        void toDomain_toColumn_roundTrip_is_identity_for_canonical_codes() {
            for (String code : new String[]{"002", "003", "   "}) {
                Currency currency = ProviderCurrencyColumnTranslator.toDomain(code);
                assertThat(ProviderCurrencyColumnTranslator.toColumn(currency))
                        .as("toColumn(toDomain(%s)) must reproduce the canonical Wingest code", "\"" + code + "\"")
                        .isEqualTo(code);
            }
        }

        @Test
        @DisplayName("canonical: toColumn(toDomain(\"\")) colapsa al sentinel '   '")
        void toDomain_empty_collapses_to_EUR_canonical_three_spaces() {
            assertThat(ProviderCurrencyColumnTranslator.toColumn(ProviderCurrencyColumnTranslator.toDomain("")))
                    .as("Empty coddiv is a degenerate EUR input — toColumn normalises to the canonical '   ' sentinel")
                    .isEqualTo("   ");
        }
    }
}