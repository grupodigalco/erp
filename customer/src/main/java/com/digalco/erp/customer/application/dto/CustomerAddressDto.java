package com.digalco.erp.customer.application.dto;

import com.digalco.erp.shared.application.dto.CountryDto;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Dirección postal del cliente (actualmente la de facturación; si en el
 * futuro hay dirección de envío separada, se modelará como un segundo DTO
 * anidado): tipo y nombre de la vía, número, piso, letra, población,
 * código postal, provincia y país de la dirección.
 *
 * <p><strong>Wire contract:</strong> Datom sends the province as part of
 * the address payload. The province is the source of truth from Datom's
 * side — the bridge does NOT derive it from the postal code. The
 * downstream ERP may or may not have a dedicated province column; for
 * adapters that fold it into the postal code internally (e.g. Wingest's
 * {@code poblacio.PROV}), the adapter handles the encoding. The
 * {@code obsint} JSON snapshot (read by the invoice JasperReports
 * template) takes the province verbatim from the domain
 * {@link com.digalco.erp.customer.domain.valueobjects.CustomerAddress}.</p>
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

        @Schema(description = "Provincia o estado de la dirección postal. Datom es la fuente de verdad — el bridge NO deriva la provincia del código postal.", example = "A Coruña")
        String province,

        @Schema(description = "País de la dirección postal (código ISO alpha-2 + nombre). Puede diferir del país fiscal del cliente (identification.country).", example = "ES")
        CountryDto country
) {

    /**
     * Builds a DTO from a domain
     * {@link com.digalco.erp.customer.domain.valueobjects.CustomerAddress}.
     * Returns {@code null} when the address itself is {@code null} (the
     * address is optional at the aggregate level); otherwise unwraps
     * every inner VO to its primitive form. The
     * {@link com.digalco.erp.shared.domain.valueobjects.Province} is
     * unwrapped via {@code province.value()} (the DTO carries the
     * province as a primitive {@code String}; the domain VO carries the
     * non-null invariant). The {@link com.digalco.erp.shared.domain.valueobjects.Country}
     * is wrapped via {@link CountryDto#from(com.digalco.erp.shared.domain.valueobjects.Country)}.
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
                address.province() == null ? null : address.province().value(),
                CountryDto.from(address.country())
        );
    }
}