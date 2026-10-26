package com.digalco.erp.shared.infrastructure.erp.wingest.families.repository;

import com.digalco.erp.shared.application.projection.FamilyProjection;
import com.digalco.erp.shared.infrastructure.erp.wingest.families.entity.FamilyEntity;
import com.digalco.erp.shared.infrastructure.erp.wingest.families.entity.FamilyEntityMother;
import com.digalco.erp.shared.infrastructure.erp.wingest.families.mapper.FamilyEntityMapper;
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
@DisplayName("WingestFamilyGateway (port impl)")
class WingestFamilyGatewayTest {

    @Mock
    private FamilyJpaRepository repository;

    @InjectMocks
    private WingestFamilyGateway adapter;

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

        Optional<FamilyProjection> result = adapter.findByCategoryText("HERRAMIENTAS");

        assertThat(result).isPresent();
        FamilyProjection p = result.get();
        assertThat(p.codfam()).isEqualTo("00007");
        assertThat(p.des()).isEqualTo("Herramientas");
        assertThat(p.desadi()).isEqualTo("HERRAMIENTAS electricas");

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

        Optional<FamilyProjection> result = adapter.findByCategoryText("HERRAMIENTAS");

        assertThat(result).isPresent();
        assertThat(result.get().codfam()).isEqualTo("00007");
        assertThat(result.get()).isEqualTo(FamilyEntityMapper.toProjection(entity));
    }

    @Test
    @DisplayName("missReturnsEmpty: repo returns empty -> adapter returns empty")
    void missReturnsEmpty() {
        when(repository.findFirstByDesadiContainingOrderByCodfamAsc(eq("DESCONOCIDA")))
                .thenReturn(Optional.empty());

        Optional<FamilyProjection> result = adapter.findByCategoryText("DESCONOCIDA");

        assertThat(result).isEmpty();

        verify(repository, times(1)).findFirstByDesadiContainingOrderByCodfamAsc("DESCONOCIDA");
    }

    @Test
    @DisplayName("runtimeExceptionFromRepositoryPropagates: DataAccessException propagates unchecked")
    void runtimeExceptionFromRepositoryPropagates() {
        DataAccessException boom = new DataAccessResourceFailureException("connection refused");
        when(repository.findFirstByDesadiContainingOrderByCodfamAsc(eq("HERRAMIENTAS")))
                .thenThrow(boom);

        assertThatThrownBy(() -> adapter.findByCategoryText("HERRAMIENTAS"))
                .isSameAs(boom);

        verify(repository, times(1)).findFirstByDesadiContainingOrderByCodfamAsc("HERRAMIENTAS");
    }

    @Test
    @DisplayName("adapterNeverComposesSql: pure reflection over the adapter class + source text")
    void adapterNeverComposesSqlReflectionTest() throws Exception {
        // The adapter is a pure delegation to Spring Data's derived query
        // translator, NEVER a composer of SQL fragments.
        assertThat(WingestFamilyGateway.class.isAnnotationPresent(
                org.springframework.data.jpa.repository.Query.class))
                .as("Adapter class must not be annotated with @Query")
                .isFalse();

        Method[] methods = WingestFamilyGateway.class.getDeclaredMethods();
        for (Method m : methods) {
            assertThat(m.isAnnotationPresent(
                    org.springframework.data.jpa.repository.Query.class))
                    .as("Adapter method '%s' must not carry @Query", m.getName())
                    .isFalse();
        }

        Path source = Path.of(
                "src/main/java/com/digalco/erp/shared/infrastructure/erp/wingest/families/repository/WingestFamilyGateway.java");
        String body = Files.readString(source);

        assertThat(body)
                .as("Adapter source must not contain SQL fragments")
                .doesNotContain("SELECT")
                .doesNotContain("LIKE")
                .doesNotContain("UPPER(")
                .doesNotContain("createQuery")
                .doesNotContain("createNativeQuery");

        Field repositoryField = WingestFamilyGateway.class.getDeclaredField("repository");
        assertThat(repositoryField.getType())
                .as("Adapter's repository field must be the Spring Data interface")
                .isAssignableTo(org.springframework.data.jpa.repository.JpaRepository.class);
    }

    @SuppressWarnings("unused")
    private void adapterDocumentationHint() {
        verifyNoInteractions(repository);
    }
}
