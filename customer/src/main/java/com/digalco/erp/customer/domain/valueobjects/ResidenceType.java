package com.digalco.erp.customer.domain.valueobjects;

/**
 * Tipo de residencia fiscal del cliente. Define la categoría geográfica
 * que aplica al cliente para efectos de IVA y tributación, dato requerido
 * por el ERP Externo para la correcta facturación.
 *
 * <ul>
 *   <li>{@link #SPAIN} — España peninsular, Baleares, Ceuta o Melilla (código 0 en Datom).</li>
 *   <li>{@link #EU} — Unión Europea sin España (código 1).</li>
 *   <li>{@link #NON_EU} — Resto del mundo, terceros países (código 2).</li>
 *   <li>{@link #CANARY_ISLANDS} — Canarias, régimen especial de IVA (código 3).</li>
 * </ul>
 */
public enum ResidenceType {
    /** España peninsular, Baleares, Ceuta o Melilla. Código 0 en Datom. */
    SPAIN,
    /** Unión Europea (sin España). Código 1 en Datom. */
    EU,
    /** Resto del mundo, terceros países. Código 2 en Datom. */
    NON_EU,
    /** Canarias, régimen especial de IVA. Código 3 en Datom. */
    CANARY_ISLANDS
}
