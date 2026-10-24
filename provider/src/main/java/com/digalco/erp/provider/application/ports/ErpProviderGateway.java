package com.digalco.erp.provider.application.ports;

import com.digalco.erp.provider.domain.entities.Provider;
import com.digalco.erp.shared.domain.valueobjects.identity.Code;
import com.digalco.erp.shared.infrastructure.erp.projection.PaymentMethodProjection;
import com.digalco.erp.shared.infrastructure.erp.projection.PostalCodeProjection;
import com.digalco.erp.shared.result.Result;

import java.util.Optional;

public interface ErpProviderGateway {

    Optional<Provider> findByCode(Code code);

    Result<Provider, TechnicalError> save(
            Provider provider,
            PaymentMethodProjection paymentMethodProjection,
            PostalCodeProjection postalProjection);
}
