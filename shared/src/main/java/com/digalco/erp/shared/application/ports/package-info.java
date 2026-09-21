/**
 * Ports (interfaces) the application layer needs from the outside world.
 * <p>
 * Lives in {@code application/} per Clean Architecture: ports name what a
 * use case needs in domain terms; adapters in {@code infrastructure/}
 * implement them. No infrastructure imports here — port signatures use
 * domain types only (records from {@code domain.valueobjects}, plus
 * standard-library types like {@link java.util.Optional} and the project's
 * {@link com.digalco.erp.shared.result.Result}).
 */
package com.digalco.erp.shared.application.ports;
