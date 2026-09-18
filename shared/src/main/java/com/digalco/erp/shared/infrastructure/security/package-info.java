/**
 * Cross-cutting security infrastructure (HTTP bearer-token filter, Spring
 * Security chain, token properties). Lives in {@code shared} so every
 * business module can reuse the same auth contract without duplicating it.
 */
package com.digalco.erp.shared.infrastructure.security;
