package com.digalco.erp.customer.application.usecase;

import com.digalco.erp.customer.application.dto.CustomerAddressDto;
import com.digalco.erp.customer.application.dto.CustomerCommercialDto;
import com.digalco.erp.customer.application.dto.CustomerContactDto;
import com.digalco.erp.customer.application.dto.CustomerDto;
import com.digalco.erp.customer.application.dto.CustomerIdentificationDto;
import com.digalco.erp.customer.application.dto.CustomerPaymentMethodDto;
import com.digalco.erp.customer.domain.entities.Customer;
import com.digalco.erp.customer.domain.valueobjects.CreditRisk;
import com.digalco.erp.customer.domain.valueobjects.CustomerAddress;
import com.digalco.erp.customer.domain.valueobjects.CustomerCommercial;
import com.digalco.erp.customer.domain.valueobjects.CustomerContact;
import com.digalco.erp.customer.domain.valueobjects.CustomerIdentification;
import com.digalco.erp.customer.domain.valueobjects.CustomerPaymentMethod;
import com.digalco.erp.customer.domain.valueobjects.CustomerTypeName;
import com.digalco.erp.customer.domain.valueobjects.RegistrationDate;
import com.digalco.erp.customer.domain.valueobjects.VatRegime;
import com.digalco.erp.shared.domain.valueobjects.Code;
import com.digalco.erp.shared.domain.valueobjects.Country;
import com.digalco.erp.shared.domain.valueobjects.CountryCode;
import com.digalco.erp.shared.domain.valueobjects.DateTime;
import com.digalco.erp.shared.domain.valueobjects.LegalName;
import com.digalco.erp.shared.domain.valueobjects.PhoneNumber;
import com.digalco.erp.shared.domain.valueobjects.Province;
import com.digalco.erp.shared.domain.valueobjects.TradeName;
import com.digalco.erp.shared.domain.valueobjects.VatNumber;
import com.digalco.erp.shared.domain.valueobjects.WithholdingRate;

public final class CustomerMapper {

    private CustomerMapper() {
    }

    public static Customer toDomain(CustomerDto dto) {
        var idDto = dto.identification();
        Country fiscalCountry = Country.create(idDto.country().countryCode(), idDto.country().name());
        VatNumber vat = VatNumber.create(fiscalCountry.code(), idDto.vatNumber());
        LegalName legalName = LegalName.create(idDto.legalName());
        TradeName tradeName = idDto.tradeName() == null
                ? TradeName.create(idDto.legalName())
                : TradeName.create(idDto.tradeName());

        CustomerIdentification identification = CustomerIdentification.create(
                Code.create(idDto.code()),
                fiscalCountry,
                idDto.residenceType(),
                vat,
                idDto.identificationType(),
                idDto.personType(),
                VatRegime.of(idDto.vatRegime()),
                WithholdingRate.of(idDto.withholdings()),
                idDto.taxInvestment(),
                legalName,
                tradeName,
                idDto.activity() == null ? null : com.digalco.erp.customer.domain.valueobjects.Activity.of(idDto.activity()),
                com.digalco.erp.customer.domain.valueobjects.GroupCode.of(idDto.groupCode()));

        var cDto = dto.commercial();
        com.digalco.erp.customer.domain.valueobjects.Currency currency =
                cDto.currency() == null
                        ? com.digalco.erp.customer.domain.valueobjects.Currency.EUR
                        : cDto.currency();
        CustomerCommercial commercial = CustomerCommercial.create(
                cDto.billingType(),
                CreditRisk.of(cDto.creditRisk()),
                CustomerTypeName.create(cDto.customerType()),
                com.digalco.erp.shared.domain.valueobjects.AgentName.create(cDto.agent()),
                cDto.transportType(),
                com.digalco.erp.shared.domain.valueobjects.ShippingServiceName.create(cDto.shippingService()),
                currency);

        var pmDto = dto.paymentMethod();
        CustomerPaymentMethod paymentMethod = CustomerPaymentMethod.create(
                com.digalco.erp.shared.domain.valueobjects.PaymentMethodName.create(pmDto.paymentMethod()),
                com.digalco.erp.shared.domain.valueobjects.PaymentDays.of(pmDto.paymentDays()),
                pmDto.intervalDays() == null
                        ? null
                        : com.digalco.erp.shared.domain.valueobjects.PaymentIntervalDays.create(pmDto.intervalDays()),
                pmDto.numberOfPayments() == null
                        ? null
                        : com.digalco.erp.shared.domain.valueobjects.NumberOfPayments.create(pmDto.numberOfPayments()));

        var aDto = dto.billingAddress();
        CustomerAddress billingAddress = aDto == null
                ? null
                : CustomerAddress.create(
                        aDto.streetType(),
                        aDto.streetName(),
                        aDto.streetNumber(),
                        aDto.floor(),
                        aDto.apartment(),
                        aDto.city(),
                        aDto.postalCode(),
                        aDto.province(),
                        aDto.country().countryCode(),
                        aDto.country().name());

        var ctDto = dto.contact();
        CustomerContact contact = ctDto == null
                ? null
                : CustomerContact.create(
                        PhoneNumber.create(ctDto.phonePrefix(), ctDto.phoneNumber()),
                        com.digalco.erp.shared.domain.valueobjects.Email.create(ctDto.email()),
                        com.digalco.erp.shared.domain.valueobjects.ContactPersonFirstName.create(ctDto.contactPersonFirstName()),
                        com.digalco.erp.shared.domain.valueobjects.ContactPersonLastName.create(ctDto.contactPersonLastName()));

        return Customer.create(
                identification,
                commercial,
                paymentMethod,
                billingAddress,
                contact,
                RegistrationDate.of(DateTime.of(dto.registrationDate())),
                dto.notes(),
                dto.active());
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