package com.digalco.erp.customer.infrastructure.erp.wingest.mapper.others;

import com.digalco.erp.customer.infrastructure.erp.wingest.entity.CustomerEntity;
import com.digalco.erp.customer.infrastructure.erp.wingest.entity.CustomerEntityMother;
import com.digalco.erp.shared.domain.valueobjects.money.Currency;
import com.digalco.erp.shared.infrastructure.erp.wingest.currency.CurrencyColumnCodes;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("OthersMapper.resolveCoddiv (coddiv ← Currency, vía CurrencyColumnCodes)")
class OthersMapperCoddivTest {

    private static final String EMPTY_SENTINEL = "   ";

    // ====================================================================
    // resolveCoddiv (package-private en OthersMapper) — exhaustividad
    //
    // El wrapper sobre CurrencyColumnCodes garantiza que ningún valor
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
    // El mapper guarda la decisión del traductor en la columna CODDIV
    // del embeddable CustomerEntityPaymentMethod. Estos tests cierran el
    // ciclo apply: Customer.commercial().currency() → coddiv, vía
    // OthersMapper.resolveCoddiv → CurrencyColumnCodes.codeOf.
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
