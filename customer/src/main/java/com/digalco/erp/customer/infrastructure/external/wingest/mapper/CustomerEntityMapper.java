package com.digalco.erp.customer.infrastructure.external.wingest.mapper;

import com.digalco.erp.customer.domain.entities.Customer;
import com.digalco.erp.customer.domain.valueobjects.CustomerAddress;
import com.digalco.erp.customer.domain.valueobjects.CustomerCommercial;
import com.digalco.erp.customer.domain.valueobjects.CustomerContact;
import com.digalco.erp.customer.domain.valueobjects.CustomerIdentification;
import com.digalco.erp.customer.domain.valueobjects.CustomerPaymentMethod;
import com.digalco.erp.customer.domain.valueobjects.CustomerTypeName;
import com.digalco.erp.customer.domain.valueobjects.GroupCode;
import com.digalco.erp.customer.domain.valueobjects.VatRegime;
import com.digalco.erp.customer.infrastructure.external.wingest.mapper.address.AddressMapper;
import com.digalco.erp.customer.infrastructure.external.wingest.mapper.commercial.CommercialMapper;
import com.digalco.erp.customer.infrastructure.external.wingest.mapper.contact.ContactMapper;
import com.digalco.erp.customer.infrastructure.external.wingest.entity.CustomerEntity;
import com.digalco.erp.customer.infrastructure.external.wingest.mapper.identification.CifColumnTranslator;
import com.digalco.erp.customer.infrastructure.external.wingest.mapper.identification.CountryColumnResolver;
import com.digalco.erp.customer.infrastructure.external.wingest.mapper.identification.GroupCodeColumnTranslator;
import com.digalco.erp.customer.infrastructure.external.wingest.mapper.identification.IdentificationMapper;
import com.digalco.erp.customer.infrastructure.external.wingest.mapper.identification.ResidenceTypeColumnTranslator;
import com.digalco.erp.customer.infrastructure.external.wingest.mapper.identification.VatRegimeColumnTranslator;
import com.digalco.erp.customer.infrastructure.external.wingest.mapper.identification.WithholdingRateColumnTranslator;
import com.digalco.erp.customer.infrastructure.external.wingest.mapper.others.OthersMapper;
import com.digalco.erp.customer.infrastructure.external.wingest.mapper.payment.PaymentMethodMapper;
import com.digalco.erp.shared.domain.valueobjects.CountryCode;
import com.digalco.erp.shared.domain.valueobjects.WithholdingRate;
import com.digalco.erp.shared.infrastructure.external.projection.PostalCodeProjection;

public final class CustomerEntityMapper {

    public static final int CIF_MAX = CifColumnTranslator.CIF_MAX;

    private CustomerEntityMapper() {
    }

    public static CustomerEntity toEntity(Customer customer,
                                          String forpagCode,
                                          PostalCodeProjection postalProjection) {
        CustomerEntity entity = new CustomerEntity();
        applyIdentification(entity, customer.identification());
        applyCommercial(entity, customer.commercial(), customer.identification());
        applyPaymentMethod(entity, customer, forpagCode);
        applyContact(entity, customer.contact());
        applyAddress(entity, customer.billingAddress(), postalProjection, customer.identification());
        applyOthersFields(entity, customer);
        return entity;
    }

    public static Customer toDomain(CustomerEntity entity, PostalCodeProjection postalProjection) {
        if (entity == null) {
            return null;
        }
        return new Customer(
                IdentificationMapper.toDomain(entity, postalProjection),
                CommercialMapper.toDomain(entity.getCommercial()),
                PaymentMethodMapper.toDomain(entity.getPaymentMethod()),
                AddressMapper.toDomain(entity, postalProjection),
                ContactMapper.toDomain(entity.getContact()),
                OthersMapper.resolveRegistrationDate(entity.getOthersFields()),
                OthersMapper.resolveNotes(entity.getOthersFields()),
                !entity.getOthersFields().isBloquear());
    }

    static void applyIdentification(CustomerEntity entity, CustomerIdentification id) {
        IdentificationMapper.toEntity(entity, id);
    }

    static void applyCommercial(CustomerEntity entity,
                                CustomerCommercial commercial,
                                CustomerIdentification identification) {
        CommercialMapper.toEntity(entity, commercial, identification);
    }

    static void applyPaymentMethod(CustomerEntity entity,
                                    Customer customer,
                                    String forpagCode) {
        PaymentMethodMapper.toEntity(entity, customer.paymentMethod(), forpagCode);
    }

    static void applyContact(CustomerEntity entity, CustomerContact contact) {
        ContactMapper.toEntity(entity, contact);
    }

    static void applyAddress(CustomerEntity entity,
                             CustomerAddress address,
                             PostalCodeProjection projection,
                             CustomerIdentification identification) {
        AddressMapper.toEntity(entity, address, projection, identification);
    }

    static void applyOthersFields(CustomerEntity entity, Customer customer) {
        OthersMapper.toEntity(entity, customer);
    }

    public static String resolveCif(CustomerIdentification id) {
        return CifColumnTranslator.toColumn(id);
    }

    public static CountryCode resolveCountryCode(CustomerEntity entity) {
        return CountryColumnResolver.resolveCountryCode(entity);
    }

    static String resolveTipcli(CustomerTypeName type, CustomerIdentification id) {
        return CommercialMapper.resolveTipcli(type, id);
    }

    static String resolveTipivacli(VatRegime vatRegime) {
        return VatRegimeColumnTranslator.toColumn(vatRegime);
    }

    static boolean resolveTaxInvestment(CustomerEntity entity) {
        return IdentificationMapper.resolveTaxInvestment(entity);
    }

    static String resolveCoddiv(com.digalco.erp.customer.domain.valueobjects.Currency currency) {
        return OthersMapper.resolveCoddiv(currency);
    }

    static GroupCode resolveGroupCode(String codter) {
        return GroupCodeColumnTranslator.toDomain(codter);
    }

    static VatRegime resolveVatRegime(String regiva) {
        return VatRegimeColumnTranslator.toDomain(regiva);
    }

    static WithholdingRate resolveWithholdings(java.math.BigDecimal tanirpf) {
        return WithholdingRateColumnTranslator.toDomain(tanirpf);
    }
}