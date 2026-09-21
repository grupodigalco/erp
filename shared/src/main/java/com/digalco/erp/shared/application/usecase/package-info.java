/**
 * Use case interfaces + their orchestrating implementations + sealed error
 * hierarchies tied to a specific use case.
 * <p>
 * Use cases depend only on {@code domain.} and {@code application.ports.};
 * never on {@code infrastructure.}. Implementations are Spring-free —
 * constructor-injected ports, no {@code @Service} / {@code @Component} /
 * {@code @Autowired} here. The Spring bean for each use case is provided
 * by an {@code @Configuration} class under {@code infrastructure.config/}.
 */
package com.digalco.erp.shared.application.usecase;
