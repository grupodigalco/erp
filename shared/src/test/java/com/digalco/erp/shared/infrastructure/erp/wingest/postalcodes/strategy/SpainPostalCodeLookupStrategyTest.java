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
@DisplayName("SpainPostalCodeLookupStrategy: containment + NotFound without country fallback")
class SpainPostalCodeLookupStrategyTest {

    private static final Country ES = new Country(new CountryCode("ES"), "España");
    private static final String POSTAL_CODE = "15165";
    private static final PostalCodeProjection PROJECTION =
            new PostalCodeProjection(POSTAL_CODE, "A Coruña", "A Coruña", "España", "ES");

    @Mock
    private ErpPostalCodeGateway gateway;

    @InjectMocks
    private SpainPostalCodeLookupStrategy strategy;

    @Test
    @DisplayName("containment hit -> Ok(projection); findByCountry NOT invoked")
    void containmentHitReturnsOk() {
        when(gateway.findByCodeContaining(ES, POSTAL_CODE))
                .thenReturn(Optional.of(PROJECTION));

        Result<PostalCodeProjection, PostalCodeError> result = strategy.execute(ES, POSTAL_CODE);

        assertThat(result).isInstanceOf(Result.Ok.class);
        assertThat(((Result.Ok<PostalCodeProjection, PostalCodeError>) result).value())
                .isEqualTo(PROJECTION);

        verify(gateway).findByCodeContaining(ES, POSTAL_CODE);
        verify(gateway, never()).findByCountry(ES);
        verifyNoMoreInteractions(gateway);
    }

    @Test
    @DisplayName("containment empty -> Error(NotFound); findByCountry NOT invoked (Spain strict, no country fallback)")
    void containmentEmptyReturnsNotFoundNoCountryFallback() {
        when(gateway.findByCodeContaining(ES, POSTAL_CODE))
                .thenReturn(Optional.empty());

        Result<PostalCodeProjection, PostalCodeError> result = strategy.execute(ES, POSTAL_CODE);

        assertThat(result).isInstanceOf(Result.Error.class);
        assertThat(((Result.Error<PostalCodeProjection, PostalCodeError>) result).cause())
                .isInstanceOf(PostalCodeError.NotFound.class);

        verify(gateway).findByCodeContaining(ES, POSTAL_CODE);
        verify(gateway, never()).findByCountry(ES);
        verifyNoMoreInteractions(gateway);
    }

    @Test
    @DisplayName("supports(ES) returns true; supports(other countries) returns false")
    void supportsOnlySpain() {
        Country es = new Country(new CountryCode("ES"), "España");
        Country pt = new Country(new CountryCode("PT"), "Portugal");
        Country fr = new Country(new CountryCode("FR"), "France");
        Country ad = new Country(new CountryCode("AD"), "Andorra");

        assertThat(strategy.supports(es)).isTrue();
        assertThat(strategy.supports(pt)).isFalse();
        assertThat(strategy.supports(fr)).isFalse();
        assertThat(strategy.supports(ad)).isFalse();
    }

    @Test
    @DisplayName("supports(country without code) returns false instead of throwing")
    void doesNotSupportCountryWithoutCode() {
        Country withoutCode = new Country(null, "Nowhere");

        assertThat(strategy.supports(withoutCode)).isFalse();
    }
}
