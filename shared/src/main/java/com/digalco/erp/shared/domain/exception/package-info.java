/**
 * Domain exception hierarchy root and concrete subclasses.
 * <p>
 * Every exception in this package represents a <strong>structural invalid
 * input</strong> for a domain value object or aggregate. They are the only
 * exceptions the domain layer throws; transient failures (sync errors,
 * network timeouts, duplicate codes against the repository) are handled at
 * the application/use-case layer and surfaced as
 * {@link com.digalco.erp.shared.result.Result#Error}.
 * <p>
 * Use cases catch {@link DomainException} polymorphically and map the specific
 * subclass to a typed error in the {@code Result<T,E>} contract.
 */
package com.digalco.erp.shared.domain.exception;
