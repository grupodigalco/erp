package com.digalco.erp.shared.application.usecase;

import com.digalco.erp.shared.application.ports.ErpPostalCodeGateway;
import com.digalco.erp.shared.domain.valueobjects.geography.Country;
import com.digalco.erp.shared.domain.valueobjects.geography.CountryCode;
import com.digalco.erp.shared.infrastructure.erp.projection.PostalCodeProjection;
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
@DisplayName("LocatePostalCodeUseCaseImpl (single-flow: containment + country fallback)")
class LocatePostalCodeUseCaseImplTest {

    private static final Country ESP = new Country(new CountryCode("ES"), null);
    private static final String POSTAL_15165 = "15165";

    @Mock
    private ErpPostalCodeGateway gateway;

    @InjectMocks
    private LocatePostalCodeUseCaseImpl useCase;

    private PostalCodeProjection givenProjection() {
        return new PostalCodeProjection(POSTAL_15165, "A Coruña", "A Coruña", "España", "ES");
    }

    @Test
    @DisplayName("scenario 1: containment hit -> Ok(projection); country fallback NOT invoked")
    void containmentHitShortCircuits() {
        when(gateway.findByCodeContaining(ESP, POSTAL_15165))
                .thenReturn(Optional.of(givenProjection()));

        Result<PostalCodeProjection, PostalCodeError> result = useCase.locate(ESP, POSTAL_15165);

        assertThat(result).isInstanceOf(Result.Ok.class);
        assertThat(((Result.Ok<PostalCodeProjection, PostalCodeError>) result).value())
                .isEqualTo(givenProjection());

        verify(gateway).findByCodeContaining(ESP, POSTAL_15165);
        verify(gateway, never()).findByCountry(ESP);
        verifyNoMoreInteractions(gateway);
    }

    @Test
    @DisplayName("scenario 2: containment empty + country hit -> Ok(projection) — interim behaviour for ALL countries")
    void countryFallbackWhenContainmentMisses() {
        PostalCodeProjection countryHit = givenProjection();

        when(gateway.findByCodeContaining(ESP, POSTAL_15165))
                .thenReturn(Optional.empty());
        when(gateway.findByCountry(ESP))
                .thenReturn(Optional.of(countryHit));

        Result<PostalCodeProjection, PostalCodeError> result = useCase.locate(ESP, POSTAL_15165);

        assertThat(result).isInstanceOf(Result.Ok.class);
        assertThat(((Result.Ok<PostalCodeProjection, PostalCodeError>) result).value())
                .isEqualTo(countryHit);

        verify(gateway).findByCodeContaining(ESP, POSTAL_15165);
        verify(gateway).findByCountry(ESP);
    }

    @Test
    @DisplayName("scenario 3: containment empty + country empty -> Error(NotFound)")
    void bothStepsEmptyYieldsNotFound() {
        when(gateway.findByCodeContaining(ESP, POSTAL_15165))
                .thenReturn(Optional.empty());
        when(gateway.findByCountry(ESP))
                .thenReturn(Optional.empty());

        Result<PostalCodeProjection, PostalCodeError> result = useCase.locate(ESP, POSTAL_15165);

        assertThat(result).isInstanceOf(Result.Error.class);
        assertThat(((Result.Error<PostalCodeProjection, PostalCodeError>) result).cause())
                .isInstanceOf(PostalCodeError.NotFound.class);

        verify(gateway).findByCodeContaining(ESP, POSTAL_15165);
        verify(gateway).findByCountry(ESP);
    }

    @Test
    @DisplayName("scenario 4: null/blank postal -> Error(Validation); port NEVER invoked")
    void nullOrBlankPostalShortCircuitsToValidation() {
        Result<PostalCodeProjection, PostalCodeError> resultNull = useCase.locate(ESP, null);
        Result<PostalCodeProjection, PostalCodeError> resultBlank = useCase.locate(ESP, "   ");

        assertThat(resultNull).isInstanceOf(Result.Error.class);
        assertThat(((Result.Error<PostalCodeProjection, PostalCodeError>) resultNull).cause())
                .isInstanceOf(PostalCodeError.Validation.class);
        assertThat(resultBlank).isInstanceOf(Result.Error.class);
        assertThat(((Result.Error<PostalCodeProjection, PostalCodeError>) resultBlank).cause())
                .isInstanceOf(PostalCodeError.Validation.class);

        verify(gateway, never()).findByCodeContaining(ESP, null);
        verify(gateway, never()).findByCodeContaining(ESP, "   ");
        verifyNoMoreInteractions(gateway);
    }
}
