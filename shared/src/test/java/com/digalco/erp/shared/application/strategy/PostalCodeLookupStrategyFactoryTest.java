package com.digalco.erp.shared.application.strategy;

import com.digalco.erp.shared.infrastructure.erp.wingest.postalcodes.strategy.OtherCountryPostalCodeLookupStrategy;
import com.digalco.erp.shared.infrastructure.erp.wingest.postalcodes.strategy.PortugalPostalCodeLookupStrategy;
import com.digalco.erp.shared.infrastructure.erp.wingest.postalcodes.strategy.SpainPostalCodeLookupStrategy;
import com.digalco.erp.shared.domain.valueobjects.geography.Country;
import com.digalco.erp.shared.domain.valueobjects.geography.CountryCode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("PostalCodeLookupStrategyFactory: dispatch by country")
class PostalCodeLookupStrategyFactoryTest {

    private static final Country ES = new Country(new CountryCode("ES"), "España");
    private static final Country PT = new Country(new CountryCode("PT"), "Portugal");
    private static final Country FR = new Country(new CountryCode("FR"), "France");
    private static final Country AD = new Country(new CountryCode("AD"), "Andorra");

    @Mock
    private SpainPostalCodeLookupStrategy spain;

    @Mock
    private PortugalPostalCodeLookupStrategy portugal;

    @Mock
    private OtherCountryPostalCodeLookupStrategy other;

    private PostalCodeLookupStrategyFactory factory;

    @BeforeEach
    void setUp() {
        factory = new PostalCodeLookupStrategyFactory(List.of(spain, portugal, other));
    }

    @Test
    @DisplayName("ES -> SpainPostalCodeLookupStrategy")
    void resolvesSpainStrategyForSpain() {
        when(spain.supports(ES)).thenReturn(true);

        assertThat(factory.forCountry(ES)).isSameAs(spain);
    }

    @Test
    @DisplayName("PT -> PortugalPostalCodeLookupStrategy")
    void resolvesPortugalStrategyForPortugal() {
        when(portugal.supports(PT)).thenReturn(true);

        assertThat(factory.forCountry(PT)).isSameAs(portugal);
    }

    @Test
    @DisplayName("FR and AD -> OtherCountryPostalCodeLookupStrategy (everything except ES/PT)")
    void resolvesOtherStrategyForRemainingCountries() {
        when(other.supports(FR)).thenReturn(true);
        when(other.supports(AD)).thenReturn(true);

        assertThat(factory.forCountry(FR)).isSameAs(other);
        assertThat(factory.forCountry(AD)).isSameAs(other);
    }

    @Test
    @DisplayName("An empty registry fails with a message about the missing adapter, not about the country")
    void emptyRegistry_failsWithAnAdapterMessage() {
        PostalCodeLookupStrategyFactory empty = new PostalCodeLookupStrategyFactory(List.of());

        assertThatThrownBy(() -> empty.forCountry(ES))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("adapter");
    }
}
