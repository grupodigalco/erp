package com.digalco.erp.provider.application.mapper;

import com.digalco.erp.provider.application.dto.ProviderAddressDto;
import com.digalco.erp.provider.application.dto.ProviderCommercialDto;
import com.digalco.erp.provider.application.dto.ProviderContactDto;
import com.digalco.erp.provider.application.dto.ProviderDto;
import com.digalco.erp.provider.application.dto.ProviderIdentificationDto;
import com.digalco.erp.provider.application.dto.ProviderPaymentMethodDto;
import com.digalco.erp.provider.domain.entities.Provider;
import com.digalco.erp.provider.domain.valueobjects.IsoStatus;
import com.digalco.erp.provider.domain.valueobjects.ProviderType;
import com.digalco.erp.shared.application.dto.CountryDto;
import com.digalco.erp.shared.domain.valueobjects.address.ResidenceType;
import com.digalco.erp.shared.domain.valueobjects.identity.IdentificationType;
import com.digalco.erp.shared.domain.valueobjects.person.PersonType;
import com.digalco.erp.shared.domain.valueobjects.shipping.TransportType;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("ProviderDtoMapper (facade smoke)")
class ProviderDtoMapperTest {

    private static ProviderIdentificationDto idDto() {
        return new ProviderIdentificationDto(
                1, new CountryDto("es", "España"), ResidenceType.SPAIN,
                "12345678E", IdentificationType.NIF_CIF_NIE, PersonType.LEGAL,
                "R1", new BigDecimal("15.00"), false,
                "Acme S.L.", "Acme");
    }

    private static ProviderCommercialDto commercialDto() {
        return new ProviderCommercialDto(
                ProviderType.PROVIDER, IsoStatus.NONE, "Zoca",
                TransportType.PAID, "Servicio Normal", "EUR");
    }

    private static ProviderPaymentMethodDto paymentMethodDto() {
        return new ProviderPaymentMethodDto("Recibo 30 días", List.of(15, 30), null, null);
    }

    private static ProviderAddressDto addressDto() {
        return new ProviderAddressDto(
                "CL", "Río Condomiñas", "6", "4º", "E",
                "A Coruña", "15010", "A Coruña", new CountryDto("es", "España"));
    }

    private static ProviderContactDto contactDto() {
        return new ProviderContactDto("+34", "981123456",
                "u" + "@" + "example.com", "Juan", "Pérez");
    }

    private static ProviderDto happyPathDto() {
        return new ProviderDto(
                idDto(), commercialDto(), paymentMethodDto(),
                addressDto(), contactDto(),
                LocalDateTime.of(2024, 1, 15, 9, 30),
                "VIP", true);
    }

    @Test
    @DisplayName("facade.toDomain(dto) delegates to dto.toDomain() — happy path round-trip")
    void facadeToDomain_wires() {
        ProviderDto dto = happyPathDto();
        Provider p = ProviderDtoMapper.toDomain(dto);
        assertThat(p.identification().legalName().value()).isEqualTo("Acme S.L.");
        assertThat(p.commercial().currency().name()).isEqualTo("EUR");
    }

    @Test
    @DisplayName("facade.toDto(provider) composes from each sub-DTO.from(domain)")
    void facadeToDto_composes() {
        Provider p = ProviderDtoMapper.toDomain(happyPathDto());
        ProviderDto out = ProviderDtoMapper.toDto(p);
        assertThat(out.commercial().currencyCode()).isEqualTo("EUR");
        assertThat(out.notes()).isEqualTo("VIP");
        assertThat(out.active()).isTrue();
    }

    @Test
    @DisplayName("facade round-trip preserves scalar fields end-to-end (notes/active)")
    void facadeRoundTrip_preservesScalars() {
        Provider p = ProviderDtoMapper.toDomain(happyPathDto());
        ProviderDto roundTripped = ProviderDtoMapper.toDto(p);
        assertThat(roundTripped.notes()).isEqualTo("VIP");
        assertThat(roundTripped.active()).isTrue();
        assertThat(roundTripped.registrationDate())
                .isEqualTo(LocalDateTime.of(2024, 1, 15, 9, 30));
    }

    @Test
    @DisplayName("null sub-VO (billingAddress) on the aggregate flows back as null in the DTO — cascading read path")
    void facadeToDto_nullBillingAddress_cascadesToNull() {
        ProviderDto dtoWithNullBilling = new ProviderDto(
                idDto(), commercialDto(), paymentMethodDto(),
                null, contactDto(),
                LocalDateTime.of(2024, 1, 15, 9, 30),
                "VIP", true);
        Provider p = ProviderDtoMapper.toDomain(dtoWithNullBilling);
        ProviderDto out = ProviderDtoMapper.toDto(p);
        assertThat(out.billingAddress()).isNull();
        assertThat(out.contact()).isNotNull();
    }
}
