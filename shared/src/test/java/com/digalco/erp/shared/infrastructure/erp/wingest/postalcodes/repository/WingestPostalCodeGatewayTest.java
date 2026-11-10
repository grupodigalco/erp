package com.digalco.erp.shared.infrastructure.erp.wingest.postalcodes.repository;

import com.digalco.erp.shared.application.projection.PostalCodeProjection;
import com.digalco.erp.shared.domain.exception.TechnicalFailureException;
import com.digalco.erp.shared.domain.valueobjects.geography.Country;
import com.digalco.erp.shared.domain.valueobjects.geography.CountryCode;
import com.digalco.erp.shared.infrastructure.erp.wingest.postalcodes.entity.PostalCodesEntityMother;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataAccessResourceFailureException;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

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
    @DisplayName("scenario 1: findByCodeContaining delegates to Spring Data and maps to projection")
    void findByCodeContainingDelegatesAndMapsToProjection() {
        var entity = PostalCodesEntityMother.aValidPostalCodeRow()
                .withCodpos("15165").withCodpais("ES").withPob("A Coruña").withProv("A Coruña")
                .withCountry("España").build();
        when(springData.findFirstByCodpaisAndCodposContainingOrderByCodposAsc("ES", "15165"))
                .thenReturn(Optional.of(entity));

        Optional<PostalCodeProjection> opt = adapter.findByCodeContaining(ESP, POSTAL_15165);

        assertThat(opt).isPresent();
        PostalCodeProjection p = opt.get();
        assertThat(p.postalCode()).isEqualTo("15165");
        assertThat(p.city()).isEqualTo("A Coruña");
        assertThat(p.province()).isEqualTo("A Coruña");
        assertThat(p.country()).isEqualTo("España");
        assertThat(p.countryCode()).isEqualTo("ES");
    }

    @Test
    @DisplayName("scenario 2: findByCodeContaining returns empty when Spring Data returns empty")
    void findByCodeContainingReturnsEmptyWhenRepoReturnsEmpty() {
        when(springData.findFirstByCodpaisAndCodposContainingOrderByCodposAsc("ES", "15165"))
                .thenReturn(Optional.empty());

        Optional<PostalCodeProjection> opt = adapter.findByCodeContaining(ESP, POSTAL_15165);

        assertThat(opt).isEmpty();
    }

    @Test
    @DisplayName("scenario 3: a repository failure on containment becomes a TechnicalFailureException")
    void findByCodeContaining_translatesDataAccessFailureIntoTechnicalFailure() {
        when(springData.findFirstByCodpaisAndCodposContainingOrderByCodposAsc("ES", "15165"))
                .thenThrow(new DataAccessResourceFailureException("connection refused"));

        assertThatThrownBy(() -> adapter.findByCodeContaining(ESP, POSTAL_15165))
                .isInstanceOf(TechnicalFailureException.class)
                .hasMessageContaining("connectivity")
                .hasMessageContaining("connection refused");
    }

    @Test
    @DisplayName("a repository failure on the country fallback becomes a TechnicalFailureException")
    void findByCountry_translatesDataAccessFailureIntoTechnicalFailure() {
        when(springData.findFirstByCodpaisOrderByCodposAsc("ES"))
                .thenThrow(new DataAccessResourceFailureException("connection refused"));

        assertThatThrownBy(() -> adapter.findByCountry(ESP))
                .isInstanceOf(TechnicalFailureException.class)
                .hasMessageContaining("connectivity")
                .hasMessageContaining("connection refused");
    }

    @Test
    @DisplayName("scenario 4: findByCountry delegates to findFirstByCodpaisOrderByCodposAsc")
    void findByCountryDelegatesToFindFirst() {
        var firstByOrder = PostalCodesEntityMother.aValidPostalCodeRow()
                .withCodpos("10000").withCodpais("ES").withPob("FirstByOrder").build();
        when(springData.findFirstByCodpaisOrderByCodposAsc("ES"))
                .thenReturn(Optional.of(firstByOrder));

        Optional<PostalCodeProjection> opt = adapter.findByCountry(ESP);

        assertThat(opt).isPresent();
        assertThat(opt.get().postalCode()).isEqualTo("10000");
    }

    @Test
    @DisplayName("scenario 5: adapter source has zero SQL fragments — SQLpyme-readiness pin")
    void adapterNeverComposesSql() throws Exception {
        // Pin the SQLpyme-readiness invariant from design §6.3:
        // the @Query JPQL lives in PostalCodesJpaRepository, never in the adapter.
        java.nio.file.Path source = java.nio.file.Path.of(
                "src/main/java/com/digalco/erp/shared/infrastructure/erp/wingest/postalcodes/repository/WingestPostalCodeGateway.java");
        String body = java.nio.file.Files.readString(source);

        assertThat(body)
                .doesNotContain("LIKE")
                .doesNotContain("WHERE")
                .doesNotContain("CODPOS")
                .doesNotContain("E'");
    }
}
