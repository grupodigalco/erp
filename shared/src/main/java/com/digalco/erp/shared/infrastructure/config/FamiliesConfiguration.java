package com.digalco.erp.shared.infrastructure.config;

import com.digalco.erp.shared.application.ports.ErpFamilyGateway;
import com.digalco.erp.shared.application.usecase.FamilyCodeResolver;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

// One configuration class per shared capability: the families resolver lives
// here and not in SharedConfiguration because SharedConfiguration is imported
// by slices that only need the postal-code and payment-method capabilities.
// A single shared configuration class would make every new capability a
// mandatory dependency of every slice that imports it.
@Configuration
public class FamiliesConfiguration {

    @Bean
    public FamilyCodeResolver familyCodeResolver(ErpFamilyGateway gateway) {
        return new FamilyCodeResolver(gateway);
    }
}
