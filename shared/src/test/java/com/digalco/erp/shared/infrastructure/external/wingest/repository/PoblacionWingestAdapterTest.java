package com.digalco.erp.shared.infrastructure.external.wingest.repository;

import com.digalco.erp.shared.application.ports.PoblacionRepository;
import com.digalco.erp.shared.application.usecase.ErrorPostalCode;
import com.digalco.erp.shared.domain.valueobjects.Pais;
import com.digalco.erp.shared.domain.valueobjects.Poblacion;
import com.digalco.erp.shared.domain.valueobjects.PostalCode;
import com.digalco.erp.shared.infrastructure.external.wingest.entity.PoblacionEntityMother;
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
 * Unit tests for {@link PoblacionWingestAdapter}.
 * <p>
 * Seven scenarios per design §7.3. Uses Mockito on the
 * {@link PoblacionJpaRepository} Spring Data interface — the adapter is
 * tested in isolation from JPA. The
 * {@code adapterNeverComposesSql} reflection test pins the SQLpyme-readiness
 * invariant: the {@code @Query} JPQL lives in {@link PoblacionJpaRepository},
 * never in the adapter.
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("PoblacionWingestAdapter (port impl)")
class PoblacionWingestAdapterTest {

    private static final Pais ESP = new Pais("ESP");
    private static final PostalCode COD_15165 = new PostalCode("15165");

    @Mock
    private PoblacionJpaRepository springData;

    @InjectMocks
    private PoblacionWingestAdapter adapter;

    @Test
    @DisplayName("scenario 1: buscarPorCodigoCompleto delegates to Spring Data and maps to domain")
    void buscarPorCodigoCompleto_delegatesToSpringData_andMapsToDomain() {
        var entity = PoblacionEntityMother.aValidPoblacion()
                .withCodpos("15165").withCodpais("ESP").withPob("A Coruña").withProv("A Coruña")
                .build();
        when(springData.findByCodpaisAndCodpos("ESP", "15165"))
                .thenReturn(Optional.of(entity));

        Result<Optional<Poblacion>, ErrorPostalCode> result =
                adapter.buscarPorCodigoCompleto(ESP, COD_15165);

        assertThat(result).isInstanceOf(Result.Ok.class);
        Optional<Poblacion> opt = ((Result.Ok<Optional<Poblacion>, ErrorPostalCode>) result).value();
        assertThat(opt).isPresent();
        assertThat(opt.get().codpos().value()).isEqualTo("15165");
        assertThat(opt.get().poblacion()).isEqualTo("A Coruña");
        assertThat(opt.get().pais().value()).isEqualTo("ESP");
    }

    @Test
    @DisplayName("scenario 2: buscarPorCodigoCompleto returns Ok(empty) when Spring Data returns empty")
    void buscarPorCodigoCompleto_returnsOkEmpty_whenRepoReturnsEmpty() {
        when(springData.findByCodpaisAndCodpos("ESP", "15165")).thenReturn(Optional.empty());

        Result<Optional<Poblacion>, ErrorPostalCode> result =
                adapter.buscarPorCodigoCompleto(ESP, COD_15165);

        assertThat(result).isInstanceOf(Result.Ok.class);
        // Ok(empty) — the use case owns the NotFound decision.
        Optional<Poblacion> opt = ((Result.Ok<Optional<Poblacion>, ErrorPostalCode>) result).value();
        assertThat(opt).isEmpty();
    }

    @Test
    @DisplayName("scenario 3: DataAccessException on step 1 → TechnicalError")
    void buscarPorCodigoCompleto_translatesDataAccessException_toTechnicalError() {
        when(springData.findByCodpaisAndCodpos("ESP", "15165"))
                .thenThrow(new DataAccessResourceFailureException("connection refused"));

        Result<Optional<Poblacion>, ErrorPostalCode> result =
                adapter.buscarPorCodigoCompleto(ESP, COD_15165);

        assertThat(result).isInstanceOf(Result.Error.class);
        assertThat(((Result.Error<Optional<Poblacion>, ErrorPostalCode>) result).cause())
                .isInstanceOf(ErrorPostalCode.TechnicalError.class);
    }

    @Test
    @DisplayName("scenario 4: buscarPorPrefijo picks the first row from the list")
    void buscarPorPrefijo_picksFirstRowFromList() {
        var first = PoblacionEntityMother.aValidPoblacion()
                .withCodpos("15001").withCodpais("ESP").withPob("First").build();
        var second = PoblacionEntityMother.aValidPoblacion()
                .withCodpos("15999").withCodpais("ESP").withPob("Second").build();
        when(springData.findByPaisPrefijo("ESP", "15"))
                .thenReturn(List.of(first, second));

        Result<Optional<Poblacion>, ErrorPostalCode> result =
                adapter.buscarPorPrefijo(ESP, "15");

        assertThat(result).isInstanceOf(Result.Ok.class);
        Optional<Poblacion> opt = ((Result.Ok<Optional<Poblacion>, ErrorPostalCode>) result).value();
        assertThat(opt).isPresent();
        // The adapter takes the first row (already sorted by the @Query).
        assertThat(opt.get().codpos().value()).isEqualTo("15001");
        assertThat(opt.get().poblacion()).isEqualTo("First");
    }

    @Test
    @DisplayName("scenario 5: buscarPorPrefijo returns Ok(empty) when list is empty")
    void buscarPorPrefijo_returnsOkEmpty_whenListIsEmpty() {
        when(springData.findByPaisPrefijo("ESP", "15")).thenReturn(List.of());

        Result<Optional<Poblacion>, ErrorPostalCode> result =
                adapter.buscarPorPrefijo(ESP, "15");

        assertThat(result).isInstanceOf(Result.Ok.class);
        Optional<Poblacion> opt = ((Result.Ok<Optional<Poblacion>, ErrorPostalCode>) result).value();
        assertThat(opt).isEmpty();
    }

    @Test
    @DisplayName("scenario 6: buscarPorPais delegates to findFirstByCodpaisOrderByCodposAsc")
    void buscarPorPais_delegatesToFindFirstByOrder() {
        var firstByOrder = PoblacionEntityMother.aValidPoblacion()
                .withCodpos("10000").withCodpais("ESP").withPob("FirstByOrder").build();
        when(springData.findFirstByCodpaisOrderByCodposAsc("ESP"))
                .thenReturn(Optional.of(firstByOrder));

        Result<Optional<Poblacion>, ErrorPostalCode> result = adapter.buscarPorPais(ESP);

        assertThat(result).isInstanceOf(Result.Ok.class);
        Optional<Poblacion> opt = ((Result.Ok<Optional<Poblacion>, ErrorPostalCode>) result).value();
        assertThat(opt).isPresent();
        assertThat(opt.get().codpos().value()).isEqualTo("10000");
    }

    @Test
    @DisplayName("scenario 7: adapter source has zero SQL fragments — SQLpyme-readiness pin")
    void adapterNeverComposesSql() throws Exception {
        // Pin the SQLpyme-readiness invariant from design §6.3:
        // the @Query JPQL lives in PoblacionJpaRepository, never in the adapter.
        java.nio.file.Path source = java.nio.file.Path.of(
                "src/main/java/com/digalco/erp/shared/infrastructure/external/wingest/repository/PoblacionWingestAdapter.java");
        String body = java.nio.file.Files.readString(source);

        assertThat(body)
                .doesNotContain("LIKE")
                .doesNotContain("WHERE")
                .doesNotContain("CODPOS")
                .doesNotContain("E'");
    }
}
