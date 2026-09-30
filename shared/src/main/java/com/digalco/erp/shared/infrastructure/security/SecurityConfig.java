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

/**
 * Spring Security wiring shared across business modules. Each module may
 * compose additional rules via its own {@code SecurityFilterChain} bean — by
 * default this chain permits {@code /actuator/health} (smoke probes) and
 * denies everything else. Modules must declare their public/authenticated
 * routes with their own configuration.
 * <p>
 * The OpenAPI documentation endpoints ({@code /v3/api-docs/**},
 * {@code /swagger-ui.html}, {@code /swagger-ui/**} and {@code /webjars/**})
 * are gated by HTTP Basic Auth backed by {@link SwaggerUserDetailsService} so
 * the API contract is visible only to holders of the shared secret. The Basic
 * account is granted {@code ROLE_DOCS_VIEWER} only — never {@code ROLE_API} —
 * which prevents the docs account from being repurposed to call business
 * endpoints.
 * <p>
 * Two {@code AuthenticationEntryPoint}s are wired by path: the docs paths use
 * {@link BasicAuthenticationEntryPoint} so the browser pops up its native
 * credentials dialog (the {@code WWW-Authenticate: Basic} header is what makes
 * browsers do that). Everything else uses a silent {@code HttpStatusEntryPoint}
 * so business endpoints don't expose that they accept Basic Auth at all.
 */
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
