package com.digalco.erp.customer.infrastructure.erp.wingest.mapper.commercial;

import com.digalco.erp.customer.domain.valueobjects.CreditRisk;
import com.digalco.erp.shared.domain.valueobjects.money.Currency;
import com.digalco.erp.customer.domain.valueobjects.CustomerCommercial;
import com.digalco.erp.customer.domain.valueobjects.CustomerIdentification;
import com.digalco.erp.customer.domain.valueobjects.CustomerTypeName;
import com.digalco.erp.customer.infrastructure.erp.wingest.entity.CustomerEntity;
import com.digalco.erp.customer.infrastructure.erp.wingest.entity.CustomerEntityCommercial;
import com.digalco.erp.shared.domain.valueobjects.name.AgentName;
import com.digalco.erp.shared.domain.valueobjects.shipping.ShippingServiceName;
import com.digalco.erp.shared.infrastructure.erp.mapping.MappingUtils;
import com.digalco.erp.shared.infrastructure.erp.wingest.commercial.AgentColumnTranslator;
import com.digalco.erp.shared.infrastructure.erp.wingest.commercial.BillingTypeColumnTranslator;
import com.digalco.erp.shared.infrastructure.erp.wingest.commercial.CommercialReadDefaults;

public final class CommercialMapper {

    private CommercialMapper() {
    }

    public static void toEntity(CustomerEntity entity,
                                CustomerCommercial commercial,
                                CustomerIdentification identification) {
        CustomerEntityCommercial w = entity.getCommercial();
        w.setTipfac(BillingTypeColumnTranslator.toColumn(commercial.billingType()));
        w.setRiecon(commercial.creditRisk().amount());
        w.setConrie(commercial.creditRisk().amount().signum() > 0);
        w.setTippor(TipporColumnResolver.resolve(commercial.transportType(), commercial.shippingService()));
        w.setCodrep(AgentColumnTranslator.toColumn(commercial.agent()));
        w.setTipcli(TipcliColumnResolver.resolve(commercial.customerType(), identification));
    }

    public static CustomerCommercial toDomain(CustomerEntityCommercial commercial, Currency currency) {
        return new CustomerCommercial(
                CommercialReadDefaults.DEFAULT_BILLING_TYPE,
                commercial.getRiecon() != null ? new CreditRisk(commercial.getRiecon()) : null,
                // The read path has no ERP source for the customer type or the agent: absence is null, never an empty value object (ADR-007).
                CustomerTypeName.create(null),
                AgentName.create(null),
                CommercialReadDefaults.DEFAULT_TRANSPORT_TYPE,
                ShippingServiceName.create(MappingUtils.nullIfBlank(commercial.getTippor())),
                currency);
    }

    public static String resolveTipcli(CustomerTypeName customerType, CustomerIdentification id) {
        return TipcliColumnResolver.resolve(customerType, id);
    }
}