/**
 * Spring wiring for cross-module use cases: a single {@code @Configuration}
 * class that exposes each shared use case as a {@code @Bean}, with the
 * implementation chosen via the project's port pattern (constructor-injected
 * {@code application.ports.} interface; the runtime adapter is whichever
 * {@code @Component} implements the port on the classpath).
 * <p>
 * No domain logic, no JPA, no HTTP here — just bean wiring. Business
 * modules consume the bean (or inject the use case interface directly).
 */
package com.digalco.erp.shared.infrastructure.config;
