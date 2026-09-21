/**
 * Spring Data repositories + port implementations for the
 * {@code shared/infrastructure/external/wingest/} subtree. Lives in
 * {@code external/wingest/repository/} per ADR-004 §2.2 + ADR-005 §2(b).
 *
 * <p>Pattern:
 * <ul>
 *   <li>{@code PostalCodesJpaRepository} &mdash; {@code JpaRepository<Entity, ID>}
 *       interface with derived queries + {@code @Query} annotations. The
 *       Spring Data proxy translates method calls into JPA / SQL.</li>
 *   <li>{@code WingestPostalCodeAdapter} &mdash; {@code @Component} implementing
 *       the {@link com.digalco.erp.shared.application.ports.PostalCodeRepository}
 *       port. Delegates to the Spring Data repo; translates
 *       {@code DataAccessException} &rarr;
 *       {@code PostalCodeError.TechnicalError}.</li>
 * </ul>
 *
 * <p><strong>Precedence contract</strong>: this {@code @Component} ships
 * without {@code @ConditionalOnProperty} in this change. The deferred
 * {@code wingest-postal-codes-adapter} change adds the
 * {@code @ConditionalOnProperty(name = "erp.shared.postalCodes.adapter",
 * havingValue = "wingest")} selection mechanism so a future SQLpyme adapter
 * does not co-wire as an ambiguous bean (per ADR-005 §2(c)).
 */
package com.digalco.erp.shared.infrastructure.external.wingest.repository;
