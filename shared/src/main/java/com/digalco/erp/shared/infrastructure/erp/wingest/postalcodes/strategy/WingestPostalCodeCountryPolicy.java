package com.digalco.erp.shared.infrastructure.erp.wingest.postalcodes.strategy;

import com.digalco.erp.shared.domain.valueobjects.geography.CountryCode;

import java.util.Set;

public final class WingestPostalCodeCountryPolicy {

    private static final Set<CountryCode> COUNTRIES_WITH_OWN_POLICY =
            Set.of(CountryCode.SPAIN, CountryCode.PORTUGAL);

    private WingestPostalCodeCountryPolicy() {
    }

    // Means "this country has its own postal-code policy", i.e. its own dedicated
    // strategy class (ES and PT today). It does NOT mean "this country lacks a fallback":
    // whether a country falls back to its country row stays in each strategy's fallback.
    public static boolean hasOwnPolicy(CountryCode countryCode) {
        return countryCode != null && COUNTRIES_WITH_OWN_POLICY.contains(countryCode);
    }
}
