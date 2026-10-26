package com.digalco.erp.shared.application.usecase;

import com.digalco.erp.shared.application.projection.FamilyProjection;
import com.digalco.erp.shared.application.ports.ErpFamilyGateway;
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
@DisplayName("FamilyCodeResolver (family capability resolver)")
class FamilyCodeResolverTest {

    @Mock
    private ErpFamilyGateway familyGateway;

    @InjectMocks
    private FamilyCodeResolver resolver;

    @Test
    @DisplayName("hitReturnsFamilyCode: the resolver returns the CODFAM of the matching family")
    void hitReturnsFamilyCode() {
        when(familyGateway.findByCategoryText(eq("HERRAMIENTAS")))
                .thenReturn(Optional.of(new FamilyProjection("00007", "Herramientas", "HERRAMIENTAS electricas")));

        String codfam = resolver.resolve("HERRAMIENTAS");

        assertThat(codfam).isEqualTo("00007");
        verify(familyGateway).findByCategoryText("HERRAMIENTAS");
    }

    @Test
    @DisplayName("missReturnsDefaultFamilyCode: no matching family -> the default '00001'")
    void missReturnsDefaultFamilyCode() {
        when(familyGateway.findByCategoryText(eq("DESCONOCIDA")))
                .thenReturn(Optional.empty());

        String codfam = resolver.resolve("DESCONOCIDA");

        assertThat(codfam).isEqualTo("00001");
        assertThat(FamilyCodeResolver.DEFAULT_FAMILY_CODE).isEqualTo("00001");
    }

    @Test
    @DisplayName("blankCategoryReturnsDefaultFamilyCodeWithoutQuery: blank text -> default, no lookup")
    void blankCategoryReturnsDefaultFamilyCodeWithoutQuery() {
        String codfam = resolver.resolve("   ");

        assertThat(codfam).isEqualTo("00001");
        verify(familyGateway, never()).findByCategoryText(org.mockito.ArgumentMatchers.anyString());
    }

    @Test
    @DisplayName("nullCategoryReturnsDefaultFamilyCodeWithoutQuery: null text -> default, no lookup")
    void nullCategoryReturnsDefaultFamilyCodeWithoutQuery() {
        String codfam = resolver.resolve(null);

        assertThat(codfam).isEqualTo("00001");
        verify(familyGateway, never()).findByCategoryText(org.mockito.ArgumentMatchers.anyString());
    }

    @Test
    @DisplayName("dataAccessExceptionPropagates: a persistence failure is not swallowed")
    void dataAccessExceptionPropagates() {
        DataAccessException boom = new DataAccessResourceFailureException("connection refused");
        when(familyGateway.findByCategoryText(eq("HERRAMIENTAS"))).thenThrow(boom);

        assertThatThrownBy(() -> resolver.resolve("HERRAMIENTAS")).isSameAs(boom);
    }
}
