/**
 * Domain exceptions for the customer aggregate. Mirrors the layout of
 * {@code com.digalco.erp.shared.domain.exception} but scoped to value
 * objects that are customer-specific (e.g. credit risk). All subclasses
 * extend {@link com.digalco.erp.shared.domain.exception.DomainException}
 * so use cases catch them polymorphically and map them onto the failure
 * branch of the {@code Result<T,E>} contract.
 */
package com.digalco.erp.customer.domain.exception;
