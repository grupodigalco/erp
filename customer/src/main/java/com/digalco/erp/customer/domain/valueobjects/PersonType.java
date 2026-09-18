package com.digalco.erp.customer.domain.valueobjects;

/**
 * Tipo de persona del cliente. Define si el cliente es una persona física
 * (individual) o una persona jurídica (entidad legal), dato requerido por
 * el ERP Externo para la emisión de facturas y la validación fiscal.
 *
 * <ul>
 *   <li>{@link #PHYSICAL} — persona física (código 0 en Datom).</li>
 *   <li>{@link #LEGAL} — persona jurídica (código 1 en Datom).</li>
 * </ul>
 */
public enum PersonType {
    /** Persona física. En Datom se representa con el código 0. */
    PHYSICAL,
    /** Persona jurídica. En Datom se representa con el código 1. */
    LEGAL
}
