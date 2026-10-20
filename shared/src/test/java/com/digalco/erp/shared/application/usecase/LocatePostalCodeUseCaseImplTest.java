package com.digalco.erp.shared.application.usecase;

import com.digalco.erp.shared.application.strategy.PostalCodeLookupStrategy;
import com.digalco.erp.shared.application.strategy.PostalCodeLookupStrategyFactory;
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

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("LocatePostalCodeUseCaseImpl (delegates to the country strategy)")
class LocatePostalCodeUseCaseImplTest {

    private static final Country ES = new Country(new CountryCode("ES"), "España");
    private static final String POSTAL_CODE = "15165";
    private static final PostalCodeProjection PROJECTION =
            new PostalCodeProjection(POSTAL_CODE, "A Coruña", "A Coruña", "España", "ES");

    @Mock
    private PostalCodeLookupStrategyFactory factory;

    @Mock
    private PostalCodeLookupStrategy strategy;

    @InjectMocks
    private LocatePostalCodeUseCaseImpl useCase;

    @Test
    @DisplayName("delegates to the country strategy and propagates its Ok")
    void locateDelegatesToCountryStrategy() {
        when(factory.forCountry(ES)).thenReturn(strategy);
        when(strategy.execute(ES, POSTAL_CODE))
                .thenReturn(new Result.Ok<PostalCodeProjection, PostalCodeError>(PROJECTION));

        Result<PostalCodeProjection, PostalCodeError> result = useCase.locate(ES, POSTAL_CODE);

        assertThat(result).isInstanceOf(Result.Ok.class);
        assertThat(((Result.Ok<PostalCodeProjection, PostalCodeError>) result).value())
                .isEqualTo(PROJECTION);

        verify(factory).forCountry(ES);
        verify(strategy).execute(ES, POSTAL_CODE);
        verifyNoMoreInteractions(factory, strategy);
    }

    @Test
    @DisplayName("propagates the strategy Error without translating it")
    void locatePropagatesStrategyError() {
        when(factory.forCountry(ES)).thenReturn(strategy);
        when(strategy.execute(ES, POSTAL_CODE))
                .thenReturn(new Result.Error<PostalCodeProjection, PostalCodeError>(
                        new PostalCodeError.NotFound()));

        Result<PostalCodeProjection, PostalCodeError> result = useCase.locate(ES, POSTAL_CODE);

        assertThat(result).isInstanceOf(Result.Error.class);
        assertThat(((Result.Error<PostalCodeProjection, PostalCodeError>) result).cause())
                .isInstanceOf(PostalCodeError.NotFound.class);

        verify(factory).forCountry(ES);
        verify(strategy).execute(ES, POSTAL_CODE);
    }
}
