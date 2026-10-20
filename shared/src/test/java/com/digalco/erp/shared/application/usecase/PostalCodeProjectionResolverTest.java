package com.digalco.erp.shared.application.usecase;

import com.digalco.erp.shared.domain.valueobjects.geography.Country;
import com.digalco.erp.shared.domain.valueobjects.geography.CountryCode;
import com.digalco.erp.shared.infrastructure.erp.projection.PostalCodeProjection;
import com.digalco.erp.shared.result.Result;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@DisplayName("PostalCodeProjectionResolver (read path: locate the projection or get nothing)")
class PostalCodeProjectionResolverTest {

    private static final PostalCodeProjection PROJECTION =
            new PostalCodeProjection("15010", "A Coruña", "A Coruña", "España", "ES");

    @Test
    @DisplayName("A null postal code resolves to nothing without asking the use case")
    void nullPostalCode_resolvesToNothing_withoutQuerying() {
        LocatePostalCodeUseCase useCase = mock(LocatePostalCodeUseCase.class);
        PostalCodeProjectionResolver resolver = new PostalCodeProjectionResolver(useCase);

        Optional<PostalCodeProjection> result = resolver.resolve(null, CountryCode.SPAIN);

        assertThat(result).isEmpty();
        verifyNoInteractions(useCase);
    }

    @Test
    @DisplayName("A blank postal code resolves to nothing without asking the use case")
    void blankPostalCode_resolvesToNothing_withoutQuerying() {
        LocatePostalCodeUseCase useCase = mock(LocatePostalCodeUseCase.class);
        PostalCodeProjectionResolver resolver = new PostalCodeProjectionResolver(useCase);

        Optional<PostalCodeProjection> result = resolver.resolve("   ", CountryCode.SPAIN);

        assertThat(result).isEmpty();
        verifyNoInteractions(useCase);
    }

    @Test
    @DisplayName("A located projection is returned as-is")
    void locatedProjection_isReturned() {
        LocatePostalCodeUseCase useCase = mock(LocatePostalCodeUseCase.class);
        when(useCase.locate(any(), anyString())).thenReturn(new Result.Ok<>(PROJECTION));
        PostalCodeProjectionResolver resolver = new PostalCodeProjectionResolver(useCase);

        Optional<PostalCodeProjection> result = resolver.resolve("15010", CountryCode.SPAIN);

        assertThat(result).contains(PROJECTION);
    }

    @Test
    @DisplayName("A failed lookup resolves to nothing — the read path never fails on stale reference data")
    void failedLookup_resolvesToNothing() {
        LocatePostalCodeUseCase useCase = mock(LocatePostalCodeUseCase.class);
        when(useCase.locate(any(), anyString()))
                .thenReturn(new Result.Error<>(new PostalCodeError.NotFound()));
        PostalCodeProjectionResolver resolver = new PostalCodeProjectionResolver(useCase);

        Optional<PostalCodeProjection> result = resolver.resolve("15010", CountryCode.SPAIN);

        assertThat(result).isEmpty();
    }

    @Test
    @DisplayName("The lookup is scoped by the given country code and the given postal code")
    void lookup_isScopedByCountryCodeAndPostalCode() {
        LocatePostalCodeUseCase useCase = mock(LocatePostalCodeUseCase.class);
        when(useCase.locate(any(), anyString())).thenReturn(new Result.Ok<>(PROJECTION));
        PostalCodeProjectionResolver resolver = new PostalCodeProjectionResolver(useCase);

        resolver.resolve("15010", new CountryCode("PT"));

        ArgumentCaptor<Country> country = ArgumentCaptor.forClass(Country.class);
        verify(useCase).locate(country.capture(), eq("15010"));
        assertThat(country.getValue().code().value()).isEqualTo("PT");
        assertThat(country.getValue().name())
                .as("The read path has no country name — only the alpha-2 code")
                .isNull();
    }
}
