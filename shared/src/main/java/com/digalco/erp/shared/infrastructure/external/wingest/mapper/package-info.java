/**
 * Pure static mappers between JPA entity types and domain value objects
 * for the {@code shared/infrastructure/external/wingest/} subtree. Lives
 * in {@code external/wingest/mapper/} per ADR-004 §2.2 + ADR-005 §2(b).
 *
 * <p>Spring-free, no Lombok, no annotations. Defensive trimming on the
 * read path compensates for JPA's constraint that {@code @Convert} cannot
 * be applied to {@code @Id}-annotated fields — the mapper is the second
 * layer of trim (per design §6.4: trim at TWO layers).
 */
package com.digalco.erp.shared.infrastructure.external.wingest.mapper;
