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
@DisplayName("OtherCountryPostalCodeLookupStrategy: containment + fallback to the first country row")
class OtherCountryPostalCodeLookupStrategyTest {

    private static final Country FR = new Country(new CountryCode("FR"), "France");
    private static final String POSTAL_CODE = "75001";
    private static final PostalCodeProjection PROJECTION =
            new PostalCodeProjection(POSTAL_CODE, "Paris", "Île-de-France", "France", "FR");

    @Mock
    private ErpPostalCodeGateway gateway;

    @InjectMocks
    private OtherCountryPostalCodeLookupStrategy strategy;

    @Test
    @DisplayName("containment hit -> Ok(projection); findByCountry NOT invoked")
    void containmentHitReturnsOk() {
        when(gateway.findByCodeContaining(FR, POSTAL_CODE))
                .thenReturn(Optional.of(PROJECTION));

        Result<PostalCodeProjection, PostalCodeError> result = strategy.execute(FR, POSTAL_CODE);

        assertThat(result).isInstanceOf(Result.Ok.class);
        assertThat(((Result.Ok<PostalCodeProjection, PostalCodeError>) result).value())
                .isEqualTo(PROJECTION);

        verify(gateway).findByCodeContaining(FR, POSTAL_CODE);
        verify(gateway, never()).findByCountry(FR);
        verifyNoMoreInteractions(gateway);
    }

    @Test
    @DisplayName("containment empty + country hit -> Ok(projection) — falls back to the first country row")
    void containmentEmptyFallsBackToFirstCountryRow() {
        PostalCodeProjection countryHit =
                new PostalCodeProjection("75002", "Paris", "Île-de-France", "France", "FR");

        when(gateway.findByCodeContaining(FR, POSTAL_CODE))
                .thenReturn(Optional.empty());
        when(gateway.findByCountry(FR))
                .thenReturn(Optional.of(countryHit));

        Result<PostalCodeProjection, PostalCodeError> result = strategy.execute(FR, POSTAL_CODE);

        assertThat(result).isInstanceOf(Result.Ok.class);
        assertThat(((Result.Ok<PostalCodeProjection, PostalCodeError>) result).value())
                .isEqualTo(countryHit);

        verify(gateway).findByCodeContaining(FR, POSTAL_CODE);
        verify(gateway).findByCountry(FR);
    }

    @Test
    @DisplayName("containment empty + country empty -> Error(NotFound)")
    void bothEmptyReturnsNotFound() {
        when(gateway.findByCodeContaining(FR, POSTAL_CODE))
                .thenReturn(Optional.empty());
        when(gateway.findByCountry(FR))
                .thenReturn(Optional.empty());

        Result<PostalCodeProjection, PostalCodeError> result = strategy.execute(FR, POSTAL_CODE);

        assertThat(result).isInstanceOf(Result.Error.class);
        assertThat(((Result.Error<PostalCodeProjection, PostalCodeError>) result).cause())
                .isInstanceOf(PostalCodeError.NotFound.class);

        verify(gateway).findByCodeContaining(FR, POSTAL_CODE);
        verify(gateway).findByCountry(FR);
    }

    @Test
    @DisplayName("supports(other countries) -> true; supports(ES) and supports(PT) -> false (Resto = everything except ES/PT)")
    void supportsEveryCountryExceptSpainAndPortugal() {
        Country fr = new Country(new CountryCode("FR"), "France");
        Country ad = new Country(new CountryCode("AD"), "Andorra");
        Country de = new Country(new CountryCode("DE"), "Deutschland");
        Country es = new Country(new CountryCode("ES"), "España");
        Country pt = new Country(new CountryCode("PT"), "Portugal");

        assertThat(strategy.supports(fr)).isTrue();
        assertThat(strategy.supports(ad)).isTrue();
        assertThat(strategy.supports(de)).isTrue();
        assertThat(strategy.supports(es)).isFalse();
        assertThat(strategy.supports(pt)).isFalse();
    }

    @Test
    @DisplayName("supports(country without code) -> true — a country with no code has no own policy")
    void supportsCountryWithoutCode() {
        Country withoutCode = new Country(null, "Nowhere");

        assertThat(strategy.supports(withoutCode)).isTrue();
    }
}
