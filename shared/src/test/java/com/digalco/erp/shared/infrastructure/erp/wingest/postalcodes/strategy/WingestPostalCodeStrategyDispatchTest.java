package com.digalco.erp.shared.infrastructure.erp.wingest.postalcodes.strategy;

import com.digalco.erp.shared.application.ports.ErpPostalCodeGateway;
import com.digalco.erp.shared.application.strategy.PostalCodeLookupStrategyFactory;
import com.digalco.erp.shared.domain.valueobjects.geography.Country;
import com.digalco.erp.shared.domain.valueobjects.geography.CountryCode;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@ExtendWith(MockitoExtension.class)
@DisplayName("Wingest postal code strategies: the real factory dispatches each country to its own strategy")
class WingestPostalCodeStrategyDispatchTest {

    private static final Country ES = new Country(CountryCode.SPAIN, "Spain");
    private static final Country PT = new Country(CountryCode.PORTUGAL, "Portugal");
    private static final Country FR = new Country(CountryCode.create("FR"), "France");
    private static final Country DE = new Country(CountryCode.create("DE"), "Germany");
    private static final Country AD = new Country(CountryCode.create("AD"), "Andorra");
    private static final Country IT = new Country(CountryCode.create("IT"), "Italy");

    @Mock
    private ErpPostalCodeGateway gateway;

    private PostalCodeLookupStrategyFactory factory() {
        return new PostalCodeLookupStrategyFactory(List.of(
                new SpainPostalCodeLookupStrategy(gateway),
                new PortugalPostalCodeLookupStrategy(gateway),
                new OtherCountryPostalCodeLookupStrategy(gateway)));
    }

    @Test
    @DisplayName("Spain -> SpainPostalCodeLookupStrategy")
    void spainDispatchesToSpainStrategy() {
        assertThat(factory().forCountry(ES)).isInstanceOf(SpainPostalCodeLookupStrategy.class);
    }

    @Test
    @DisplayName("Portugal -> PortugalPostalCodeLookupStrategy")
    void portugalDispatchesToPortugalStrategy() {
        assertThat(factory().forCountry(PT)).isInstanceOf(PortugalPostalCodeLookupStrategy.class);
    }

    @Test
    @DisplayName("France -> OtherCountryPostalCodeLookupStrategy")
    void franceDispatchesToOtherCountryStrategy() {
        assertThat(factory().forCountry(FR)).isInstanceOf(OtherCountryPostalCodeLookupStrategy.class);
    }

    @Test
    @DisplayName("Germany -> OtherCountryPostalCodeLookupStrategy")
    void germanyDispatchesToOtherCountryStrategy() {
        assertThat(factory().forCountry(DE)).isInstanceOf(OtherCountryPostalCodeLookupStrategy.class);
    }

    @Test
    @DisplayName("Andorra -> OtherCountryPostalCodeLookupStrategy")
    void andorraDispatchesToOtherCountryStrategy() {
        assertThat(factory().forCountry(AD)).isInstanceOf(OtherCountryPostalCodeLookupStrategy.class);
    }

    @Test
    @DisplayName("Italy -> OtherCountryPostalCodeLookupStrategy")
    void italyDispatchesToOtherCountryStrategy() {
        assertThat(factory().forCountry(IT)).isInstanceOf(OtherCountryPostalCodeLookupStrategy.class);
    }
}
