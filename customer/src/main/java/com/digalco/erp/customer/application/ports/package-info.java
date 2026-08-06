/**
 * Ports (hexagonal interfaces) consumed by the customer use cases.
 * <p>
 * The output port ({@code ExternalCustomerRepository}) is implemented in
 * {@code infrastructure.persistence} by the JDBC adapter against the ERP
 * Externo. No infrastructure class is referenced here.
 */
package com.digalco.erp.customer.application.ports;
