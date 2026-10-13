package com.digalco.erp.customer.infrastructure.erp.wingest.mapper;

import com.digalco.erp.customer.domain.entities.Customer;
import com.digalco.erp.shared.domain.valueobjects.payment.Currency;
import com.digalco.erp.customer.domain.valueobjects.CustomerAddress;
import com.digalco.erp.customer.domain.valueobjects.CustomerCommercial;
import com.digalco.erp.customer.domain.valueobjects.CustomerContact;
import com.digalco.erp.customer.domain.valueobjects.CustomerIdentification;
import com.digalco.erp.customer.infrastructure.erp.wingest.entity.CustomerEntity;
import com.digalco.erp.customer.infrastructure.erp.wingest.mapper.address.AddressMapper;
import com.digalco.erp.customer.infrastructure.erp.wingest.mapper.commercial.CommercialMapper;
import com.digalco.erp.customer.infrastructure.erp.wingest.mapper.contact.ContactMapper;
import com.digalco.erp.customer.infrastructure.erp.wingest.mapper.identification.IdentificationMapper;
import com.digalco.erp.customer.infrastructure.erp.wingest.mapper.others.CurrencyColumnTranslator;
import com.digalco.erp.customer.infrastructure.erp.wingest.mapper.others.OthersMapper;
import com.digalco.erp.customer.infrastructure.erp.wingest.mapper.payment.PaymentMethodMapper;
import com.digalco.erp.shared.infrastructure.erp.projection.PostalCodeProjection;

public final class CustomerEntityMapper {

    private CustomerEntityMapper() {
    }

    public static CustomerEntity toEntity(Customer customer,
                                          String forpagCode,
                                          PostalCodeProjection postalProjection) {
        CustomerEntity entity = new CustomerEntity();
        toEntityIdentification(entity, customer.identification());
        toEntityCommercial(entity, customer.commercial(), customer.identification());
        toEntityPaymentMethod(entity, customer, forpagCode);
        toEntityContact(entity, customer.contact());
        toEntityAddress(entity, customer.billingAddress(), postalProjection, customer.identification());
        toEntityOthersFields(entity, customer);
        return entity;
    }

    public static Customer toDomain(CustomerEntity entity, PostalCodeProjection postalProjection) {
        if (entity == null) {
            return null;
        }
        Currency currency = CurrencyColumnTranslator.toDomain(entity.getPaymentMethod().getCoddiv());
        return new Customer(
                IdentificationMapper.toDomain(entity, postalProjection, entity.getCommercial().getTipcli()),
                CommercialMapper.toDomain(entity.getCommercial(), currency),
                PaymentMethodMapper.toDomain(entity.getPaymentMethod()),
                AddressMapper.toDomain(entity, postalProjection),
                ContactMapper.toDomain(entity.getContact()),
                OthersMapper.resolveRegistrationDate(entity.getOthersFields()),
                OthersMapper.resolveNotes(entity.getOthersFields()),
                !entity.getOthersFields().isBloquear());
    }

    static void toEntityIdentification(CustomerEntity entity, CustomerIdentification id) {
        IdentificationMapper.toEntity(entity, id);
    }

    static void toEntityCommercial(CustomerEntity entity,
                                   CustomerCommercial commercial,
                                   CustomerIdentification identification) {
        CommercialMapper.toEntity(entity, commercial, identification);
    }

    static void toEntityPaymentMethod(CustomerEntity entity,
                                      Customer customer,
                                      String forpagCode) {
        PaymentMethodMapper.toEntity(entity, customer.paymentMethod(), customer.commercial().currency(), forpagCode);
    }

    static void toEntityContact(CustomerEntity entity, CustomerContact contact) {
        ContactMapper.toEntity(entity, contact);
    }

    static void toEntityAddress(CustomerEntity entity,
                                CustomerAddress address,
                                PostalCodeProjection projection,
                                CustomerIdentification identification) {
        AddressMapper.toEntity(entity, address, projection, identification);
    }

    static void toEntityOthersFields(CustomerEntity entity, Customer customer) {
        OthersMapper.toEntity(entity, customer);
    }
}