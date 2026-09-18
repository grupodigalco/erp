package com.digalco.erp.customer.domain.valueobjects;

/**
 * Tipo de portes del cliente. Define quién asume el coste del transporte
 * de la mercancía, dato requerido por el ERP Externo para facturar
 * correctamente los gastos de envío.
 *
 * <ul>
 *   <li>{@link #PAID} — portes pagados: nosotros contratamos al transportista
 *       y el envío va a nuestro cargo (código 0 en Datom).</li>
 *   <li>{@link #DUE} — portes debidos: el cliente contrata al transportista
 *       y se encarga él del transporte (código 1 en Datom).</li>
 * </ul>
 *
 * El ERP Externo futuro contempla un tercer caso (portes asumidos: se envía
 * con nuestros transportistas pero se le cobra al cliente); ese caso se
 * deriva en el mapeador al ERP Externo, no se modela aquí porque Datom
 * no lo distingue.
 */
public enum TransportType {
    /** Portes pagados — nosotros asumimos el coste del transporte. Código 0 en Datom. */
    PAID,
    /** Portes debidos — el cliente asume el coste del transporte. Código 1 en Datom. */
    DUE
}
