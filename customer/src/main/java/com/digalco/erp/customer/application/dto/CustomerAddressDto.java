package com.digalco.erp.customer.application.dto;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Dirección de facturación del cliente: tipo y nombre de la vía, número,
 * piso, letra, población, código postal y país de la dirección.
 */
@Schema(description = "Dirección postal del cliente (actualmente la de facturación; si en el futuro hay dirección de envío separada, se modelará como un segundo DTO anidado).")
public record CustomerAddressDto(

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

        @Schema(description = "Código ISO del país de la dirección postal en formato alfa-2 (mayúsculas). Puede diferir del país fiscal del cliente (identification.countryCode).", example = "ES")
        String addressCountryCode
) {

    /**
     * Builds a DTO from a domain {@link com.digalco.erp.customer.domain.valueobjects.CustomerAddress}.
     * Returns {@code null} when the address itself is {@code null} (the
     * address is optional at the aggregate level); otherwise unwraps
     * every inner VO to its primitive form. Optional sub-VOs contribute
     * {@code null} when absent; the ISO country code is upper-cased via
     * {@link com.digalco.erp.shared.domain.valueobjects.Country#code()}.
     *
     * @param address the domain address (nullable)
     * @return a new {@code CustomerAddressDto}, or {@code null} when the
     *         address is {@code null}
     */
    public static CustomerAddressDto from(com.digalco.erp.customer.domain.valueobjects.CustomerAddress address) {
        if (address == null) {
            return null;
        }
        return new CustomerAddressDto(
                address.streetType() == null ? null : address.streetType().value(),
                address.streetName().value(),
                address.streetNumber() == null ? null : address.streetNumber().value(),
                address.floor() == null ? null : address.floor().value(),
                address.apartment() == null ? null : address.apartment().value(),
                address.city().value(),
                address.postalCode().value(),
                address.countryCode().code()
        );
    }
}
