package com.digalco.erp.customer.domain.valueobjects;

import com.digalco.erp.shared.domain.valueobjects.money.Currency;
import com.digalco.erp.shared.domain.valueobjects.name.AgentName;
import com.digalco.erp.shared.domain.valueobjects.payment.BillingType;
import com.digalco.erp.shared.domain.valueobjects.money.Currency;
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