package com.digalco.erp.shared.infrastructure.external.wingest.repository;

import com.digalco.erp.shared.application.ports.PostalCodeRepository;
import com.digalco.erp.shared.application.usecase.PostalCodeError;
import com.digalco.erp.shared.domain.valueobjects.Country;
import com.digalco.erp.shared.domain.valueobjects.PostalCodeEntry;
import com.digalco.erp.shared.domain.valueobjects.PostalCode;
import com.digalco.erp.shared.infrastructure.external.wingest.entity.PostalCodesEntityMother;
import com.digalco.erp.shared.result.Result;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataAccessResourceFailureException;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

/**
 * Unit tests for {@link WingestPostalCodeAdapter}.
 * <p>
 * Seven scenarios per design &sect;7.3. Uses Mockito on the
 * {@link PostalCodesJpaRepository} Spring Data interface &mdash; the adapter is
 * tested in isolation from JPA. The
 * {@code adapterNeverComposesSql} reflection test pins the SQLpyme-readiness
 * invariant: the {@code @Query} JPQL lives in {@link PostalCodesJpaRepository},
 * never in the adapter.
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("WingestPostalCodeAdapter (port impl)")
class WingestPostalCodeAdapterTest {

    private static final Country ESP = new Country("ESP");
    private static final PostalCode POSTAL_15165 = new PostalCode("15165");

    @Mock
    private PostalCodesJpaRepository springData;

    @InjectMocks
    private WingestPostalCodeAdapter adapter;

    @Test
    @DisplayName("scenario 1: findByFullCode delegates to Spring Data and maps to domain")
    void findByFullCodeDelegatesAndMapsToDomain() {
        var entity = PostalCodesEntityMother.aValidPostalCodeEntry()
                .withCodpos("15165").withCodpais("ESP").withPob("A Coruña").withProv("A Coruña")
                .build();
        when(springData.findByCodpaisAndCodpos("ESP", "15165"))
                .thenReturn(Optional.of(entity));

        Result<Optional<PostalCodeEntry>, PostalCodeError> result =
                adapter.findByFullCode(ESP, POSTAL_15165);

        assertThat(result).isInstanceOf(Result.Ok.class);
        Optional<PostalCodeEntry> opt = ((Result.Ok<Optional<PostalCodeEntry>, PostalCodeError>) result).value();
        assertThat(opt).isPresent();
        assertThat(opt.get().postalCode().value()).isEqualTo("15165");
        assertThat(opt.get().city()).isEqualTo("A Coruña");
        assertThat(opt.get().country().code()).isEqualTo("ESP");
    }

    @Test
    @DisplayName("scenario 2: findByFullCode returns Ok(empty) when Spring Data returns empty")
    void findByFullCodeReturnsOkEmptyWhenRepoReturnsEmpty() {
        when(springData.findByCodpaisAndCodpos("ESP", "15165")).thenReturn(Optional.empty());

        Result<Optional<PostalCodeEntry>, PostalCodeError> result =
                adapter.findByFullCode(ESP, POSTAL_15165);

        assertThat(result).isInstanceOf(Result.Ok.class);
        // Ok(empty) &mdash; the use case owns the NotFound decision.
        Optional<PostalCodeEntry> opt = ((Result.Ok<Optional<PostalCodeEntry>, PostalCodeError>) result).value();
        assertThat(opt).isEmpty();
    }

    @Test
    @DisplayName("scenario 3: DataAccessException on step 1 → Technical")
    void findByFullCodeTranslatesDataAccessExceptionToTechnical() {
        when(springData.findByCodpaisAndCodpos("ESP", "15165"))
                .thenThrow(new DataAccessResourceFailureException("connection refused"));

        Result<Optional<PostalCodeEntry>, PostalCodeError> result =
                adapter.findByFullCode(ESP, POSTAL_15165);

        assertThat(result).isInstanceOf(Result.Error.class);
        assertThat(((Result.Error<Optional<PostalCodeEntry>, PostalCodeError>) result).cause())
                .isInstanceOf(PostalCodeError.Technical.class);
    }

    @Test
    @DisplayName("scenario 4: findByPrefix picks the first row from the list")
    void findByPrefixPicksFirstRow() {
        var first = PostalCodesEntityMother.aValidPostalCodeEntry()
                .withCodpos("15001").withCodpais("ESP").withPob("First").build();
        var second = PostalCodesEntityMother.aValidPostalCodeEntry()
                .withCodpos("15999").withCodpais("ESP").withPob("Second").build();
        when(springData.findByCountryPrefijo("ESP", "15"))
                .thenReturn(List.of(first, second));

        Result<Optional<PostalCodeEntry>, PostalCodeError> result =
                adapter.findByPrefix(ESP, "15");

        assertThat(result).isInstanceOf(Result.Ok.class);
        Optional<PostalCodeEntry> opt = ((Result.Ok<Optional<PostalCodeEntry>, PostalCodeError>) result).value();
        assertThat(opt).isPresent();
        // The adapter takes the first row (already sorted by the @Query).
        assertThat(opt.get().postalCode().value()).isEqualTo("15001");
        assertThat(opt.get().city()).isEqualTo("First");
    }

    @Test
    @DisplayName("scenario 5: findByPrefix returns Ok(empty) when list is empty")
    void findByPrefixReturnsOkEmptyWhenListIsEmpty() {
        when(springData.findByCountryPrefijo("ESP", "15")).thenReturn(List.of());

        Result<Optional<PostalCodeEntry>, PostalCodeError> result =
                adapter.findByPrefix(ESP, "15");

        assertThat(result).isInstanceOf(Result.Ok.class);
        Optional<PostalCodeEntry> opt = ((Result.Ok<Optional<PostalCodeEntry>, PostalCodeError>) result).value();
        assertThat(opt).isEmpty();
    }

    @Test
    @DisplayName("scenario 6: findByCountry delegates to findFirstByCodpaisOrderByCodposAsc")
    void findByCountryDelegatesToFindFirst() {
        var firstByOrder = PostalCodesEntityMother.aValidPostalCodeEntry()
                .withCodpos("10000").withCodpais("ESP").withPob("FirstByOrder").build();
        when(springData.findFirstByCodpaisOrderByCodposAsc("ESP"))
                .thenReturn(Optional.of(firstByOrder));

        Result<Optional<PostalCodeEntry>, PostalCodeError> result = adapter.findByCountry(ESP);

        assertThat(result).isInstanceOf(Result.Ok.class);
        Optional<PostalCodeEntry> opt = ((Result.Ok<Optional<PostalCodeEntry>, PostalCodeError>) result).value();
        assertThat(opt).isPresent();
        assertThat(opt.get().postalCode().value()).isEqualTo("10000");
    }

    @Test
    @DisplayName("scenario 7: adapter source has zero SQL fragments — SQLpyme-readiness pin")
    void adapterNeverComposesSql() throws Exception {
        // Pin the SQLpyme-readiness invariant from design §6.3:
        // the @Query JPQL lives in PostalCodesJpaRepository, never in the adapter.
        java.nio.file.Path source = java.nio.file.Path.of(
                "src/main/java/com/digalco/erp/shared/infrastructure/external/wingest/repository/WingestPostalCodeAdapter.java");
        String body = java.nio.file.Files.readString(source);

        assertThat(body)
                .doesNotContain("LIKE")
                .doesNotContain("WHERE")
                .doesNotContain("CODPOS")
                .doesNotContain("E'");
    }
}
