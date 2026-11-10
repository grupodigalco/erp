package com.digalco.erp.provider.application.ports;

import com.digalco.erp.provider.domain.entities.Provider;
import com.digalco.erp.shared.application.ports.TechnicalError;
import com.digalco.erp.shared.application.projection.PaymentMethodProjection;
import com.digalco.erp.shared.application.projection.PostalCodeProjection;
import com.digalco.erp.shared.result.Result;

public interface ErpProviderGateway {

    Result<Provider, TechnicalError> save(
            Provider provider,
            PaymentMethodProjection paymentMethodProjection,
            PostalCodeProjection postalProjection);
}
