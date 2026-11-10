package com.digalco.erp.shared.application.usecase;

import com.digalco.erp.shared.application.projection.CategoryProjection;
import com.digalco.erp.shared.application.ports.ErpCategoryGateway;
import com.digalco.erp.shared.domain.valueobjects.category.CategoryCode;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.DataAccessResourceFailureException;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("CategoryCodeResolver (category capability resolver)")
class CategoryCodeResolverTest {

    @Mock
    private ErpCategoryGateway categoryGateway;

    @InjectMocks
    private CategoryCodeResolver resolver;

    @Test
    @DisplayName("hitReturnsCategoryCode: the resolver returns the code of the matching category")
    void hitReturnsCategoryCode() {
        when(categoryGateway.findByCategoryText(eq("HERRAMIENTAS")))
                .thenReturn(Optional.of(new CategoryProjection(CategoryCode.create("00007"), "Herramientas", "HERRAMIENTAS electricas")));

        CategoryCode codfam = resolver.resolve("HERRAMIENTAS");

        assertThat(codfam.value()).isEqualTo("00007");
        verify(categoryGateway).findByCategoryText("HERRAMIENTAS");
    }

    @Test
    @DisplayName("missReturnsDefaultCategoryCode: no matching category -> the default '00001'")
    void missReturnsDefaultCategoryCode() {
        when(categoryGateway.findByCategoryText(eq("DESCONOCIDA")))
                .thenReturn(Optional.empty());

        CategoryCode codfam = resolver.resolve("DESCONOCIDA");

        assertThat(codfam.value()).isEqualTo("00001");
        assertThat(CategoryCodeResolver.DEFAULT_CATEGORY_CODE.value()).isEqualTo("00001");
    }

    @Test
    @DisplayName("blankCategoryReturnsDefaultCategoryCodeWithoutQuery: blank text -> default, no lookup")
    void blankCategoryReturnsDefaultCategoryCodeWithoutQuery() {
        CategoryCode codfam = resolver.resolve("   ");

        assertThat(codfam.value()).isEqualTo("00001");
        verify(categoryGateway, never()).findByCategoryText(org.mockito.ArgumentMatchers.anyString());
    }

    @Test
    @DisplayName("nullCategoryReturnsDefaultCategoryCodeWithoutQuery: null text -> default, no lookup")
    void nullCategoryReturnsDefaultCategoryCodeWithoutQuery() {
        CategoryCode codfam = resolver.resolve(null);

        assertThat(codfam.value()).isEqualTo("00001");
        verify(categoryGateway, never()).findByCategoryText(org.mockito.ArgumentMatchers.anyString());
    }

    @Test
    @DisplayName("dataAccessExceptionPropagates: a persistence failure is not swallowed")
    void dataAccessExceptionPropagates() {
        DataAccessException boom = new DataAccessResourceFailureException("connection refused");
        when(categoryGateway.findByCategoryText(eq("HERRAMIENTAS"))).thenThrow(boom);

        assertThatThrownBy(() -> resolver.resolve("HERRAMIENTAS")).isSameAs(boom);
    }
}
