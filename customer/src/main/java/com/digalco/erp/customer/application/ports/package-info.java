/**
 * Ports (hexagonal interfaces) consumed by the customer use cases.
 * <p>
 * The output port ({@code ErpCustomerGateway}) is implemented in
 * {@code infrastructure.external} by an adapter against the ERP Externo
 * (today: {@code wingest} for JDBC; tomorrow: {@code sqlpyme} for REST).
 * No infrastructure class is referenced here.
 */
package com.digalco.erp.customer.application.ports;
