/**
 * Adapters that integrate the bridge with the external ERP system(s).
 * <p>
 * Each sub-package groups everything an integration needs (adapter class,
 * its own config, exceptions, mappers where applicable) so that swapping or
 * adding ERPs is a contained change. The selection of which adapter is
 * active at runtime is configuration-driven via
 * {@code erp.customer.external.adapter} (e.g. {@code wingest},
 * {@code sqlpyme}); only one adapter is wired at a time.
 * <p>
 * Two adapters are planned:
 * <ul>
 *   <li>{@code wingest} — JDBC adapter against Microsoft SQL Server. The
 *       current ERP Externo. Lives under
 *       {@code customer.infrastructure.external.wingest}.</li>
 *   <li>{@code sqlpyme} — REST adapter against the new ERP Externo's HTTP
 *       API. Lives under {@code customer.infrastructure.external.sqlpyme}.</li>
 * </ul>
 * This package is reserved for adapters only; the bridge's inbound REST
 * API lives under {@code infrastructure.http.controller} and any
 * bridge-owned persistence (future use) under {@code infrastructure.persistence}.
 */
package com.digalco.erp.customer.infrastructure.external;
