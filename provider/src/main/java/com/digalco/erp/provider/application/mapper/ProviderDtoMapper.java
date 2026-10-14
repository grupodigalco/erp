package com.digalco.erp.provider.application.mapper;

import com.digalco.erp.provider.application.dto.ProviderAddressDto;
import com.digalco.erp.provider.application.dto.ProviderCommercialDto;
import com.digalco.erp.provider.application.dto.ProviderContactDto;
import com.digalco.erp.provider.application.dto.ProviderDto;
import com.digalco.erp.provider.application.dto.ProviderIdentificationDto;
import com.digalco.erp.provider.application.dto.ProviderPaymentMethodDto;
import com.digalco.erp.provider.domain.entities.Provider;

public final class ProviderDtoMapper {

    private ProviderDtoMapper() {
    }

    public static Provider toDomain(ProviderDto dto) {
        return dto.toDomain();
    }

    public static ProviderDto toDto(Provider provider) {
        return new ProviderDto(
                ProviderIdentificationDto.from(provider.identification()),
                ProviderCommercialDto.from(provider.commercial()),
                ProviderPaymentMethodDto.from(provider.paymentMethod()),
                ProviderAddressDto.from(provider.billingAddress()),
                ProviderContactDto.from(provider.contact()),
                provider.registrationDate() == null
                        ? null
                        : provider.registrationDate().dateTime().value(),
                provider.notes(),
                provider.active()
        );
    }
}
