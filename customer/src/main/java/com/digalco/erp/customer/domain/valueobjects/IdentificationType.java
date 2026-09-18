package com.digalco.erp.customer.domain.valueobjects;

/**
 * Tipo de documento de identificación fiscal del cliente. Define la
 * categoría del documento que avala el NIF/CIF/VAT del cliente, dato
 * requerido por el ERP Externo para validar la identificación.
 *
 * <ul>
 *   <li>{@link #NIF_CIF_NIE} — NIF / CIF / NIE (código 1 en Datom).</li>
 *   <li>{@link #NIF_IVA} — NIF-IVA, operadores intracomunitarios (código 2).</li>
 *   <li>{@link #PASSPORT} — Pasaporte (código 3).</li>
 *   <li>{@link #OFFICIAL_DOCUMENT} — Documento oficial del país de residencia (código 4).</li>
 *   <li>{@link #RESIDENCE_CERTIFICATE} — Certificado de residencia (código 5).</li>
 *   <li>{@link #OTHER_DOCUMENT} — Otro documento probatorio (código 6).</li>
 *   <li>{@link #NOT_CENSUSED} — No Censado (código 7).</li>
 * </ul>
 */
public enum IdentificationType {
    /** NIF, CIF o NIE — personas físicas o jurídicas españolas. Código 1 en Datom. */
    NIF_CIF_NIE,
    /** NIF-IVA — operadores intracomunitarios. Código 2 en Datom. */
    NIF_IVA,
    /** Pasaporte. Código 3 en Datom. */
    PASSPORT,
    /** Documento oficial de identificación del país de residencia. Código 4 en Datom. */
    OFFICIAL_DOCUMENT,
    /** Certificado de residencia. Código 5 en Datom. */
    RESIDENCE_CERTIFICATE,
    /** Otro documento probatorio. Código 6 en Datom. */
    OTHER_DOCUMENT,
    /** No censado. Código 7 en Datom. */
    NOT_CENSUSED
}
