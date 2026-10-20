package com.digalco.erp.shared.infrastructure.erp.wingest.postalcodes.config;

import com.digalco.erp.shared.application.ports.ErpPostalCodeGateway;
import com.digalco.erp.shared.infrastructure.erp.wingest.postalcodes.strategy.OtherCountryPostalCodeLookupStrategy;
import com.digalco.erp.shared.infrastructure.erp.wingest.postalcodes.strategy.PortugalPostalCodeLookupStrategy;
import com.digalco.erp.shared.infrastructure.erp.wingest.postalcodes.strategy.SpainPostalCodeLookupStrategy;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
@ConditionalOnProperty(name = "erp.shared.postalCodes.adapter", havingValue = "wingest")
public class WingestPostalCodeLookupConfiguration {

    @Bean
    public SpainPostalCodeLookupStrategy spainPostalCodeLookupStrategy(ErpPostalCodeGateway gateway) {
        return new SpainPostalCodeLookupStrategy(gateway);
    }

    @Bean
    public PortugalPostalCodeLookupStrategy portugalPostalCodeLookupStrategy(ErpPostalCodeGateway gateway) {
        return new PortugalPostalCodeLookupStrategy(gateway);
    }

    @Bean
    public OtherCountryPostalCodeLookupStrategy otherCountryPostalCodeLookupStrategy(ErpPostalCodeGateway gateway) {
        return new OtherCountryPostalCodeLookupStrategy(gateway);
    }
}
