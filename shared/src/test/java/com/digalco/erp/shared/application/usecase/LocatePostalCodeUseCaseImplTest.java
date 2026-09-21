package com.digalco.erp.shared.application.usecase;

import com.digalco.erp.shared.application.ports.PostalCodeRepository;
import com.digalco.erp.shared.domain.valueobjects.Country;
import com.digalco.erp.shared.domain.valueobjects.PostalCodeEntry;
import com.digalco.erp.shared.domain.valueobjects.PostalCode;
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
 * cascade decision tree. Uses Mockito on the {@link PostalCodeRepository}
 * port &mdash; the use case is Spring-free and constructor-injected.
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("LocatePostalCodeUseCaseImpl cascade orchestrator")
class LocatePostalCodeUseCaseImplTest {

    private static final Country ESP = new Country("ESP");
    private static final PostalCode POSTAL_15165 = new PostalCode("15165");
    private static final PostalCodeEntry ENTRY = new PostalCodeEntry(POSTAL_15165, "A Coruña", "A Coruña", ESP);

    @Mock
    private PostalCodeRepository repo;

    @InjectMocks
    private LocatePostalCodeUseCaseImpl useCase;

    private PostalCodeEntry givenRow() {
        return new PostalCodeEntry(POSTAL_15165, "A Coruña", "A Coruña", ESP);
    }

    @BeforeEach
    void reset() {
        // Mockito @InjectMocks handles construction; per-test stubs via when().
    }

    @Test
    @DisplayName("scenario 1: exact match resolves and short-circuits the cascade")
    void exactMatchFindsEntry() {
        when(repo.findByFullCode(ESP, POSTAL_15165))
                .thenReturn(new Result.Ok<>(Optional.of(givenRow())));

        Result<PostalCodeEntry, PostalCodeError> result = useCase.execute(ESP, POSTAL_15165);

        assertThat(result).isInstanceOf(Result.Ok.class);
        assertThat(((Result.Ok<PostalCodeEntry, PostalCodeError>) result).value()).isEqualTo(givenRow());

        verify(repo, times(1)).findByFullCode(ESP, POSTAL_15165);
        verify(repo, never()).findByPrefix(ESP, "15");
        verify(repo, never()).findByCountry(ESP);
        verifyNoMoreInteractions(repo);
    }

    @Test
    @DisplayName("scenario 2: exact empty, prefix hit — step 2 resolves; step 3 NOT invoked")
    void prefixMatchFindsEntry() {
        PostalCodeEntry prefixHit = new PostalCodeEntry(POSTAL_15165, "A Coruña", "A Coruña", ESP);

        when(repo.findByFullCode(ESP, POSTAL_15165))
                .thenReturn(new Result.Ok<>(Optional.empty()));
        when(repo.findByPrefix(ESP, "15"))
                .thenReturn(new Result.Ok<>(Optional.of(prefixHit)));

        Result<PostalCodeEntry, PostalCodeError> result = useCase.execute(ESP, POSTAL_15165);

        assertThat(result).isInstanceOf(Result.Ok.class);
        assertThat(((Result.Ok<PostalCodeEntry, PostalCodeError>) result).value()).isEqualTo(prefixHit);

        verify(repo).findByFullCode(ESP, POSTAL_15165);
        verify(repo).findByPrefix(ESP, "15");
        verify(repo, never()).findByCountry(ESP);
    }

    @Test
    @DisplayName("scenario 3: prefix-with-E variant — step 2 invocation uses first-2-chars prefix")
    void prefixWithEVariant() {
        PostalCode postalE = new PostalCode("E15165");
        PostalCodeEntry eVariant = new PostalCodeEntry(postalE, "A Coruña", "A Coruña", ESP);

        when(repo.findByFullCode(ESP, new PostalCode("E15165")))
                .thenReturn(new Result.Ok<>(Optional.empty()));
        when(repo.findByPrefix(ESP, "E1"))
                .thenReturn(new Result.Ok<>(Optional.of(eVariant)));

        Result<PostalCodeEntry, PostalCodeError> result = useCase.execute(ESP, new PostalCode("E15165"));

        assertThat(result).isInstanceOf(Result.Ok.class);
        assertThat(((Result.Ok<PostalCodeEntry, PostalCodeError>) result).value()).isEqualTo(eVariant);

        // The use case sends the FIRST TWO chars of the postal code as the prefix.
        // The E-letter fallback lives INSIDE the adapter (@Query in C5).
        verify(repo).findByPrefix(ESP, "E1");
        verify(repo, never()).findByCountry(ESP);
    }

    @Test
    @DisplayName("scenario 4: exact + prefix empty, country hit — step 3 resolves")
    void countryFallbackFindsEntry() {
        PostalCodeEntry countryHit = new PostalCodeEntry(POSTAL_15165, "A Coruña", "A Coruña", ESP);

        when(repo.findByFullCode(ESP, POSTAL_15165))
                .thenReturn(new Result.Ok<>(Optional.empty()));
        when(repo.findByPrefix(ESP, "15"))
                .thenReturn(new Result.Ok<>(Optional.empty()));
        when(repo.findByCountry(ESP))
                .thenReturn(new Result.Ok<>(Optional.of(countryHit)));

        Result<PostalCodeEntry, PostalCodeError> result = useCase.execute(ESP, POSTAL_15165);

        assertThat(result).isInstanceOf(Result.Ok.class);
        assertThat(((Result.Ok<PostalCodeEntry, PostalCodeError>) result).value()).isEqualTo(countryHit);

        verify(repo).findByFullCode(ESP, POSTAL_15165);
        verify(repo).findByPrefix(ESP, "15");
        verify(repo).findByCountry(ESP);
    }

    @Test
    @DisplayName("scenario 5: all three steps empty → Error(NotFound); port invoked in order")
    void allStepsReturnNotFound() {
        when(repo.findByFullCode(ESP, POSTAL_15165))
                .thenReturn(new Result.Ok<>(Optional.empty()));
        when(repo.findByPrefix(ESP, "15"))
                .thenReturn(new Result.Ok<>(Optional.empty()));
        when(repo.findByCountry(ESP))
                .thenReturn(new Result.Ok<>(Optional.empty()));

        Result<PostalCodeEntry, PostalCodeError> result = useCase.execute(ESP, POSTAL_15165);

        assertThat(result).isInstanceOf(Result.Error.class);
        assertThat(((Result.Error<PostalCodeEntry, PostalCodeError>) result).cause())
                .isInstanceOf(PostalCodeError.NotFound.class);

        verify(repo).findByFullCode(ESP, POSTAL_15165);
        verify(repo).findByPrefix(ESP, "15");
        verify(repo).findByCountry(ESP);
    }

    @Test
    @DisplayName("scenario 6: null postal code short-circuits to Validation; port NEVER invoked")
    void nullPostalCodeShortCircuitsToValidation() {
        Result<PostalCodeEntry, PostalCodeError> result = useCase.execute(ESP, null);

        assertThat(result).isInstanceOf(Result.Error.class);
        assertThat(((Result.Error<PostalCodeEntry, PostalCodeError>) result).cause())
                .isInstanceOf(PostalCodeError.Validation.class);

        verify(repo, never()).findByFullCode(ESP, null);
        verify(repo, never()).findByPrefix(ESP, "15");
        verify(repo, never()).findByCountry(ESP);
        verifyNoMoreInteractions(repo);
    }

    @Test
    @DisplayName("scenario 7: Technical on step 1 propagates WITHOUT cascading")
    void technicalErrorOnStep1HaltsCascade() {
        PostalCodeError.Technical te = new PostalCodeError.Technical("JDBC failure");
        when(repo.findByFullCode(ESP, POSTAL_15165))
                .thenReturn(new Result.Error<>(te));

        Result<PostalCodeEntry, PostalCodeError> result = useCase.execute(ESP, POSTAL_15165);

        assertThat(result).isInstanceOf(Result.Error.class);
        assertThat(((Result.Error<PostalCodeEntry, PostalCodeError>) result).cause())
                .isSameAs(te);

        verify(repo).findByFullCode(ESP, POSTAL_15165);
        verify(repo, never()).findByPrefix(ESP, "15");
        verify(repo, never()).findByCountry(ESP);
    }

    @Test
    @DisplayName("scenario 8: Technical on step 2 propagates WITHOUT reaching step 3")
    void technicalErrorOnStep2HaltsCascade() {
        PostalCodeError.Technical te = new PostalCodeError.Technical("JDBC failure");
        when(repo.findByFullCode(ESP, POSTAL_15165))
                .thenReturn(new Result.Ok<>(Optional.empty()));
        when(repo.findByPrefix(ESP, "15"))
                .thenReturn(new Result.Error<>(te));

        Result<PostalCodeEntry, PostalCodeError> result = useCase.execute(ESP, POSTAL_15165);

        assertThat(result).isInstanceOf(Result.Error.class);
        assertThat(((Result.Error<PostalCodeEntry, PostalCodeError>) result).cause())
                .isSameAs(te);

        verify(repo).findByFullCode(ESP, POSTAL_15165);
        verify(repo).findByPrefix(ESP, "15");
        verify(repo, never()).findByCountry(ESP);
    }
}
