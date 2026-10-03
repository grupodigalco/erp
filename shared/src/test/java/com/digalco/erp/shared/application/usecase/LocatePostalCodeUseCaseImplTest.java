package com.digalco.erp.shared.application.usecase;

import com.digalco.erp.shared.application.ports.ErpPostalCodeGateway;
import com.digalco.erp.shared.domain.valueobjects.Country;
import com.digalco.erp.shared.domain.valueobjects.CountryCode;
import com.digalco.erp.shared.infrastructure.external.projection.PostalCodeProjection;
import com.digalco.erp.shared.result.Result;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

/**
 * Unit tests for {@link LocatePostalCodeUseCaseImpl}.
 * <p>
 * Eight scenarios per spec &sect;"Verification anchors" 1&ndash;6 and design &sect;5.2
 * cascade decision tree. Uses Mockito on the {@link ErpPostalCodeGateway}
 * port &mdash; the use case is Spring-free and constructor-injected.
 * <p>
 * Behaviour pinned (T-C9): the cascade now operates on raw {@code String}
 * input (no {@code PostalCode} VO) and the projection is a row-shaped record
 * ({@code PostalCodeProjection}), not a domain value object. The cascade
 * logic and the eight scenarios are unchanged in behaviour.
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("LocatePostalCodeUseCaseImpl cascade orchestrator")
class LocatePostalCodeUseCaseImplTest {

    private static final Country ESP = new Country(new CountryCode("ES"), null);
    private static final String POSTAL_15165 = "15165";
    private static final PostalCodeProjection PROJECTION =
            new PostalCodeProjection(POSTAL_15165, "A Coruña", "A Coruña", "España", "ES");

    @Mock
    private ErpPostalCodeGateway gateway;

    @InjectMocks
    private LocatePostalCodeUseCaseImpl useCase;

    private PostalCodeProjection givenProjection() {
        return new PostalCodeProjection(POSTAL_15165, "A Coruña", "A Coruña", "España", "ES");
    }

    @BeforeEach
    void reset() {
        // Mockito @InjectMocks handles construction; per-test stubs via when().
    }

    @Test
    @DisplayName("scenario 1: exact match resolves and short-circuits the cascade")
    void exactMatchFindsEntry() {
        when(gateway.findByFullCode(ESP, POSTAL_15165))
                .thenReturn(Optional.of(givenProjection()));

        Result<PostalCodeProjection, PostalCodeError> result = useCase.locate(ESP, POSTAL_15165);

        assertThat(result).isInstanceOf(Result.Ok.class);
        assertThat(((Result.Ok<PostalCodeProjection, PostalCodeError>) result).value())
                .isEqualTo(givenProjection());

        verify(gateway, times(1)).findByFullCode(ESP, POSTAL_15165);
        verify(gateway, never()).findByPrefix(ESP, "15");
        verify(gateway, never()).findByCountry(ESP);
        verifyNoMoreInteractions(gateway);
    }

    @Test
    @DisplayName("scenario 2: exact empty, prefix hit — step 2 resolves; step 3 NOT invoked")
    void prefixMatchFindsEntry() {
        PostalCodeProjection prefixHit = givenProjection();

        when(gateway.findByFullCode(ESP, POSTAL_15165))
                .thenReturn(Optional.empty());
        when(gateway.findByPrefix(ESP, "15"))
                .thenReturn(Optional.of(prefixHit));

        Result<PostalCodeProjection, PostalCodeError> result = useCase.locate(ESP, POSTAL_15165);

        assertThat(result).isInstanceOf(Result.Ok.class);
        assertThat(((Result.Ok<PostalCodeProjection, PostalCodeError>) result).value())
                .isEqualTo(prefixHit);

        verify(gateway).findByFullCode(ESP, POSTAL_15165);
        verify(gateway).findByPrefix(ESP, "15");
        verify(gateway, never()).findByCountry(ESP);
    }

    @Test
    @DisplayName("scenario 3: prefix-with-E variant — step 2 invocation uses first-2-chars prefix")
    void prefixWithEVariant() {
        PostalCodeProjection eVariant = new PostalCodeProjection("E15165", "A Coruña", "A Coruña", "España", "ES");

        when(gateway.findByFullCode(ESP, "E15165"))
                .thenReturn(Optional.empty());
        when(gateway.findByPrefix(ESP, "E1"))
                .thenReturn(Optional.of(eVariant));

        Result<PostalCodeProjection, PostalCodeError> result = useCase.locate(ESP, "E15165");

        assertThat(result).isInstanceOf(Result.Ok.class);
        assertThat(((Result.Ok<PostalCodeProjection, PostalCodeError>) result).value())
                .isEqualTo(eVariant);

        // The use case sends the FIRST TWO chars of the postal code as the prefix.
        // The E-letter fallback lives INSIDE the adapter (@Query in C5).
        verify(gateway).findByPrefix(ESP, "E1");
        verify(gateway, never()).findByCountry(ESP);
    }

    @Test
    @DisplayName("scenario 4: exact + prefix empty, country hit — step 3 resolves")
    void countryFallbackFindsEntry() {
        PostalCodeProjection countryHit = givenProjection();

        when(gateway.findByFullCode(ESP, POSTAL_15165))
                .thenReturn(Optional.empty());
        when(gateway.findByPrefix(ESP, "15"))
                .thenReturn(Optional.empty());
        when(gateway.findByCountry(ESP))
                .thenReturn(Optional.of(countryHit));

        Result<PostalCodeProjection, PostalCodeError> result = useCase.locate(ESP, POSTAL_15165);

        assertThat(result).isInstanceOf(Result.Ok.class);
        assertThat(((Result.Ok<PostalCodeProjection, PostalCodeError>) result).value())
                .isEqualTo(countryHit);

        verify(gateway).findByFullCode(ESP, POSTAL_15165);
        verify(gateway).findByPrefix(ESP, "15");
        verify(gateway).findByCountry(ESP);
    }

    @Test
    @DisplayName("scenario 5: all three steps empty → Error(NotFound); port invoked in order")
    void allStepsReturnNotFound() {
        when(gateway.findByFullCode(ESP, POSTAL_15165))
                .thenReturn(Optional.empty());
        when(gateway.findByPrefix(ESP, "15"))
                .thenReturn(Optional.empty());
        when(gateway.findByCountry(ESP))
                .thenReturn(Optional.empty());

        Result<PostalCodeProjection, PostalCodeError> result = useCase.locate(ESP, POSTAL_15165);

        assertThat(result).isInstanceOf(Result.Error.class);
        assertThat(((Result.Error<PostalCodeProjection, PostalCodeError>) result).cause())
                .isInstanceOf(PostalCodeError.NotFound.class);

        verify(gateway).findByFullCode(ESP, POSTAL_15165);
        verify(gateway).findByPrefix(ESP, "15");
        verify(gateway).findByCountry(ESP);
    }

    @Test
    @DisplayName("scenario 6: null postal code short-circuits to Validation; port NEVER invoked")
    void nullPostalCodeShortCircuitsToValidation() {
        Result<PostalCodeProjection, PostalCodeError> result = useCase.locate(ESP, null);

        assertThat(result).isInstanceOf(Result.Error.class);
        assertThat(((Result.Error<PostalCodeProjection, PostalCodeError>) result).cause())
                .isInstanceOf(PostalCodeError.Validation.class);

        verify(gateway, never()).findByFullCode(ESP, null);
        verify(gateway, never()).findByPrefix(ESP, "15");
        verify(gateway, never()).findByCountry(ESP);
        verifyNoMoreInteractions(gateway);
    }

    @Test
    @DisplayName("scenario 7: framework exception on step 1 propagates WITHOUT cascading")
    void technicalErrorOnStep1HaltsCascade() {
        // Post T-C9: the port returns Optional, not Result. Framework failures
        // propagate as unchecked exceptions. The use case does NOT translate.
        when(gateway.findByFullCode(ESP, POSTAL_15165))
                .thenThrow(new org.springframework.dao.DataAccessResourceFailureException("connection refused"));

        org.assertj.core.api.Assertions.assertThatThrownBy(() -> useCase.locate(ESP, POSTAL_15165))
                .isInstanceOf(org.springframework.dao.DataAccessResourceFailureException.class);

        verify(gateway).findByFullCode(ESP, POSTAL_15165);
        verify(gateway, never()).findByPrefix(ESP, "15");
        verify(gateway, never()).findByCountry(ESP);
    }

    @Test
    @DisplayName("scenario 8: framework exception on step 2 propagates WITHOUT reaching step 3")
    void technicalErrorOnStep2HaltsCascade() {
        when(gateway.findByFullCode(ESP, POSTAL_15165))
                .thenReturn(Optional.empty());
        when(gateway.findByPrefix(ESP, "15"))
                .thenThrow(new org.springframework.dao.DataAccessResourceFailureException("connection refused"));

        org.assertj.core.api.Assertions.assertThatThrownBy(() -> useCase.locate(ESP, POSTAL_15165))
                .isInstanceOf(org.springframework.dao.DataAccessResourceFailureException.class);

        verify(gateway).findByFullCode(ESP, POSTAL_15165);
        verify(gateway).findByPrefix(ESP, "15");
        verify(gateway, never()).findByCountry(ESP);
    }
}
