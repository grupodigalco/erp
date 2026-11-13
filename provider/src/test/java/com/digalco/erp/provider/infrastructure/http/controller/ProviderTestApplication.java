package com.digalco.erp.provider.infrastructure.http.controller;

import com.digalco.erp.provider.application.ports.CifValidatorPort;
import com.digalco.erp.provider.application.ports.ErpProviderGateway;
import com.digalco.erp.provider.application.ports.ErpProviderReferenceGateway;
import com.digalco.erp.provider.application.ports.PaymentDaysValidatorPort;
import com.digalco.erp.shared.application.usecase.LocatePaymentMethodUseCase;
import com.digalco.erp.shared.application.usecase.LocatePostalCodeUseCase;
import com.digalco.erp.shared.infrastructure.http.RestDateSerializationConfiguration;
import com.digalco.erp.shared.infrastructure.security.ApplicationSecurityProperties;
import com.digalco.erp.shared.infrastructure.security.TokenAuthFilter;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.AnonymousAuthenticationFilter;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;

import static org.mockito.Mockito.mock;

@SpringBootApplication(scanBasePackages = {
        "com.digalco.erp.provider.infrastructure.http.controller",
        "com.digalco.erp.provider.infrastructure.config",
        "com.digalco.erp.shared.infrastructure.security",
        "com.digalco.erp.shared.infrastructure.http"
})
@EnableConfigurationProperties(ApplicationSecurityProperties.class)
@Import(RestDateSerializationConfiguration.class)
class ProviderTestApplication {

    @TestConfiguration
    static class UseCaseDependencies {
        @Bean
        ErpProviderGateway erpProviderGateway() {
            return mock(ErpProviderGateway.class);
        }

        @Bean
        ErpProviderReferenceGateway erpProviderReferenceGateway() {
            return mock(ErpProviderReferenceGateway.class);
        }

        @Bean
        CifValidatorPort cifValidatorPort() {
            return mock(CifValidatorPort.class);
        }

        @Bean
        PaymentDaysValidatorPort paymentDaysValidatorPort() {
            return mock(PaymentDaysValidatorPort.class);
        }

        @Bean
        LocatePaymentMethodUseCase locatePaymentMethodUseCase() {
            return mock(LocatePaymentMethodUseCase.class);
        }

        @Bean
        LocatePostalCodeUseCase locatePostalCodeUseCase() {
            return mock(LocatePostalCodeUseCase.class);
        }
    }

    /**
     * Higher-priority SecurityFilterChain that owns /api/providers/**, so the
     * shared chain's {@code anyRequest().denyAll()} cannot deny it. The shared
     * chain (loaded by the package scan above) still owns every other path
     * (docs, /api/customers/**, actuator).
     */
    @TestConfiguration
    static class ProviderTestSecurityConfig {

        @Bean
        @Order(Ordered.HIGHEST_PRECEDENCE)
        SecurityFilterChain providerTestFilterChain(HttpSecurity http,
                                                    ApplicationSecurityProperties props) throws Exception {
            return http
                    .securityMatcher("/api/providers/**")
                    .authorizeHttpRequests(auth -> auth.anyRequest().authenticated())
                    .csrf(csrf -> csrf.disable())
                    .exceptionHandling(e -> e.authenticationEntryPoint(
                            new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED)))
                    .addFilterAfter(new TokenAuthFilter(props.token()),
                            AnonymousAuthenticationFilter.class)
                    .sessionManagement(s -> s.sessionCreationPolicy(
                            org.springframework.security.config.http.SessionCreationPolicy.STATELESS))
                    .build();
        }
    }
}
