package com.digalco.erp.shared.infrastructure.erp.wingest.postalcodes.strategy;

import com.digalco.erp.shared.domain.valueobjects.geography.CountryCode;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("WingestPostalCodeCountryPolicy: which countries have their own postal-code policy")
class WingestPostalCodeCountryPolicyTest {

    @Test
    @DisplayName("Spain has its own postal-code policy")
    void spain_has_own_policy() {
        assertThat(WingestPostalCodeCountryPolicy.hasOwnPolicy(CountryCode.SPAIN)).isTrue();
    }

    @Test
    @DisplayName("Portugal has its own postal-code policy")
    void portugal_has_own_policy() {
        assertThat(WingestPostalCodeCountryPolicy.hasOwnPolicy(CountryCode.PORTUGAL)).isTrue();
    }

    @Test
    @DisplayName("France has no own policy — it uses the country fallback")
    void france_has_no_own_policy() {
        assertThat(WingestPostalCodeCountryPolicy.hasOwnPolicy(CountryCode.create("FR"))).isFalse();
    }

    @Test
    @DisplayName("Germany has no own policy — it uses the country fallback")
    void germany_has_no_own_policy() {
        assertThat(WingestPostalCodeCountryPolicy.hasOwnPolicy(CountryCode.create("DE"))).isFalse();
    }

    @Test
    @DisplayName("a null country code has no own policy instead of throwing")
    void null_has_no_own_policy() {
        assertThat(WingestPostalCodeCountryPolicy.hasOwnPolicy(null)).isFalse();
    }
}
