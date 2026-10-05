package com.digalco.erp.customer.application.mapper;

import com.digalco.erp.customer.application.dto.CustomerAddressDto;
import com.digalco.erp.customer.application.dto.CustomerCommercialDto;
import com.digalco.erp.customer.application.dto.CustomerContactDto;
import com.digalco.erp.customer.application.dto.CustomerDto;
import com.digalco.erp.customer.application.dto.CustomerIdentificationDto;
import com.digalco.erp.customer.application.dto.CustomerPaymentMethodDto;
import com.digalco.erp.customer.domain.entities.Customer;

public final class CustomerDtoMapper {

    private CustomerDtoMapper() {
    }

    public static Customer toDomain(CustomerDto dto) {
        return dto.toDomain();
    }

    public static CustomerDto toDto(Customer customer) {
        return new CustomerDto(
                CustomerIdentificationDto.from(customer.identification()),
                CustomerCommercialDto.from(customer.commercial()),
                CustomerPaymentMethodDto.from(customer.paymentMethod()),
                CustomerAddressDto.from(customer.billingAddress()),
                CustomerContactDto.from(customer.contact()),
                customer.registrationDate() == null
                        ? null
                        : customer.registrationDate().dateTime().value(),
                customer.notes(),
                customer.active()
        );
    }
}
