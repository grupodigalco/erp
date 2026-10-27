package com.digalco.erp.shared.infrastructure.erp.wingest.currency;

import com.digalco.erp.shared.domain.valueobjects.money.Currency;
import com.digalco.erp.shared.domain.valueobjects.money.InvalidCurrencyException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("CurrencyColumnCodes (Currency ↔ coddiv Wingest code — strict bidirectional inverse)")
class CurrencyColumnCodesTest {

    private static final String EMPTY_SENTINEL = "   ";

    // ====================================================================
    // codeOf — Currency enum → 3-char Wingest code
    //
    // The bridge only knows three currencies:
    //   EUR → '   ' (three spaces, base currency empty-sentinel — matches DDL DEFAULT '')
    //   USD → '002'
    //   GBP → '003'
    // A null currency falls back to the same sentinel as EUR (defensive compat).
    // ====================================================================

    @Nested
    @DisplayName("codeOf: Currency enum → Wingest 3-char code")
    class CodeOf {

        @Test
        @DisplayName("Currency.EUR projects to three spaces (base-currency empty-sentinel — matches DDL DEFAULT '')")
        void currency_EUR_projects_to_three_spaces() {
            assertThat(CurrencyColumnCodes.codeOf(Currency.EUR))
                    .as("EUR must map to the DDL empty-sentinel '   ' (3 spaces)")
                    .isEqualTo(EMPTY_SENTINEL);
        }

        @Test
        @DisplayName("Currency.USD projects to '002'")
        void currency_USD_projects_to_002() {
            assertThat(CurrencyColumnCodes.codeOf(Currency.USD))
                    .as("USD must map to Wingest code '002'")
                    .isEqualTo("002");
        }

        @Test
        @DisplayName("Currency.GBP projects to '003'")
        void currency_GBP_projects_to_003() {
            assertThat(CurrencyColumnCodes.codeOf(Currency.GBP))
                    .as("GBP must map to Wingest code '003'")
                    .isEqualTo("003");
        }

        @Test
        @DisplayName("null currency projects to three spaces (defensive — no NPE, same sentinel as EUR)")
        void currency_null_projects_to_three_spaces() {
            assertThat(CurrencyColumnCodes.codeOf(null))
                    .as("A null Currency must not throw — it falls back to the same empty-sentinel as EUR")
                    .isEqualTo(EMPTY_SENTINEL);
        }

        @Test
        @DisplayName("Each non-null code is exactly 3 chars long (DDL varchar(3) cap)")
        void codeOf_output_is_always_three_chars() {
            assertThat(CurrencyColumnCodes.codeOf(Currency.EUR))
                    .hasSize(3);
            assertThat(CurrencyColumnCodes.codeOf(Currency.USD))
                    .hasSize(3);
            assertThat(CurrencyColumnCodes.codeOf(Currency.GBP))
                    .hasSize(3);
        }
    }

    // ====================================================================
    // currencyOf — strict inverse of codeOf
    //
    // The read path needs to map the code persisted in CODDIV
    // (varchar(3) on the payment method embeddable) back to the Currency enum.
    // It is the strict inverse of codeOf:
    //
    //   '002' → Currency.USD
    //   '003' → Currency.GBP
    //   '   ' (post-trim empty) → Currency.EUR   (DDL empty-sentinel — EUR is never written)
    //   null → Currency.EUR                       (defensive, same symptom as codeOf(null))
    //   unknown → InvalidCurrencyException
    //
    // We do not use Currency.fromCode because the Wingest codes ('002', '003')
    // are NOT the enum names (EUR/USD/GBP).
    // ====================================================================

    @Nested
    @DisplayName("currencyOf: Wingest 3-char code → Currency enum (strict inverse of codeOf)")
    class CurrencyOf {

        @Test
        @DisplayName("'002' → Currency.USD (Wingest code for USD)")
        void currencyOf_002_returns_USD() {
            assertThat(CurrencyColumnCodes.currencyOf("002"))
                    .as("Wingest code '002' must round-trip back to Currency.USD")
                    .isEqualTo(Currency.USD);
        }

        @Test
        @DisplayName("'003' → Currency.GBP (Wingest code for GBP)")
        void currencyOf_003_returns_GBP() {
            assertThat(CurrencyColumnCodes.currencyOf("003"))
                    .as("Wingest code '003' must round-trip back to Currency.GBP")
                    .isEqualTo(Currency.GBP);
        }

        @Test
        @DisplayName("'' (empty string) → Currency.EUR (DDL empty-sentinel after TrimmedStringConverter trims)")
        void currencyOf_empty_string_returns_EUR() {
            assertThat(CurrencyColumnCodes.currencyOf(""))
                    .as("An empty coddiv must collapse to Currency.EUR — DDL DEFAULT '' is the EUR sentinel")
                    .isEqualTo(Currency.EUR);
        }

        @Test
        @DisplayName("'   ' (three spaces) → Currency.EUR (DDL empty-sentinel — same after trim)")
        void currencyOf_three_spaces_returns_EUR() {
            assertThat(CurrencyColumnCodes.currencyOf("   "))
                    .as("Three spaces are the DDL empty-sentinel for EUR; codeOf(EUR) wrote them; currencyOf reads them back as EUR")
                    .isEqualTo(Currency.EUR);
        }

        @Test
        @DisplayName("null coddiv → Currency.EUR (defensive, same symptom as codeOf(null))")
        void currencyOf_null_returns_EUR() {
            assertThat(CurrencyColumnCodes.currencyOf(null))
                    .as("A null coddiv must NOT throw — it falls back to Currency.EUR, mirroring codeOf(null) → '   '")
                    .isEqualTo(Currency.EUR);
        }

        @Test
        @DisplayName("unknown Wingest code '999' → InvalidCurrencyException (not a Currency.fromCode)")
        void currencyOf_unknown_code_throws_InvalidCurrencyException() {
            assertThatThrownBy(() -> CurrencyColumnCodes.currencyOf("999"))
                    .as("An unknown Wingest code must NOT silently default — it raises InvalidCurrencyException (same exception as Currency.fromCode, but the mapping is Wingest-specific)")
                    .isInstanceOf(InvalidCurrencyException.class);
        }

        @Test
        @DisplayName("round-trip codeOf(currencyOf(x)) is idempotent for the canonical inputs ('002', '003', '   ')")
        void currencyOf_codeOf_roundTrip_is_identity_for_canonical_codes() {
            for (String code : new String[]{"002", "003", "   "}) {
                Currency currency = CurrencyColumnCodes.currencyOf(code);
                assertThat(CurrencyColumnCodes.codeOf(currency))
                        .as("codeOf(currencyOf(%s)) must reproduce the canonical Wingest code", "\"" + code + "\"")
                        .isEqualTo(code);
            }
        }

        @Test
        @DisplayName("canonical: codeOf(currencyOf(\"\")) and codeOf(currencyOf(\" \")) collapse to the '   ' sentinel")
        void currencyOf_empty_or_blank_collapses_to_EUR_canonical_three_spaces() {
            assertThat(CurrencyColumnCodes.codeOf(CurrencyColumnCodes.currencyOf("")))
                    .as("Empty coddiv is a degenerate EUR input — codeOf normalises to the canonical '   ' sentinel")
                    .isEqualTo("   ");
            assertThat(CurrencyColumnCodes.codeOf(CurrencyColumnCodes.currencyOf(" ")))
                    .as("Single-space coddiv is a degenerate EUR input — codeOf normalises to the canonical '   ' sentinel")
                    .isEqualTo("   ");
        }
    }

    // ====================================================================
    // Exhaustive coverage — no declared Currency value is left without a code
    // ====================================================================

    @Nested
    @DisplayName("codeOf: covers every declared Currency value")
    class CodeOfCoverage {

        @Test
        @DisplayName("codeOf returns a non-null 3-char code for every declared Currency value")
        void codeOf_covers_every_declared_currency_value() {
            for (Currency c : Currency.values()) {
                String wingestCode = CurrencyColumnCodes.codeOf(c);

                assertThat(wingestCode)
                        .as("codeOf(%s) must return a non-null, 3-char Wingest code", c)
                        .isNotNull()
                        .hasSize(3);
            }
        }
    }
}
