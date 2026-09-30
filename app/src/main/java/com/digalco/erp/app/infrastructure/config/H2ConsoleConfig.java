package com.digalco.erp.app.infrastructure.config;

import org.h2.server.web.JakartaWebServlet;
import org.springframework.boot.web.servlet.ServletRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;

/**
 * Registers the H2 database web console as a servlet at
 * {@code /h2-console/*}. Spring Boot 4 removed the automatic registration
 * that previous versions provided via {@code H2ConsoleAutoConfiguration},
 * so the {@link JakartaWebServlet} from the {@code com.h2database:h2}
 * artifact is wired here by hand.
 * <p>
 * Active only in the {@code test} profile &mdash; the same profile the
 * runtime app uses locally (see {@code app/src/main/resources/application.yml}
 * {@code spring.profiles.active: test}) and that points at the in-memory H2
 * DataSource. Production profiles never load it, so the web console never
 * ships to a deployed environment.
 * <p>
 * The servlet itself is started before the Spring {@code DispatcherServlet}
 * via {@code setLoadOnStartup(1)} so the {@code /h2-console} path is bound
 * before any {@code @RequestMapping} scan runs.
 */
@Configuration
@Profile("test")
public class H2ConsoleConfig {

    @Bean
    public ServletRegistrationBean<JakartaWebServlet> h2ConsoleServlet() {
        ServletRegistrationBean<JakartaWebServlet> registration =
                new ServletRegistrationBean<>(new JakartaWebServlet());
        registration.addUrlMappings("/h2-console/*");
        registration.setName("H2Console");
        registration.setLoadOnStartup(1);
        return registration;
    }
}