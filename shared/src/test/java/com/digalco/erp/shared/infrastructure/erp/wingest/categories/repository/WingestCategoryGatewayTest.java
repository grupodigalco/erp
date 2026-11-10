package com.digalco.erp.shared.infrastructure.erp.wingest.categories.repository;

import com.digalco.erp.shared.application.projection.CategoryProjection;
import com.digalco.erp.shared.domain.exception.TechnicalFailureException;
import com.digalco.erp.shared.infrastructure.erp.wingest.categories.entity.FamilyEntity;
import com.digalco.erp.shared.infrastructure.erp.wingest.categories.entity.FamilyEntityMother;
import com.digalco.erp.shared.infrastructure.erp.wingest.categories.mapper.FamilyEntityMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.DataAccessResourceFailureException;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("WingestCategoryGateway (port impl)")
class WingestCategoryGatewayTest {

    @Mock
    private FamilyJpaRepository repository;

    @InjectMocks
    private WingestCategoryGateway adapter;

    @Test
    @DisplayName("hitReturnsProjection: findByCategoryText delegates to repo + maps to projection")
    void hitReturnsProjection() {
        FamilyEntity entity = FamilyEntityMother.aValidFamilyRow()
                .withCodfam("00007")
                .withDes("Herramientas")
                .withDesadi("HERRAMIENTAS electricas")
                .build();
        when(repository.findFirstByDesadiContainingOrderByCodfamAsc(eq("HERRAMIENTAS")))
                .thenReturn(Optional.of(entity));

        Optional<CategoryProjection> result = adapter.findByCategoryText("HERRAMIENTAS");

        assertThat(result).isPresent();
        CategoryProjection p = result.get();
        assertThat(p.code().value()).isEqualTo("00007");
        assertThat(p.name()).isEqualTo("Herramientas");
        assertThat(p.description()).isEqualTo("HERRAMIENTAS electricas");

        verify(repository, times(1)).findFirstByDesadiContainingOrderByCodfamAsc("HERRAMIENTAS");
    }

    @Test
    @DisplayName("hitTrimsThePaddedCode: the char(5) CODFAM is trimmed before projecting")
    void hitTrimsThePaddedCode() {
        FamilyEntity entity = FamilyEntityMother.aValidFamilyRow()
                .withCodfam("00007 ")
                .build();
        when(repository.findFirstByDesadiContainingOrderByCodfamAsc(eq("HERRAMIENTAS")))
                .thenReturn(Optional.of(entity));

        Optional<CategoryProjection> result = adapter.findByCategoryText("HERRAMIENTAS");

        assertThat(result).isPresent();
        assertThat(result.get().code().value()).isEqualTo("00007");
        assertThat(result.get()).isEqualTo(FamilyEntityMapper.toProjection(entity));
    }

    @Test
    @DisplayName("missReturnsEmpty: repo returns empty -> adapter returns empty")
    void missReturnsEmpty() {
        when(repository.findFirstByDesadiContainingOrderByCodfamAsc(eq("DESCONOCIDA")))
                .thenReturn(Optional.empty());

        Optional<CategoryProjection> result = adapter.findByCategoryText("DESCONOCIDA");

        assertThat(result).isEmpty();

        verify(repository, times(1)).findFirstByDesadiContainingOrderByCodfamAsc("DESCONOCIDA");
    }

    @Test
    @DisplayName("dataAccessFailure_becomesTechnicalFailure: the repository failure is translated into a TechnicalFailureException")
    void dataAccessFailure_becomesTechnicalFailure() {
        DataAccessException boom = new DataAccessResourceFailureException("connection refused");
        when(repository.findFirstByDesadiContainingOrderByCodfamAsc(eq("HERRAMIENTAS")))
                .thenThrow(boom);

        assertThatThrownBy(() -> adapter.findByCategoryText("HERRAMIENTAS"))
                .isInstanceOf(TechnicalFailureException.class)
                .hasMessageContaining("connectivity")
                .hasMessageContaining("connection refused");

        verify(repository, times(1)).findFirstByDesadiContainingOrderByCodfamAsc("HERRAMIENTAS");
    }

    @Test
    @DisplayName("adapterNeverComposesSql: pure reflection over the adapter class + source text")
    void adapterNeverComposesSqlReflectionTest() throws Exception {
        // The adapter is a pure delegation to Spring Data's derived query
        // translator, NEVER a composer of SQL fragments.
        assertThat(WingestCategoryGateway.class.isAnnotationPresent(
                org.springframework.data.jpa.repository.Query.class))
                .as("Adapter class must not be annotated with @Query")
                .isFalse();

        Method[] methods = WingestCategoryGateway.class.getDeclaredMethods();
        for (Method m : methods) {
            assertThat(m.isAnnotationPresent(
                    org.springframework.data.jpa.repository.Query.class))
                    .as("Adapter method '%s' must not carry @Query", m.getName())
                    .isFalse();
        }

        Path source = Path.of(
                "src/main/java/com/digalco/erp/shared/infrastructure/erp/wingest/categories/repository/WingestCategoryGateway.java");
        String body = Files.readString(source);

        assertThat(body)
                .as("Adapter source must not contain SQL fragments")
                .doesNotContain("SELECT")
                .doesNotContain("LIKE")
                .doesNotContain("UPPER(")
                .doesNotContain("createQuery")
                .doesNotContain("createNativeQuery");

        Field repositoryField = WingestCategoryGateway.class.getDeclaredField("repository");
        assertThat(repositoryField.getType())
                .as("Adapter's repository field must be the Spring Data interface")
                .isAssignableTo(org.springframework.data.jpa.repository.JpaRepository.class);
    }

    @SuppressWarnings("unused")
    private void adapterDocumentationHint() {
        verifyNoInteractions(repository);
    }
}
