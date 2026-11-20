package com.digalco.erp.customer.application.dto;

import com.digalco.erp.customer.domain.exception.InvalidCustomerException;
import com.digalco.erp.shared.domain.valueobjects.address.Address;
import com.digalco.erp.shared.application.dto.CountryDto;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;

@Schema(description = "Dirección postal del cliente (actualmente la de facturación; si en el futuro hay dirección de envío separada, se modelará como un segundo DTO anidado).")
public record CustomerAddressDto(

        @Schema(description = "Sigla del tipo de vía (2 caracteres: PZ = Plaza, CL = Calle, AV = Avenida, etc.)", example = "PZ")
        String streetType,

        @Schema(description = "Nombre de la vía (calle, plaza, avenida, etc.)", example = "ALCALDE JOSÉ NAYA")
        String streetName,

        @Schema(description = "Número de la dirección (texto libre para permitir bis, duplicados, etc.)", example = "7")
        String streetNumber,

        @Schema(description = "Piso o planta de la dirección", example = "4º")
        String floor,

        @Schema(description = "Letra o identificador de puerta dentro del piso", example = "E")
        String apartment,

        @Schema(description = "Población o ciudad de la dirección", example = "ARTEIXO")
        String city,

        @Schema(description = "Código postal de la dirección. El formato depende del país (5 dígitos en España, libre en el resto); el bridge decide cómo tratarlo en función del país de la dirección.", example = "15690")
        String postalCode,

        @Schema(description = "Provincia o estado de la dirección postal. Datom es la fuente de verdad — el bridge NO deriva la provincia del código postal.", example = "CORUÑA, A")
        String province,

        @Schema(description = "País de la dirección postal (código ISO alpha-2 + nombre). Puede diferir del país fiscal del cliente (identification.country). Obligatorio cuando se envía la dirección: sin él el payload está mal formado (400).", example = "{\"countryCode\":\"ES\",\"name\":\"España\"}")
        @NotNull
        CountryDto country
) {

    public static CustomerAddressDto from(Address address) {
        if (address == null) {
            return null;
        }
        return new CustomerAddressDto(
                address.streetType() == null ? null : address.streetType().value(),
                address.streetName() == null ? null : address.streetName().value(),
                address.streetNumber() == null ? null : address.streetNumber().value(),
                address.floor() == null ? null : address.floor().value(),
                address.apartment() == null ? null : address.apartment().value(),
                address.city() == null ? null : address.city().value(),
                address.postalCode() == null ? null : address.postalCode().value(),
                address.province() == null ? null : address.province().value(),
                CountryDto.from(address.country())
        );
    }

    public Address toDomain() {
        if (country == null) {
            throw new InvalidCustomerException("billingAddress.country");
        }
        return Address.create(
                streetType,
                streetName,
                streetNumber,
                floor,
                apartment,
                city,
                postalCode,
                province,
                country.countryCode(),
                country.name());
    }
}