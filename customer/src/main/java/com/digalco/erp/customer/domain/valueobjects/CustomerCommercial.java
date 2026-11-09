package com.digalco.erp.customer.domain.valueobjects;

import com.digalco.erp.customer.domain.exception.InvalidCustomerException;
import com.digalco.erp.shared.domain.valueobjects.money.Currency;
import com.digalco.erp.shared.domain.valueobjects.name.AgentName;
import com.digalco.erp.shared.domain.valueobjects.payment.BillingType;
import com.digalco.erp.shared.domain.valueobjects.shipping.ShippingServiceName;
import com.digalco.erp.shared.domain.valueobjects.shipping.TransportType;

public record CustomerCommercial(
        BillingType billingType,
        CreditRisk creditRisk,
        CustomerTypeName customerType,
        AgentName agent,
        TransportType transportType,
        ShippingServiceName shippingService,
        Currency currency) {

    public CustomerCommercial {
        // Compact constructor intentionally empty. See ADR-007.
    }

    public static CustomerCommercial create(
            BillingType billingType,
            CreditRisk creditRisk,
            CustomerTypeName customerType,
            AgentName agent,
            TransportType transportType,
            ShippingServiceName shippingService,
            Currency currency) {
        // Only the fields the ERP write path has no fallback for are required: TIPFAC, RIECON
        // and CODDIV. The remaining ones are derived by the Wingest mappers (TIPCLI, CODREP, TIPPOR).
        require(billingType, "billingType");
        require(creditRisk, "creditRisk");
        require(currency, "currency");
        return new CustomerCommercial(
                billingType, creditRisk, customerType, agent,
                transportType, shippingService, currency);
    }

    private static <T> T require(T value, String fieldName) {
        if (value == null) {
            throw new InvalidCustomerException(fieldName);
        }
        return value;
    }
}
