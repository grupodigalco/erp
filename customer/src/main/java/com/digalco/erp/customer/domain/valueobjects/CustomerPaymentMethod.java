package com.digalco.erp.customer.domain.valueobjects;

import com.digalco.erp.shared.domain.exception.InvalidCustomerException;
import com.digalco.erp.shared.domain.valueobjects.PaymentDays;
import com.digalco.erp.shared.domain.valueobjects.PaymentMethodName;

/**
 * Composite value object grouping the customer's payment-method
 * configuration: the operator-typed {@link PaymentMethodName} and the
 * (optional) list of fixed payment days within the month
 * ({@link PaymentDays}).
 * <p>
 * Extracted from the previous {@code CustomerCommercial} VO because the
 * two attributes share a tighter domain concept — "how this customer
 * pays" — and because the size of {@code paymentDays} is constrained by
 * the external ERP (Wingest caps at 2 today), not by the domain. The
 * bridge-side guard lives in the adapter, not here.
 * <p>
 * The composite itself performs no validation beyond null-rejection:
 * each individual sub-VO enforces its own structural invariants through
 * its own factory. {@code paymentDays} is optional by design — most
 * customers pay on a fixed offset from the invoice date
 * ({@code "Recibo 30 días"}) and carry no payment-days list.
 *
 * <h2>Two construction paths</h2>
 *
 * <ul>
 *   <li>{@link #create(PaymentMethodName, PaymentDays)} — validated,
 *       for DTO → Domain. Inner VOs MUST be already validated by
 *       their own factories. The factory rejects {@code null}
 *       {@code paymentMethod}; {@code paymentDays} may be {@code null}.</li>
 *   <li>{@code new CustomerPaymentMethod(...)} — unvalidated, for
 *       Entity → Domain. The canonical constructor accepts any
 *       combination including {@code null} on both fields. The caller
 *       is responsible for content. See ADR-007.</li>
 * </ul>
 *
 * <p>Only mappers may instantiate this VO.</p>
 *
 * @param paymentMethod the customer's payment-method name
 *                       (non-null, non-blank at VO level)
 * @param paymentDays   fixed payment days within the month
 *                       (nullable; null = customer pays on offset)
 */
public record CustomerPaymentMethod(
        PaymentMethodName paymentMethod,
        PaymentDays paymentDays) {

    public CustomerPaymentMethod {
        // Compact constructor intentionally empty. See ADR-007.
    }

    /**
     * Validated creation from external input (DTO → Domain). Inner VOs
     * MUST be already validated by their own factories.
     *
     * @param paymentMethod the customer's payment-method name
     * @param paymentDays   fixed payment days within the month (nullable)
     * @return a new {@code CustomerPaymentMethod}
     * @throws InvalidCustomerException when {@code paymentMethod} is {@code null}
     */
    public static CustomerPaymentMethod create(
            PaymentMethodName paymentMethod,
            PaymentDays paymentDays) {
        require(paymentMethod, "paymentMethod");
        // paymentDays is optional; null is a valid customer state.
        return new CustomerPaymentMethod(paymentMethod, paymentDays);
    }

    private static <T> T require(T value, String fieldName) {
        if (value == null) {
            throw new InvalidCustomerException(fieldName);
        }
        return value;
    }
}