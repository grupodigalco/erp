package com.digalco.erp.customer.domain.valueobjects;

import com.digalco.erp.shared.domain.valueobjects.AgentName;
import com.digalco.erp.shared.domain.valueobjects.BillingType;
import com.digalco.erp.shared.domain.valueobjects.ShippingServiceName;
import com.digalco.erp.shared.domain.valueobjects.TransportType;

/**
 * Composite value object grouping the <em>bridge-policy</em> attributes
 * of a customer that are NOT about how they pay: invoicing cadence,
 * credit risk, customer type, agent, transport type, shipping
 * service, and invoicing currency.
 * <p>
 * <strong>Note</strong>: the payment-method name and the optional list
 * of fixed payment days used to live here. They have been extracted
 * into {@link CustomerPaymentMethod} (now a top-level component on
 * {@code Customer}) because they form a tighter concept — "how this
 * customer pays" — and because the size of the days list is a
 * constraint of the external ERP, not of the domain. The
 * {@link CustomerPaymentMethod} VO lives at the same level as this one.
 * <p>
 * <strong>Currency</strong> is the closed ISO 4217 set the bridge
 * currently supports ({@link Currency#EUR}, {@link Currency#GBP},
 * {@link Currency#USD}). The VO is ERP-agnostic: the translation
 * between {@code Currency} and the Wingest {@code CODDIV} column
 * lives in {@code CustomerEntityMapper.resolveCoddiv}, not here.
 * <p>
 * The remaining attributes have no domain invariant — they are looked
 * up or matched by name against the external ERP's tables. Validation,
 * when present, lives in the adapter, not in the bridge. This VO only
 * holds the values.

 * <h2>Two construction paths</h2>
 *
 * <ul>
 *   <li>{@link #create(BillingType, CreditRisk, CustomerTypeName, AgentName,
 *       TransportType, ShippingServiceName, Currency)} — passes through to the
 *       canonical constructor with no aggregate-level validation.
 *       Sub-VOs are expected to be already validated.</li>
 *   <li>{@code new CustomerCommercial(...)} — unvalidated, for
 *       Entity → Domain. The canonical constructor accepts any
 *       combination of components including {@code null}. See ADR-007.</li>
 * </ul>
 *
 * <p>Only mappers may instantiate this VO.</p>
 *
 * @param billingType     invoicing cadence applied by the external ERP
 * @param creditRisk      authorised credit limit in euros
 * @param customerType    free-form customer type shared with the ERP Externo
 * @param agent           free-form agent name shared with the ERP Externo
 * @param transportType   who bears the transport cost
 * @param shippingService free-form shipping service name
 * @param currency        ISO 4217 currency code (EUR, GBP, USD); null
 *                        is tolerated on the bypass path only — the DTO
 *                        mapper always supplies a non-null value
 *                        (defaulting to EUR when Datom omits the field).
 */
public record CustomerCommercial(
        BillingType billingType,
        CreditRisk creditRisk,
        CustomerTypeName customerType,
        AgentName agent,
        TransportType transportType,
        ShippingServiceName shippingService,
        Currency currency) {

    /**
     * Pass-through factory for DTO → Domain. Performs no aggregate-level
     * validation — every sub-VO enforces its own structural invariants
     * through its own factory, and {@code CustomerMapper.toDomain(...)}
     * is the seam where those factories are invoked.
     *
     * @return a new {@code CustomerCommercial} holding the supplied values
     */
    public static CustomerCommercial create(
            BillingType billingType,
            CreditRisk creditRisk,
            CustomerTypeName customerType,
            AgentName agent,
            TransportType transportType,
            ShippingServiceName shippingService,
            Currency currency) {
        return new CustomerCommercial(
                billingType, creditRisk, customerType, agent,
                transportType, shippingService, currency);
    }
}