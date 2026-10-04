package com.digalco.erp.shared.infrastructure.security;

import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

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
