package com.digalco.erp.provider.infrastructure.erp.wingest.mapper;

import com.digalco.erp.provider.domain.entities.Provider;
import com.digalco.erp.provider.infrastructure.erp.wingest.entity.ProviderEntity;
import com.digalco.erp.provider.infrastructure.erp.wingest.mapper.address.ProviderAddressMapper;
import com.digalco.erp.provider.infrastructure.erp.wingest.mapper.commercial.ProviderCommercialMapper;
import com.digalco.erp.provider.infrastructure.erp.wingest.mapper.contact.ProviderContactMapper;
import com.digalco.erp.provider.infrastructure.erp.wingest.mapper.identification.ProviderIdentificationMapper;
import com.digalco.erp.provider.infrastructure.erp.wingest.mapper.others.ProviderOthersMapper;
import com.digalco.erp.provider.infrastructure.erp.wingest.mapper.payment.ProviderCurrencyColumnTranslator;
import com.digalco.erp.provider.infrastructure.erp.wingest.mapper.payment.ProviderPaymentMethodMapper;
import com.digalco.erp.shared.domain.valueobjects.payment.Currency;
import com.digalco.erp.shared.infrastructure.erp.projection.PaymentMethodProjection;
import com.digalco.erp.shared.infrastructure.erp.projection.PostalCodeProjection;

public final class ProviderEntityMapper {

    private ProviderEntityMapper() {
    }

    public static ProviderEntity toEntity(Provider provider,
                                          PostalCodeProjection postalProjection,
                                          PaymentMethodProjection paymentProjection,
                                          Currency currency) {
        ProviderEntity entity = new ProviderEntity();
        toEntityIdentification(entity, provider.identification());
        toEntityCommercial(entity, provider.commercial());
        toEntityPaymentMethod(entity, provider, paymentProjection, currency);
        toEntityContact(entity, provider.contact());
        toEntityAddress(entity, provider.billingAddress(), postalProjection);
        toEntityOthersFields(entity, provider);
        return entity;
    }

    public static Provider toDomain(ProviderEntity entity,
                                    PostalCodeProjection postalProjection,
                                    PaymentMethodProjection paymentProjection,
                                    Currency currency) {
        if (entity == null) {
            return null;
        }
        // SRP discipline: the root is the ONLY place that crosses the
        // embeddable boundary for coddiv. The commercial sub-mapper
        // receives the resolved Currency as a parameter — it never reads
        // paymentMethod.coddiv itself.
        Currency coddivCurrency = currency == null
                ? ProviderCurrencyColumnTranslator.toDomain(entity.getPaymentMethod().getCoddiv())
                : currency;
        return new Provider(
                ProviderIdentificationMapper.toDomain(entity, postalProjection),
                ProviderCommercialMapper.toDomain(entity.getCommercial(), coddivCurrency),
                ProviderPaymentMethodMapper.toDomain(entity.getPaymentMethod()),
                ProviderAddressMapper.toDomain(entity, postalProjection),
                ProviderContactMapper.toDomain(entity.getContact()),
                ProviderOthersMapper.resolveRegistrationDate(entity.getOthersFields()),
                ProviderOthersMapper.resolveNotes(entity.getOthersFields()),
                !entity.getOthersFields().isBloquear());
    }

    static void toEntityIdentification(ProviderEntity entity,
                                       com.digalco.erp.provider.domain.valueobjects.ProviderIdentification id) {
        ProviderIdentificationMapper.toEntity(entity, id);
    }

    static void toEntityCommercial(ProviderEntity entity,
                                   com.digalco.erp.provider.domain.valueobjects.ProviderCommercial commercial) {
        ProviderCommercialMapper.toEntity(entity, commercial);
    }

    static void toEntityPaymentMethod(ProviderEntity entity,
                                      Provider provider,
                                      PaymentMethodProjection projection,
                                      Currency currency) {
        // Currency lives on commercial — the root passes it down to
        // PaymentMethodMapper so the SRP discipline holds (mirrored from
        // the customer mapper).
        ProviderPaymentMethodMapper.toEntity(
                entity,
                provider.paymentMethod(),
                projection,
                currency == null ? provider.commercial().currency() : currency);
    }

    static void toEntityContact(ProviderEntity entity,
                                 com.digalco.erp.shared.domain.valueobjects.contact.Contact contact) {
        ProviderContactMapper.toEntity(entity, contact);
    }

    static void toEntityAddress(ProviderEntity entity,
                                 com.digalco.erp.shared.domain.valueobjects.address.Address address,
                                 PostalCodeProjection projection) {
        ProviderAddressMapper.toEntity(entity, address, projection);
    }

    static void toEntityOthersFields(ProviderEntity entity, Provider provider) {
        ProviderOthersMapper.toEntity(entity, provider);
    }
}
