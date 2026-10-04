package com.digalco.erp.shared.infrastructure.security;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.AnonymousAuthenticationFilter;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.security.web.authentication.www.BasicAuthenticationEntryPoint;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.security.web.util.matcher.AnyRequestMatcher;
import org.springframework.security.web.util.matcher.OrRequestMatcher;

@Configuration
@EnableWebSecurity
@EnableConfigurationProperties(ApplicationSecurityProperties.class)
public class SecurityConfig {

    private static final String DOCS_REALM = "erp-bridge-docs";

    private final ApplicationSecurityProperties props;

    public SecurityConfig(ApplicationSecurityProperties props) {
        this.props = props;
    }

    @Bean
    public AuthenticationEntryPoint basicAuthEntryPoint() {
        BasicAuthenticationEntryPoint entryPoint = new BasicAuthenticationEntryPoint();
        entryPoint.setRealmName(DOCS_REALM);
        return entryPoint;
    }

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http,
                                           SwaggerUserDetailsService swaggerUsers,
                                           AuthenticationEntryPoint basicAuthEntryPoint) throws Exception {
        return http
                .csrf(csrf -> csrf.disable())
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/actuator/health", "/error").permitAll()
                        .requestMatchers("/h2-console", "/h2-console/**").permitAll()
                        .requestMatchers("/v3/api-docs",
                                "/v3/api-docs/**",
                                "/v3/api-docs.yaml",
                                "/v3/api-docs.yaml/**",
                                "/swagger-ui.html",
                                "/swagger-ui/**",
                                "/webjars/**").hasRole("DOCS_VIEWER")
                        .requestMatchers("/api/customers/**").authenticated()
                        .anyRequest().denyAll()
                )
                .headers(h -> h.frameOptions(f -> f.sameOrigin()))
                .httpBasic(Customizer.withDefaults())
                .userDetailsService(swaggerUsers)
                .addFilterAfter(new TokenAuthFilter(props.token()),
                        AnonymousAuthenticationFilter.class)
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .exceptionHandling(e -> e
                        .defaultAuthenticationEntryPointFor(
                                basicAuthEntryPoint,
                                new OrRequestMatcher(
                                        PathPatternRequestMatcher.pathPattern("/v3/api-docs"),
                                        PathPatternRequestMatcher.pathPattern("/v3/api-docs/**"),
                                        PathPatternRequestMatcher.pathPattern("/v3/api-docs.yaml"),
                                        PathPatternRequestMatcher.pathPattern("/v3/api-docs.yaml/**"),
                                        PathPatternRequestMatcher.pathPattern("/swagger-ui.html"),
                                        PathPatternRequestMatcher.pathPattern("/swagger-ui/**"),
                                        PathPatternRequestMatcher.pathPattern("/webjars/**")))
                        .defaultAuthenticationEntryPointFor(
                                new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED),
                                AnyRequestMatcher.INSTANCE))
                .build();
    }
}
