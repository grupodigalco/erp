/**
 * Root of the domain exception hierarchy.
 * <p>
 * Every exception thrown by the domain layer for <strong>structural invalid
 * input</strong> (null, blank, malformed regex, unknown country code, etc.)
 * MUST extend this class. Use cases map instances of this hierarchy onto the
 * failure branch of the project's {@code Result<T,E>} contract.
 * <p>
 * This class is intentionally declared as an {@code abstract class} (not a
 * {@code sealed interface}): the exception catalog is open-ended, and adding a
 * new value-object invariant in the future must not force edits to a sealed
 * parent.
 * <p>
 * <strong>Resilience note</strong>: the domain layer does NOT raise exceptions
 * for transient failures (Datom down, ERP down, retries, idempotency). Those
 * concerns belong to the application/use-case layer. This hierarchy is
 * reserved for structural validation failures that the caller can prevent.
 *
 * @see com.digalco.erp.shared.result.Result
 */
package com.digalco.erp.shared.domain.exception;

public abstract class DomainException extends RuntimeException {

    protected DomainException(String message) {
        super(message);
    }

    protected DomainException(String message, Throwable cause) {
        super(message, cause);
    }
}
