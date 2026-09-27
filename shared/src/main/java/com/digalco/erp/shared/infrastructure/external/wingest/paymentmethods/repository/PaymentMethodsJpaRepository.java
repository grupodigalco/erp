package com.digalco.erp.shared.infrastructure.external.wingest.paymentmethods.repository;

import com.digalco.erp.shared.infrastructure.external.wingest.paymentmethods.entity.PaymentMethodsEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

/**
 * Spring Data JPA interface for the {@code forpag} table (Wingest's
 * payment-methods reference table). The
 * {@link com.digalco.erp.shared.application.ports.ExternalPaymentMethodQuery}
 * adapter delegates the entire lookup to this repository &mdash; there is
 * exactly ONE method here, and the adapter body is a single delegation.
 *
 * <h2>Why ONE derived query (not three like the postal-codes precedent)</h2>
 *
 * The {@code forpag.DES} column is {@code varchar(100)} with no
 * dirty-data variant (no {@code E}-letter prefix history, no
 * {@code char(N)} padding ambiguity, no cascade needed). A single
 * case-insensitive equality match resolves every lookup, so the
 * port &mdash; {@code ExternalPaymentMethodQuery.findByName(String)} &mdash;
 * delegates to a single repository method (ADR-005 &sect;6 + user
 * decision 2026-09-22 + proposal &sect;3.1 decision 1).
 *
 * <h2>Why a derived query (not {@code @Query})</h2>
 *
 * REQ-PML-9 pins the SQLpyme-readiness contract: the adapter must NOT
 * compose SQL fragments, and a {@code @Query} annotation would force the
 * adapter (and the SQLpyme-readiness reflection test) to track two SQL
 * dialects. The {@code IgnoreCase} keyword tells Spring Data's
 * derived-query translator to wrap the column in
 * {@code UPPER(...)} (or equivalent, dialect-dependent), so the match is
 * case-insensitive on both H2 {@code MODE=MSSQLServer} (test) and
 * production MSSQL {@code SQL_Latin1_General_CP1_CI_AS} (already
 * case-insensitive &mdash; the {@code UPPER()} wrap is a defensive
 * no-op on production).
 *
 * <h2>Why {@code findFirstBy...} (and not {@code findBy...})</h2>
 *
 * {@code DES} is unique in production Wingest (content fact, confirmed
 * by the operator on 2026-09-22; design &sect;12 risk #1). The
 * {@code findFirstBy} prefix limits the result to one row
 * ({@code LIMIT 1} semantics). If duplicates ever appear in production,
 * the row returned is implementation-defined; a future port upgrade
 * (Approach B per proposal &sect;3.1) can promote the contract to a
 * list without touching this repository &mdash; the JPA derived query
 * accepts the change with a name swap.
 *
 * <h2>SQL translation (H2 {@code MODE=MSSQLServer})</h2>
 *
 * The derived query {@code findFirstByDesIgnoreCase(String des)}
 * translates (dialect-dependent) to:
 * <pre>
 * SELECT p FROM PaymentMethodsEntity p
 * WHERE UPPER(p.des) = UPPER(?)
 * LIMIT 1
 * </pre>
 * The {@code IgnoreCase} suffix wraps the column in {@code UPPER(...)};
 * the {@code findFirstBy} prefix adds {@code LIMIT 1}. No {@code LIKE},
 * no {@code CONCAT}, no manual SQL composition &mdash; the
 * {@code adapterNeverComposesSql} reflection test pins this invariant.
 *
 * <h2>Why {@code String} (the PK type)</h2>
 *
 * The entity's {@code @Id} field {@code forpag} is
 * {@code String forpag @Column(name="FORPAG", length = 2)} &mdash; the
 * DDL's natural PK is {@code FORPAG char(2)}. The generic parameter
 * on {@link JpaRepository} is the entity's PK type, hence {@code String}
 * (not {@code Integer} or {@code Long}).
 *
 * @see com.digalco.erp.shared.application.ports.ExternalPaymentMethodQuery
 * @see WingestPaymentMethodQueryAdapter
 */
public interface PaymentMethodsJpaRepository extends JpaRepository<PaymentMethodsEntity, String> {

    /**
     * Spring Data derived query &mdash; the single lookup method for the
     * payment-method capability. Translates to
     * {@code SELECT p FROM PaymentMethodsEntity p WHERE UPPER(p.des) = UPPER(?) LIMIT 1}
     * (dialect-dependent; see class-level Javadoc for the H2 translation).
     *
     * @param des the payment-method name to match (case-insensitive equality
     *            on the {@code DES} column)
     * @return {@code Optional.of(entity)} on a hit, {@code Optional.empty()}
     *         on a miss
     */
    Optional<PaymentMethodsEntity> findFirstByDesIgnoreCase(String des);
}