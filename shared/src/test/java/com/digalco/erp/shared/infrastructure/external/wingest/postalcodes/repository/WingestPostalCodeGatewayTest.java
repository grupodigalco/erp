package com.digalco.erp.shared.infrastructure.external.wingest.postalcodes.repository;

import com.digalco.erp.shared.application.ports.ErpPostalCodeGateway;
import com.digalco.erp.shared.domain.valueobjects.Country;
import com.digalco.erp.shared.domain.valueobjects.CountryCode;
import com.digalco.erp.shared.infrastructure.external.wingest.postalcodes.entity.PostalCodesEntityMother;
import com.digalco.erp.shared.infrastructure.external.projection.PostalCodeProjection;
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
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

/**
 * Unit tests for {@link WingestPostalCodeGateway}.
 * <p>
 * Six scenarios per design &sect;7.3. Uses Mockito on the
 * {@link PostalCodesJpaRepository} Spring Data interface &mdash; the adapter is
 * tested in isolation from JPA. The
 * {@code adapterNeverComposesSql} reflection test pins the SQLpyme-readiness
 * invariant: the {@code @Query} JPQL lives in {@link PostalCodesJpaRepository},
 * never in the adapter.
 *
 * <p>Post T-C9: the adapter returns {@code Optional<PostalCodeProjection>}
 * directly (no {@code Result} wrapper). Framework failures propagate as
 * unchecked exceptions, NOT as {@code PostalCodeError.Technical}.
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("WingestPostalCodeGateway (port impl)")
class WingestPostalCodeGatewayTest {

    private static final Country ESP = new Country(new CountryCode("ES"), null);
    private static final String POSTAL_15165 = "15165";

    @Mock
    private PostalCodesJpaRepository springData;

    @InjectMocks
    private WingestPostalCodeGateway adapter;

    @Test
    @DisplayName("scenario 1: findByFullCode delegates to Spring Data and maps to projection")
    void findByFullCodeDelegatesAndMapsToProjection() {
        var entity = PostalCodesEntityMother.aValidPostalCodeRow()
                .withCodpos("15165").withCodpais("ES").withPob("A Coruña").withProv("A Coruña")
                .withCountry("España").build();
        when(springData.findByCodpaisAndCodpos("ES", "15165"))
                .thenReturn(Optional.of(entity));

        Optional<PostalCodeProjection> opt = adapter.findByFullCode(ESP, POSTAL_15165);

        assertThat(opt).isPresent();
        PostalCodeProjection p = opt.get();
        assertThat(p.codpos()).isEqualTo("15165");
        assertThat(p.city()).isEqualTo("A Coruña");
        assertThat(p.province()).isEqualTo("A Coruña");
        assertThat(p.country()).isEqualTo("España");
        assertThat(p.countryCode()).isEqualTo("ES");
    }

    @Test
    @DisplayName("scenario 2: findByFullCode returns empty when Spring Data returns empty")
    void findByFullCodeReturnsEmptyWhenRepoReturnsEmpty() {
        when(springData.findByCodpaisAndCodpos("ES", "15165")).thenReturn(Optional.empty());

        Optional<PostalCodeProjection> opt = adapter.findByFullCode(ESP, POSTAL_15165);

        assertThat(opt).isEmpty();
    }

    @Test
    @DisplayName("scenario 3: DataAccessException on step 1 propagates unchecked (post T-C9)")
    void findByFullCodePropagatesDataAccessException() {
        when(springData.findByCodpaisAndCodpos("ES", "15165"))
                .thenThrow(new DataAccessResourceFailureException("connection refused"));

        // Post T-C9: no Result wrapping — framework exceptions propagate to the caller.
        assertThatThrownBy(() -> adapter.findByFullCode(ESP, POSTAL_15165))
                .isInstanceOf(DataAccessResourceFailureException.class);
    }

    @Test
    @DisplayName("scenario 4: findByPrefix picks the first row from the list")
    void findByPrefixPicksFirstRow() {
        var first = PostalCodesEntityMother.aValidPostalCodeRow()
                .withCodpos("15001").withCodpais("ES").withPob("First").build();
        var second = PostalCodesEntityMother.aValidPostalCodeRow()
                .withCodpos("15999").withCodpais("ES").withPob("Second").build();
        when(springData.findByCountryPrefijo("ES", "15"))
                .thenReturn(List.of(first, second));

        Optional<PostalCodeProjection> opt = adapter.findByPrefix(ESP, "15");

        assertThat(opt).isPresent();
        // The adapter takes the first row (already sorted by the @Query).
        assertThat(opt.get().codpos()).isEqualTo("15001");
        assertThat(opt.get().city()).isEqualTo("First");
    }

    @Test
    @DisplayName("scenario 5: findByPrefix returns empty when list is empty")
    void findByPrefixReturnsEmptyWhenListIsEmpty() {
        when(springData.findByCountryPrefijo("ES", "15")).thenReturn(List.of());

        Optional<PostalCodeProjection> opt = adapter.findByPrefix(ESP, "15");

        assertThat(opt).isEmpty();
    }

    @Test
    @DisplayName("scenario 6: findByCountry delegates to findFirstByCodpaisOrderByCodposAsc")
    void findByCountryDelegatesToFindFirst() {
        var firstByOrder = PostalCodesEntityMother.aValidPostalCodeRow()
                .withCodpos("10000").withCodpais("ES").withPob("FirstByOrder").build();
        when(springData.findFirstByCodpaisOrderByCodposAsc("ES"))
                .thenReturn(Optional.of(firstByOrder));

        Optional<PostalCodeProjection> opt = adapter.findByCountry(ESP);

        assertThat(opt).isPresent();
        assertThat(opt.get().codpos()).isEqualTo("10000");
    }

    @Test
    @DisplayName("scenario 7: adapter source has zero SQL fragments — SQLpyme-readiness pin")
    void adapterNeverComposesSql() throws Exception {
        // Pin the SQLpyme-readiness invariant from design §6.3:
        // the @Query JPQL lives in PostalCodesJpaRepository, never in the adapter.
        java.nio.file.Path source = java.nio.file.Path.of(
                "src/main/java/com/digalco/erp/shared/infrastructure/external/wingest/postalcodes/repository/WingestPostalCodeGateway.java");
        String body = java.nio.file.Files.readString(source);

        assertThat(body)
                .doesNotContain("LIKE")
                .doesNotContain("WHERE")
                .doesNotContain("CODPOS")
                .doesNotContain("E'");
    }
}
