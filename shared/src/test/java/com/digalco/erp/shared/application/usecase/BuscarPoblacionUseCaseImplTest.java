package com.digalco.erp.shared.application.usecase;

import com.digalco.erp.shared.application.ports.PoblacionRepository;
import com.digalco.erp.shared.domain.valueobjects.Pais;
import com.digalco.erp.shared.domain.valueobjects.Poblacion;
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
 * Unit tests for {@link BuscarPoblacionUseCaseImpl}.
 * <p>
 * Eight scenarios per spec §"Verification anchors" 1–6 and design §5.2
 * cascade decision tree. Uses Mockito on the {@link PoblacionRepository}
 * port — the use case is Spring-free and constructor-injected.
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("BuscarPoblacionUseCaseImpl cascade orchestrator")
class BuscarPoblacionUseCaseImplTest {

    private static final Pais ESP = new Pais("ESP");
    private static final PostalCode COD_15165 = new PostalCode("15165");
    private static final Poblacion POBLACION = new Poblacion(COD_15165, "A Coruña", "A Coruña", ESP);

    @Mock
    private PoblacionRepository repo;

    @InjectMocks
    private BuscarPoblacionUseCaseImpl useCase;

    private Poblacion givenRow() {
        return new Poblacion(COD_15165, "A Coruña", "A Coruña", ESP);
    }

    @BeforeEach
    void reset() {
        // Mockito @InjectMocks handles construction; per-test stubs via when().
    }

    @Test
    @DisplayName("scenario 1: exact match resolves and short-circuits the cascade")
    void paso1_resuelve_y_no_cascada() {
        when(repo.buscarPorCodigoCompleto(ESP, COD_15165))
                .thenReturn(new Result.Ok<>(Optional.of(givenRow())));

        Result<Poblacion, ErrorPostalCode> result = useCase.execute(ESP, COD_15165);

        assertThat(result).isInstanceOf(Result.Ok.class);
        assertThat(((Result.Ok<Poblacion, ErrorPostalCode>) result).value()).isEqualTo(givenRow());

        verify(repo, times(1)).buscarPorCodigoCompleto(ESP, COD_15165);
        verify(repo, never()).buscarPorPrefijo(ESP, "15");
        verify(repo, never()).buscarPorPais(ESP);
        verifyNoMoreInteractions(repo);
    }

    @Test
    @DisplayName("scenario 2: exact empty, prefix hit — step 2 resolves; step 3 NOT invoked")
    void cascada_a_prefijo_dos_digitos() {
        Poblacion prefixHit = new Poblacion(COD_15165, "A Coruña", "A Coruña", ESP);

        when(repo.buscarPorCodigoCompleto(ESP, COD_15165))
                .thenReturn(new Result.Ok<>(Optional.empty()));
        when(repo.buscarPorPrefijo(ESP, "15"))
                .thenReturn(new Result.Ok<>(Optional.of(prefixHit)));

        Result<Poblacion, ErrorPostalCode> result = useCase.execute(ESP, COD_15165);

        assertThat(result).isInstanceOf(Result.Ok.class);
        assertThat(((Result.Ok<Poblacion, ErrorPostalCode>) result).value()).isEqualTo(prefixHit);

        verify(repo).buscarPorCodigoCompleto(ESP, COD_15165);
        verify(repo).buscarPorPrefijo(ESP, "15");
        verify(repo, never()).buscarPorPais(ESP);
    }

    @Test
    @DisplayName("scenario 3: prefix-with-E variant — step 2 invocation uses first-2-chars prefix")
    void cascada_a_prefijo_con_variante_E() {
        PostalCode codE = new PostalCode("E15165");
        Poblacion eVariant = new Poblacion(codE, "A Coruña", "A Coruña", ESP);

        when(repo.buscarPorCodigoCompleto(ESP, new PostalCode("E15165")))
                .thenReturn(new Result.Ok<>(Optional.empty()));
        when(repo.buscarPorPrefijo(ESP, "E1"))
                .thenReturn(new Result.Ok<>(Optional.of(eVariant)));

        Result<Poblacion, ErrorPostalCode> result = useCase.execute(ESP, new PostalCode("E15165"));

        assertThat(result).isInstanceOf(Result.Ok.class);
        assertThat(((Result.Ok<Poblacion, ErrorPostalCode>) result).value()).isEqualTo(eVariant);

        // The use case sends the FIRST TWO chars of the postal code as the prefix.
        // The E-letter fallback lives INSIDE the adapter (@Query in C5).
        verify(repo).buscarPorPrefijo(ESP, "E1");
        verify(repo, never()).buscarPorPais(ESP);
    }

    @Test
    @DisplayName("scenario 4: exact + prefix empty, country hit — step 3 resolves")
    void cascada_a_pais() {
        Poblacion countryHit = new Poblacion(COD_15165, "A Coruña", "A Coruña", ESP);

        when(repo.buscarPorCodigoCompleto(ESP, COD_15165))
                .thenReturn(new Result.Ok<>(Optional.empty()));
        when(repo.buscarPorPrefijo(ESP, "15"))
                .thenReturn(new Result.Ok<>(Optional.empty()));
        when(repo.buscarPorPais(ESP))
                .thenReturn(new Result.Ok<>(Optional.of(countryHit)));

        Result<Poblacion, ErrorPostalCode> result = useCase.execute(ESP, COD_15165);

        assertThat(result).isInstanceOf(Result.Ok.class);
        assertThat(((Result.Ok<Poblacion, ErrorPostalCode>) result).value()).isEqualTo(countryHit);

        verify(repo).buscarPorCodigoCompleto(ESP, COD_15165);
        verify(repo).buscarPorPrefijo(ESP, "15");
        verify(repo).buscarPorPais(ESP);
    }

    @Test
    @DisplayName("scenario 5: all three steps empty → Error(NotFound); port invoked in order")
    void sin_resultados_devuelve_NotFound() {
        when(repo.buscarPorCodigoCompleto(ESP, COD_15165))
                .thenReturn(new Result.Ok<>(Optional.empty()));
        when(repo.buscarPorPrefijo(ESP, "15"))
                .thenReturn(new Result.Ok<>(Optional.empty()));
        when(repo.buscarPorPais(ESP))
                .thenReturn(new Result.Ok<>(Optional.empty()));

        Result<Poblacion, ErrorPostalCode> result = useCase.execute(ESP, COD_15165);

        assertThat(result).isInstanceOf(Result.Error.class);
        assertThat(((Result.Error<Poblacion, ErrorPostalCode>) result).cause())
                .isInstanceOf(ErrorPostalCode.NotFound.class);

        verify(repo).buscarPorCodigoCompleto(ESP, COD_15165);
        verify(repo).buscarPorPrefijo(ESP, "15");
        verify(repo).buscarPorPais(ESP);
    }

    @Test
    @DisplayName("scenario 6: null postal code short-circuits to ValidationError; port NEVER invoked")
    void codigoPostal_null_no_invoke_puerto() {
        Result<Poblacion, ErrorPostalCode> result = useCase.execute(ESP, null);

        assertThat(result).isInstanceOf(Result.Error.class);
        assertThat(((Result.Error<Poblacion, ErrorPostalCode>) result).cause())
                .isInstanceOf(ErrorPostalCode.ValidationError.class);

        verify(repo, never()).buscarPorCodigoCompleto(ESP, null);
        verify(repo, never()).buscarPorPrefijo(ESP, "15");
        verify(repo, never()).buscarPorPais(ESP);
        verifyNoMoreInteractions(repo);
    }

    @Test
    @DisplayName("scenario 7: TechnicalError on step 1 propagates WITHOUT cascading")
    void propagatesTechnicalError_onStep1() {
        ErrorPostalCode.TechnicalError te = new ErrorPostalCode.TechnicalError("JDBC failure");
        when(repo.buscarPorCodigoCompleto(ESP, COD_15165))
                .thenReturn(new Result.Error<>(te));

        Result<Poblacion, ErrorPostalCode> result = useCase.execute(ESP, COD_15165);

        assertThat(result).isInstanceOf(Result.Error.class);
        assertThat(((Result.Error<Poblacion, ErrorPostalCode>) result).cause())
                .isSameAs(te);

        verify(repo).buscarPorCodigoCompleto(ESP, COD_15165);
        verify(repo, never()).buscarPorPrefijo(ESP, "15");
        verify(repo, never()).buscarPorPais(ESP);
    }

    @Test
    @DisplayName("scenario 8: TechnicalError on step 2 propagates WITHOUT reaching step 3")
    void propagatesTechnicalError_onStep2() {
        ErrorPostalCode.TechnicalError te = new ErrorPostalCode.TechnicalError("JDBC failure");
        when(repo.buscarPorCodigoCompleto(ESP, COD_15165))
                .thenReturn(new Result.Ok<>(Optional.empty()));
        when(repo.buscarPorPrefijo(ESP, "15"))
                .thenReturn(new Result.Error<>(te));

        Result<Poblacion, ErrorPostalCode> result = useCase.execute(ESP, COD_15165);

        assertThat(result).isInstanceOf(Result.Error.class);
        assertThat(((Result.Error<Poblacion, ErrorPostalCode>) result).cause())
                .isSameAs(te);

        verify(repo).buscarPorCodigoCompleto(ESP, COD_15165);
        verify(repo).buscarPorPrefijo(ESP, "15");
        verify(repo, never()).buscarPorPais(ESP);
    }
}
