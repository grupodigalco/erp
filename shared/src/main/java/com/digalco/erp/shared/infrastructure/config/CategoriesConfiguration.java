package com.digalco.erp.shared.infrastructure.config;

import com.digalco.erp.shared.application.ports.ErpCategoryGateway;
import com.digalco.erp.shared.application.usecase.CategoryCodeResolver;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

// One configuration class per shared capability: the categories resolver
// lives here and not in SharedConfiguration because SharedConfiguration is
// imported by slices that only need the postal-code and payment-method
// capabilities. A single shared configuration class would make every new
// capability a mandatory dependency of every slice that imports it.
@Configuration
public class CategoriesConfiguration {

    @Bean
    public CategoryCodeResolver categoryCodeResolver(ErpCategoryGateway gateway) {
        return new CategoryCodeResolver(gateway);
    }
}
