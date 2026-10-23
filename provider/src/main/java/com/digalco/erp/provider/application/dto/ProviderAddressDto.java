package com.digalco.erp.provider.application.dto;

import com.digalco.erp.shared.application.dto.CountryDto;
import com.digalco.erp.shared.domain.valueobjects.address.Address;
import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Dirección postal del proveedor (actualmente la de facturación; si en el futuro hay dirección de envío separada, se modelará como un segundo DTO anidado).")
public record ProviderAddressDto(

        @Schema(description = "Sigla del tipo de vía (2 caracteres: PZ = Plaza, CL = Calle, AV = Avenida, etc.)", example = "CL")
        String streetType,

        @Schema(description = "Nombre de la vía (calle, plaza, avenida, etc.)", example = "Río Condomiñas")
        String streetName,

        @Schema(description = "Número de la dirección (texto libre para permitir bis, duplicados, etc.)", example = "6")
        String streetNumber,

        @Schema(description = "Piso o planta de la dirección", example = "4º")
        String floor,

        @Schema(description = "Letra o identificador de puerta dentro del piso", example = "E")
        String apartment,

        @Schema(description = "Población o ciudad de la dirección", example = "A Coruña")
        String city,

        @Schema(description = "Código postal de la dirección. El formato depende del país (5 dígitos en España, libre en el resto); el bridge decide cómo tratarlo en función del país de la dirección.", example = "15010")
        String postalCode,

        @Schema(description = "Provincia o estado de la dirección postal. Datom es la fuente de verdad — el bridge NO deriva la provincia del código postal.", example = "A Coruña")
        String province,

        @Schema(description = "País de la dirección postal (código ISO alpha-2 + nombre). Puede diferir del país fiscal del proveedor (identification.country).", example = "ES")
        CountryDto country
) {

    public static ProviderAddressDto from(Address address) {
        if (address == null) {
            return null;
        }
        return new ProviderAddressDto(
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