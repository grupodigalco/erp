package com.digalco.erp.customer.application.mapper;

import com.digalco.erp.customer.application.dto.CustomerAddressDto;
import com.digalco.erp.customer.application.dto.CustomerCommercialDto;
import com.digalco.erp.customer.application.dto.CustomerContactDto;
import com.digalco.erp.customer.application.dto.CustomerDto;
import com.digalco.erp.customer.application.dto.CustomerIdentificationDto;
import com.digalco.erp.customer.application.dto.CustomerPaymentMethodDto;
import com.digalco.erp.customer.domain.entities.Customer;
import com.digalco.erp.shared.application.dto.CountryDto;
import com.digalco.erp.shared.domain.valueobjects.payment.BillingType;
import com.digalco.erp.shared.domain.valueobjects.identity.IdentificationType;
import com.digalco.erp.shared.domain.valueobjects.person.PersonType;
import com.digalco.erp.shared.domain.valueobjects.address.ResidenceType;
import com.digalco.erp.shared.domain.valueobjects.shipping.TransportType;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("CustomerDtoMapper (facade smoke)")
class CustomerDtoMapperTest {

    private static CustomerDto happyPathDto() {
        return new CustomerDto(
                new CustomerIdentificationDto(
                        1, new CountryDto("ES", "España"), ResidenceType.SPAIN, "12345678E",
                        IdentificationType.NIF_CIF_NIE, PersonType.LEGAL,
                        "R1", new BigDecimal("15.00"),
                        false,
                        "Acme S.L.", "Acme", List.of("Empresa"),
                        null),
                new CustomerCommercialDto(
                        BillingType.MONTHLY, new BigDecimal("1500.00"),
                        "Cliente Final", "Zoca", TransportType.PAID,
                        "Servicio Normal", "EUR"),
                new CustomerPaymentMethodDto("Recibo 30 días", List.of(15, 30), null, null),
                new CustomerAddressDto(
                        "CL", "Río", "6", null, null,
                        "A Coruña", "15010", "A Coruña", new CountryDto("ES", "España")),
                new CustomerContactDto("+34", "981123456", "u" + "@" + "example.com", "Juan", "Pérez"),
                LocalDateTime.of(2024, 1, 15, 9, 30),
                "VIP", true);
    }

    @Test
    @DisplayName("facade.toDomain(dto) delegates to dto.toDomain() — happy path round-trip")
    void facadeToDomain_wires() {
        CustomerDto dto = happyPathDto();
        Customer c = CustomerDtoMapper.toDomain(dto);
        assertThat(c.identification().legalName().value()).isEqualTo("Acme S.L.");
        assertThat(c.commercial().currency().name()).isEqualTo("EUR");
    }

    @Test
    @DisplayName("facade.toDto(customer) composes from each sub-DTO.from(domain)")
    void facadeToDto_composes() {
        Customer c = CustomerDtoMapper.toDomain(happyPathDto());
        CustomerDto out = CustomerDtoMapper.toDto(c);
        assertThat(out.commercial().currencyCode()).isEqualTo("EUR");
        assertThat(out.notes()).isEqualTo("VIP");
    }

    @Test
    @DisplayName("facade round-trip preserves the currency field end-to-end (JPY still rejected through the full path)")
    void facadeRejectsJpy_endToEnd() {
        CustomerDto dto = new CustomerDto(
                new CustomerIdentificationDto(
                        1, new CountryDto("ES", "España"), ResidenceType.SPAIN, "12345678E",
                        IdentificationType.NIF_CIF_NIE, PersonType.LEGAL,
                        "R1", new BigDecimal("15.00"),
                        false,
                        "Acme S.L.", "Acme", List.of("Empresa"),
                        null),
                new CustomerCommercialDto(
                        BillingType.MONTHLY, new BigDecimal("1500.00"),
                        "Cliente Final", "Zoca", TransportType.PAID,
                        "Servicio Normal", "JPY"),
                new CustomerPaymentMethodDto("Recibo 30 días", List.of(15, 30), null, null),
                new CustomerAddressDto(
                        "CL", "Río", "6", null, null,
                        "A Coruña", "15010", "A Coruña", new CountryDto("ES", "España")),
                new CustomerContactDto("+34", "981123456", "u" + "@" + "example.com", "Juan", "Pérez"),
                LocalDateTime.of(2024, 1, 15, 9, 30),
                "VIP", true);
        assertThatThrownBy(() -> CustomerDtoMapper.toDomain(dto))
                .isInstanceOf(com.digalco.erp.shared.domain.valueobjects.payment.InvalidCurrencyException.class)
                .hasMessageContaining("JPY");
    }
}
