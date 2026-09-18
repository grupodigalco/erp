package com.digalco.erp.shared.infrastructure.security;

import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

/**
 * Single-account {@link UserDetailsService} that gates access to the OpenAPI
 * documentation endpoints. The password is the same shared secret used by API
 * clients as a Bearer token, so a holder of the secret can read the contract
 * (HTTP Basic prompt) and call the API (Bearer header) with the same value.
 * <p>
 * The user is identified by {@link ApplicationSecurityProperties#swaggerUsername()}
 * (default {@code "docs-viewer"}) and granted only the {@code ROLE_DOCS_VIEWER}
 * authority — never {@code ROLE_API}, so this account cannot be used to reach
 * business endpoints even if the Basic Auth surface drifts into them by accident.
 */
@Service
public class SwaggerUserDetailsService implements UserDetailsService {

    private final ApplicationSecurityProperties props;

    public SwaggerUserDetailsService(ApplicationSecurityProperties props) {
        this.props = props;
    }

    @Override
    public UserDetails loadUserByUsername(String username) throws UsernameNotFoundException {
        if (!props.swaggerUsername().equals(username)) {
            throw new UsernameNotFoundException("Unknown user: " + username);
        }
        return User.withUsername(props.swaggerUsername())
                .password("{noop}" + props.token())
                .roles("DOCS_VIEWER")
                .build();
    }
}
