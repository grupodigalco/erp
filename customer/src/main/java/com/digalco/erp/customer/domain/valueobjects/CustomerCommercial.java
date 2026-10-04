package com.digalco.erp.customer.domain.valueobjects;

import com.digalco.erp.shared.domain.valueobjects.AgentName;
import com.digalco.erp.shared.domain.valueobjects.BillingType;
import com.digalco.erp.shared.domain.valueobjects.ShippingServiceName;
import com.digalco.erp.shared.domain.valueobjects.TransportType;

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