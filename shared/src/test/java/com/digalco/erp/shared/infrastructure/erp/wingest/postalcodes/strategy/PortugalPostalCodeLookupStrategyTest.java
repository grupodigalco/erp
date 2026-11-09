package com.digalco.erp.shared.infrastructure.erp.wingest.postalcodes.strategy;

import com.digalco.erp.shared.application.ports.ErpPostalCodeGateway;
import com.digalco.erp.shared.application.projection.PostalCodeProjection;
import com.digalco.erp.shared.application.usecase.PostalCodeError;
import com.digalco.erp.shared.domain.valueobjects.geography.Country;
import com.digalco.erp.shared.domain.valueobjects.geography.CountryCode;
import com.digalco.erp.shared.result.Result;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("PortugalPostalCodeLookupStrategy: containment + fallback to the first country row")
class PortugalPostalCodeLookupStrategyTest {

    private static final Country PT = new Country(new CountryCode("PT"), "Portugal");
    private static final String POSTAL_CODE = "123-4567";
    private static final PostalCodeProjection PROJECTION =
            new PostalCodeProjection(POSTAL_CODE, "Lisboa", "Lisboa", "Portugal", "PT");

    @Mock
    private ErpPostalCodeGateway gateway;

    @InjectMocks
    private PortugalPostalCodeLookupStrategy strategy;

    @Test
    @DisplayName("containment hit -> Ok(projection); findByCountry NOT invoked")
    void containmentHitReturnsOk() {
        when(gateway.findByCodeContaining(PT, POSTAL_CODE))
                .thenReturn(Optional.of(PROJECTION));

        Result<PostalCodeProjection, PostalCodeError> result = strategy.execute(PT, POSTAL_CODE);

        assertThat(result).isInstanceOf(Result.Ok.class);
        assertThat(((Result.Ok<PostalCodeProjection, PostalCodeError>) result).value())
                .isEqualTo(PROJECTION);

        verify(gateway).findByCodeContaining(PT, POSTAL_CODE);
        verify(gateway, never()).findByCountry(PT);
        verifyNoMoreInteractions(gateway);
    }

    @Test
    @DisplayName("containment empty + country hit -> Ok(projection) — falls back to the first country row (differs from Spain)")
    void containmentEmptyFallsBackToFirstCountryRow() {
        PostalCodeProjection countryHit =
                new PostalCodeProjection("1000-001", "Porto", "Porto", "Portugal", "PT");

        when(gateway.findByCodeContaining(PT, POSTAL_CODE))
                .thenReturn(Optional.empty());
        when(gateway.findByCountry(PT))
                .thenReturn(Optional.of(countryHit));

        Result<PostalCodeProjection, PostalCodeError> result = strategy.execute(PT, POSTAL_CODE);

        assertThat(result).isInstanceOf(Result.Ok.class);
        assertThat(((Result.Ok<PostalCodeProjection, PostalCodeError>) result).value())
                .isEqualTo(countryHit);

        verify(gateway).findByCodeContaining(PT, POSTAL_CODE);
        verify(gateway).findByCountry(PT);
    }

    @Test
    @DisplayName("containment empty + country empty -> Error(NotFound)")
    void bothEmptyReturnsNotFound() {
        when(gateway.findByCodeContaining(PT, POSTAL_CODE))
                .thenReturn(Optional.empty());
        when(gateway.findByCountry(PT))
                .thenReturn(Optional.empty());

        Result<PostalCodeProjection, PostalCodeError> result = strategy.execute(PT, POSTAL_CODE);

        assertThat(result).isInstanceOf(Result.Error.class);
        assertThat(((Result.Error<PostalCodeProjection, PostalCodeError>) result).cause())
                .isInstanceOf(PostalCodeError.NotFound.class);

        verify(gateway).findByCodeContaining(PT, POSTAL_CODE);
        verify(gateway).findByCountry(PT);
    }

    @Test
    @DisplayName("supports(PT) returns true; supports(other countries) returns false")
    void supportsOnlyPortugal() {
        Country pt = new Country(new CountryCode("PT"), "Portugal");
        Country es = new Country(new CountryCode("ES"), "España");
        Country fr = new Country(new CountryCode("FR"), "France");

        assertThat(strategy.supports(pt)).isTrue();
        assertThat(strategy.supports(es)).isFalse();
        assertThat(strategy.supports(fr)).isFalse();
    }

    @Test
    @DisplayName("supports(country without code) returns false instead of throwing")
    void doesNotSupportCountryWithoutCode() {
        Country withoutCode = new Country(null, "Nowhere");

        assertThat(strategy.supports(withoutCode)).isFalse();
    }
}
