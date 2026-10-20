package com.digalco.erp.shared.application.strategy;

import com.digalco.erp.shared.domain.valueobjects.geography.Country;

import java.util.List;

public class PostalCodeLookupStrategyFactory {

    private final List<PostalCodeLookupStrategy> strategies;

    public PostalCodeLookupStrategyFactory(List<PostalCodeLookupStrategy> strategies) {
        this.strategies = List.copyOf(strategies);
    }

    public PostalCodeLookupStrategy forCountry(Country country) {
        if (strategies.isEmpty()) {
            throw new IllegalStateException(
                    "No postal code lookup strategy is registered for the active ERP adapter");
        }
        return strategies.stream()
                .filter(s -> s.supports(country))
                .findFirst()
                .orElseThrow(() -> new IllegalStateException(
                        "No PostalCodeLookupStrategy supports country " + country.code().value()));
    }
}
