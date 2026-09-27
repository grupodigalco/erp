package com.digalco.erp.shared.infrastructure.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.List;

/**
 * Validates an {@code Authorization: Bearer <token>} header using constant-time
 * comparison against the configured {@code erp.security.token}. On success it
 * installs a {@code ROLE_API} authentication in the {@link SecurityContextHolder}.
 * <p>
 * The filter is wired <strong>after</strong> {@code AnonymousAuthenticationFilter}
 * (see {@code SecurityConfig.filterChain}) so that, on token match, it
 * overwrites the anonymous authentication set by the latter. If it ran
 * <em>before</em> the anonymous filter, the anonymous token would clobber the
 * {@code ROLE_API} we just installed and {@code AuthorizationFilter} would
 * see an anonymous principal — the request would be denied.
 * <p>
 * The filter intentionally lets requests with a missing or malformed header
 * continue down the chain: the {@code SecurityFilterChain} is the source of
 * truth for the 401 contract (via {@code HttpStatusEntryPoint(UNAUTHORIZED)}).
 * <p>
 * On token match the auth is installed via the
 * {@link SecurityContextHolder#createEmptyContext() createEmptyContext} +
 * {@link SecurityContextHolder#setContext(SecurityContext) setContext} pattern.
 * This is the canonical Spring Security 6 idiom for a stateless custom auth
 * filter: it bypasses the deferred {@code SecurityContextRepository} supplier
 * that {@link SecurityContextHolder#getContext()} returns by default, so the
 * authentication is visible to every subsequent filter in the chain on the
 * same thread (in particular to {@code AuthorizationFilter}).
 */
public class TokenAuthFilter extends OncePerRequestFilter {

    private static final String BEARER_PREFIX = "Bearer ";

    private final String expectedToken;

    public TokenAuthFilter(String expectedToken) {
        this.expectedToken = expectedToken;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain chain) throws ServletException, IOException {
        String header = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (header != null && header.startsWith(BEARER_PREFIX)) {
            String token = header.substring(BEARER_PREFIX.length());
            byte[] expected = expectedToken.getBytes(StandardCharsets.UTF_8);
            byte[] provided = token.getBytes(StandardCharsets.UTF_8);
            if (MessageDigest.isEqual(expected, provided)) {
                SecurityContext context = SecurityContextHolder.createEmptyContext();
                context.setAuthentication(
                        new UsernamePasswordAuthenticationToken(
                                "api-client",
                                null,
                                List.of(new SimpleGrantedAuthority("ROLE_API")))
                );
                SecurityContextHolder.setContext(context);
            }
        }
        chain.doFilter(request, response);
    }
}
