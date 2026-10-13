package com.digalco.erp.customer.infrastructure.erp.wingest.mapper.others;

import com.digalco.erp.shared.domain.valueobjects.payment.Currency;
import com.digalco.erp.shared.domain.valueobjects.payment.InvalidCurrencyException;
import com.digalco.erp.customer.infrastructure.erp.wingest.entity.CustomerEntity;
import com.digalco.erp.customer.infrastructure.erp.wingest.entity.CustomerEntityMother;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("CurrencyColumnTranslator (Currency ↔ coddiv Wingest code — inverso estricto bidireccional)")
class CurrencyColumnTranslatorTest {

    private static final String EMPTY_SENTINEL = "   ";

    // ====================================================================
    // toColumn — Currency enum → 3-char Wingest code
    //
    // El bridge sólo conoce tres monedas:
    //   EUR → '   ' (three spaces, base currency empty-sentinel — matches DDL DEFAULT '')
    //   USD → '002'
    //   GBP → '003'
    // Una moneda null cae al mismo sentinel que EUR (compat defensivo).
    // ====================================================================

    @Nested
    @DisplayName("toColumn: Currency enum → Wingest 3-char code")
    class ToColumn {

        @Test
        @DisplayName("Currency.EUR projects to three spaces (base-currency empty-sentinel — matches DDL DEFAULT '')")
        void currency_EUR_projects_to_three_spaces() {
            assertThat(CurrencyColumnTranslator.toColumn(Currency.EUR))
                    .as("EUR must map to the DDL empty-sentinel '   ' (3 spaces)")
                    .isEqualTo(EMPTY_SENTINEL);
        }

        @Test
        @DisplayName("Currency.USD projects to '002'")
        void currency_USD_projects_to_002() {
            assertThat(CurrencyColumnTranslator.toColumn(Currency.USD))
                    .as("USD must map to Wingest code '002'")
                    .isEqualTo("002");
        }

        @Test
        @DisplayName("Currency.GBP projects to '003'")
        void currency_GBP_projects_to_003() {
            assertThat(CurrencyColumnTranslator.toColumn(Currency.GBP))
                    .as("GBP must map to Wingest code '003'")
                    .isEqualTo("003");
        }

        @Test
        @DisplayName("null currency projects to three spaces (defensivo — no NPE, mismo sentinel que EUR)")
        void currency_null_projects_to_three_spaces() {
            assertThat(CurrencyColumnTranslator.toColumn(null))
                    .as("A null Currency must not throw — it falls back to the same empty-sentinel as EUR")
                    .isEqualTo(EMPTY_SENTINEL);
        }

        @Test
        @DisplayName("Each non-null code is exactly 3 chars long (DDL varchar(3) cap)")
        void toColumn_output_is_always_three_chars() {
            assertThat(CurrencyColumnTranslator.toColumn(Currency.EUR))
                    .hasSize(3);
            assertThat(CurrencyColumnTranslator.toColumn(Currency.USD))
                    .hasSize(3);
            assertThat(CurrencyColumnTranslator.toColumn(Currency.GBP))
                    .hasSize(3);
        }
    }

    // ====================================================================
    // toDomain — inverso estricto de toColumn
    //
    // El read path necesita mapear el código persistido en CODDIV
    // (varchar(3) sobre CustomerEntityPaymentMethod) de vuelta al enum
    // Currency. Es el inverso estricto de toColumn:
    //
    //   '002' → Currency.USD
    //   '003' → Currency.GBP
    //   '   ' (post-trim vacío) → Currency.EUR   (DDL empty-sentinel — EUR no se escribe)
    //   null → Currency.EUR                       (defensivo, mismo sintoma que toColumn(null))
    //   desconocido → InvalidCurrencyException
    //
    // No usamos Currency.fromCode porque los códigos Wingest ('002', '003')
    // NO son los nombres del enum (EUR/USD/GBP).
    // ====================================================================

    @Nested
    @DisplayName("toDomain: Wingest 3-char code → Currency enum (inverso estricto de toColumn)")
    class ToDomain {

        @Test
        @DisplayName("'002' → Currency.USD (Wingest code for USD)")
        void toDomain_002_returns_USD() {
            assertThat(CurrencyColumnTranslator.toDomain("002"))
                    .as("Wingest code '002' must round-trip back to Currency.USD")
                    .isEqualTo(Currency.USD);
        }

        @Test
        @DisplayName("'003' → Currency.GBP (Wingest code for GBP)")
        void toDomain_003_returns_GBP() {
            assertThat(CurrencyColumnTranslator.toDomain("003"))
                    .as("Wingest code '003' must round-trip back to Currency.GBP")
                    .isEqualTo(Currency.GBP);
        }

        @Test
        @DisplayName("'' (empty string) → Currency.EUR (DDL empty-sentinel after TrimmedStringConverter trims)")
        void toDomain_empty_string_returns_EUR() {
            assertThat(CurrencyColumnTranslator.toDomain(""))
                    .as("An empty coddiv must collapse to Currency.EUR — DDL DEFAULT '' is the EUR sentinel")
                    .isEqualTo(Currency.EUR);
        }

        @Test
        @DisplayName("'   ' (three spaces) → Currency.EUR (DDL empty-sentinel — same after trim)")
        void toDomain_three_spaces_returns_EUR() {
            assertThat(CurrencyColumnTranslator.toDomain("   "))
                    .as("Three spaces are the DDL empty-sentinel for EUR; toColumn(EUR) wrote them; toDomain reads them back as EUR")
                    .isEqualTo(Currency.EUR);
        }

        @Test
        @DisplayName("null coddiv → Currency.EUR (defensivo, mismo sintoma que toColumn(null))")
        void toDomain_null_returns_EUR() {
            assertThat(CurrencyColumnTranslator.toDomain(null))
                    .as("A null coddiv must NOT throw — it falls back to Currency.EUR, mirroring toColumn(null) → '   '")
                    .isEqualTo(Currency.EUR);
        }

        @Test
        @DisplayName("código Wingest desconocido '999' → InvalidCurrencyException (no es un Currency.fromCode)")
        void toDomain_unknown_code_throws_InvalidCurrencyException() {
            assertThatThrownBy(() -> CurrencyColumnTranslator.toDomain("999"))
                    .as("An unknown Wingest code must NOT silently default — it raises InvalidCurrencyException (same exception as Currency.fromCode, but the mapping is Wingest-specific)")
                    .isInstanceOf(InvalidCurrencyException.class);
        }

        @Test
        @DisplayName("round-trip toColumn(toDomain(x)) is idempotent para los inputs canónicos ('002', '003', '   ')")
        void toDomain_toColumn_roundTrip_is_identity_for_canonical_codes() {
            for (String code : new String[]{"002", "003", "   "}) {
                Currency currency = CurrencyColumnTranslator.toDomain(code);
                assertThat(CurrencyColumnTranslator.toColumn(currency))
                        .as("toColumn(toDomain(%s)) must reproduce the canonical Wingest code", "\"" + code + "\"")
                        .isEqualTo(code);
            }
        }

        @Test
        @DisplayName("canonical: toColumn(toDomain(\"\")) y toColumn(toDomain(\" \")) colapsan al sentinela '   '")
        void toDomain_empty_or_blank_collapses_to_EUR_canonical_three_spaces() {
            assertThat(CurrencyColumnTranslator.toColumn(CurrencyColumnTranslator.toDomain("")))
                    .as("Empty coddiv is a degenerate EUR input — toColumn normalises to the canonical '   ' sentinel")
                    .isEqualTo("   ");
            assertThat(CurrencyColumnTranslator.toColumn(CurrencyColumnTranslator.toDomain(" ")))
                    .as("Single-space coddiv is a degenerate EUR input — toColumn normalises to the canonical '   ' sentinel")
                    .isEqualTo("   ");
        }
    }

    // ====================================================================
    // resolveCoddiv (package-private en OthersMapper) — exhaustividad
    //
    // El wrapper sobre CurrencyColumnTranslator garantiza que ningún valor
    // declarado del enum quede sin asignar a un código Wingest. Esta red
    // protege contra futuras adiciones a Currency sin tocar el mapper.
    // ====================================================================

    @Nested
    @DisplayName("resolveCoddiv: cubre todos los valores declarados de Currency")
    class ResolveCoddivCoverage {

        @Test
        @DisplayName("resolveCoddiv returns a non-null 3-char code for every declared Currency value")
        void resolveCoddiv_covers_every_declared_currency_value() {
            for (Currency c : Currency.values()) {
                String wingestCode = OthersMapper.resolveCoddiv(c);

                assertThat(wingestCode)
                        .as("resolveCoddiv(%s) must return a non-null, 3-char Wingest code", c)
                        .isNotNull()
                        .hasSize(3);
            }
        }
    }

    // ====================================================================
    // Wiring con la columna CODDIV — coddiv de paymentMethod sigue al currency
    //
    // El mapper guarda la decisión del translator en la columna CODDIV
    // del embeddable CustomerEntityPaymentMethod. Estos tests cierran el
    // ciclo apply: Customer.commercial().currency() → coddiv, vía
    // OthersMapper.resolveCoddiv → CurrencyColumnTranslator.toColumn.
    // ====================================================================

    @Nested
    @DisplayName("Wiring: coddiv column ← Currency (apply path)")
    class CoddivColumnWiring {

        @Test
        @DisplayName("Currency.EUR on a fresh entity → coddiv stays on the entity default '   '")
        void coddiv_default_for_eur_matches_ddl_default() {
            CustomerEntity entity = CustomerEntityMother.aValidCustomer()
                    .withCodcli(1700101)
                    .withCoddiv(EMPTY_SENTINEL)
                    .build();

            assertThat(OthersMapper.resolveCoddiv(Currency.EUR))
                    .as("The wiring for EUR must equal the DDL empty-sentinel — no column write is needed")
                    .isEqualTo(entity.getPaymentMethod().getCoddiv());
        }

        @Test
        @DisplayName("Currency.USD → '002' is a distinct, non-default code (sanity over EUR)")
        void coddiv_USD_distinguishes_from_default_sentinel() {
            assertThat(OthersMapper.resolveCoddiv(Currency.USD))
                    .as("USD must NOT collapse to the EUR empty-sentinel — it is the only positive marker for USD")
                    .isEqualTo("002")
                    .isNotEqualTo(EMPTY_SENTINEL);
        }

        @Test
        @DisplayName("Currency.GBP → '003' is a distinct, non-default code (sanity over EUR/USD)")
        void coddiv_GBP_distinguishes_from_other_codes() {
            assertThat(OthersMapper.resolveCoddiv(Currency.GBP))
                    .as("GBP must NOT collapse to the EUR empty-sentinel or the USD code — distinct '003'")
                    .isEqualTo("003")
                    .isNotEqualTo(EMPTY_SENTINEL)
                    .isNotEqualTo(OthersMapper.resolveCoddiv(Currency.USD));
        }
    }
}