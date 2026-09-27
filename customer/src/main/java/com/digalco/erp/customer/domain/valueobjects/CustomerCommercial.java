package com.digalco.erp.customer.domain.valueobjects;

import com.digalco.erp.shared.domain.valueobjects.BillingType;
import com.digalco.erp.shared.domain.valueobjects.TransportType;

import java.math.BigDecimal;
import java.util.List;

/**
 * Composite value object grouping the <em>bridge-policy</em> attributes of
 * a customer: invoicing cadence, payment method, fixed payment days,
 * credit risk, customer type, agent, transport type and shipping service.
 * <p>
 * These attributes have no domain invariant enforced by the bridge — they
 * are looked up or matched by name against the external ERP's tables.
 * Validation, when present, lives in the ERP Externo itself. This VO only
 * holds the values.
 *
 * @param billingType     invoicing cadence applied by the external ERP
 * @param paymentMethod   free-form name shared with the ERP Externo
 * @param paymentDays     list of fixed payment days within the month
 * @param creditRisk      authorised credit limit in euros
 * @param customerType    free-form customer type shared with the ERP Externo
 * @param agent           free-form agent name shared with the ERP Externo
 * @param transportType   who bears the transport cost
 * @param shippingService free-form shipping service name
 */
public record CustomerCommercial(
        BillingType billingType,
        String paymentMethod,
        List<Integer> paymentDays,
        BigDecimal creditRisk,
        String customerType,
        String agent,
        TransportType transportType,
        String shippingService) {

    /**
     * Canonical factory mirroring the record constructor. Reserved as a seam
     * to add orchestration logic later without breaking existing call sites.
     * <p>
     * Performs <strong>no</strong> domain validation: every field is a
     * bridge-policy value whose constraints live in the external ERP.
     *
     * @return a new {@code CustomerCommercial} holding the supplied values
     */
    public static CustomerCommercial create(
            BillingType billingType,
            String paymentMethod,
            List<Integer> paymentDays,
            BigDecimal creditRisk,
            String customerType,
            String agent,
            TransportType transportType,
            String shippingService) {
        return new CustomerCommercial(
                billingType, paymentMethod, paymentDays, creditRisk,
                customerType, agent, transportType, shippingService);
    }
}