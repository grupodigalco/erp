package com.digalco.erp.customer.domain.valueobjects;

import com.digalco.erp.shared.domain.exception.InvalidCustomerException;
import com.digalco.erp.shared.domain.valueobjects.NumberOfPayments;
import com.digalco.erp.shared.domain.valueobjects.PaymentDays;
import com.digalco.erp.shared.domain.valueobjects.PaymentIntervalDays;
import com.digalco.erp.shared.domain.valueobjects.PaymentMethodName;

/**
 * Composite value object grouping the customer's payment-method
 * configuration: the operator-typed {@link PaymentMethodName}, the
 * (optional) list of fixed payment days within the month
 * ({@link PaymentDays}), and the (optional) installment-schedule
 * pair ({@link PaymentIntervalDays} + {@link NumberOfPayments}).
 * <p>
 * Extracted from the previous {@code CustomerCommercial} VO because
 * the attributes share a tighter domain concept — "how this customer
 * pays" — and because the size of {@code paymentDays} is constrained
 * by the external ERP (Wingest caps at 2 today), not by the domain.
 * The bridge-side guard lives in the adapter, not here.
 * <p>
 * The composite itself performs no validation beyond null-rejection
 * on the mandatory {@code paymentMethod}: each individual sub-VO
 * enforces its own structural invariants through its own factory.
 * {@code paymentDays}, {@code intervalDays} and {@code numberOfPayments}
 * are each optional by design — most customers pay on a fixed offset
 * from the invoice date ({@code "Recibo 30 días"}) and carry no
 * payment-days list and no installment-schedule pair. A customer with
 * {@code "Contado"} carries no VOs at all beyond the (non-null)
 * {@code paymentMethod} name.
 * <p>
 * The two install-ment VOs are nullable independently of each other
 * AND of {@code paymentDays}: the composite does not require them to
 * travel together. The only mandatory field is {@code paymentMethod}.

 * <h2>Two construction paths</h2>
 *
 * <ul>
 *   <li>{@link #create(PaymentMethodName, PaymentDays, PaymentIntervalDays,
 *       NumberOfPayments)} — validated, for DTO → Domain. Inner VOs
 *       MUST be already validated by their own factories. The factory
 *       rejects {@code null} {@code paymentMethod}; every other field
 *       may be {@code null}.</li>
 *   <li>{@code new CustomerPaymentMethod(...)} — unvalidated, for
 *       Entity → Domain. The canonical constructor accepts any
 *       combination including {@code null} on every field. The caller
 *       is responsible for content. See ADR-007.</li>
 * </ul>
 *
 * <p>Only mappers may instantiate this VO.</p>
 *
 * @param paymentMethod    the customer's payment-method name
 *                          (non-null, non-blank at VO level)
 * @param paymentDays      fixed payment days within the month
 *                          (nullable; null = customer pays on offset)
 * @param intervalDays     day gap between consecutive installments
 *                          (nullable; mirrors Wingest's {@code PRIPAG})
 * @param numberOfPayments total number of installments
 *                          (nullable; mirrors Wingest's {@code NUMPAG})
 */
public record CustomerPaymentMethod(
        PaymentMethodName paymentMethod,
        PaymentDays paymentDays,
        PaymentIntervalDays intervalDays,
        NumberOfPayments numberOfPayments) {

    public CustomerPaymentMethod {
        // Compact constructor intentionally empty. See ADR-007.
    }

    /**
     * Validated creation from external input (DTO → Domain). Inner VOs
     * MUST be already validated by their own factories.
     *
     * @param paymentMethod    the customer's payment-method name
     * @param paymentDays      fixed payment days within the month (nullable)
     * @param intervalDays     day gap between installments (nullable)
     * @param numberOfPayments total number of installments (nullable)
     * @return a new {@code CustomerPaymentMethod}
     * @throws InvalidCustomerException when {@code paymentMethod} is {@code null}
     */
    public static CustomerPaymentMethod create(
            PaymentMethodName paymentMethod,
            PaymentDays paymentDays,
            PaymentIntervalDays intervalDays,
            NumberOfPayments numberOfPayments) {
        require(paymentMethod, "paymentMethod");
        // paymentDays, intervalDays and numberOfPayments are optional;
        // null is a valid customer state for each, independently.
        return new CustomerPaymentMethod(paymentMethod, paymentDays, intervalDays, numberOfPayments);
    }

    private static <T> T require(T value, String fieldName) {
        if (value == null) {
            throw new InvalidCustomerException(fieldName);
        }
        return value;
    }
}
