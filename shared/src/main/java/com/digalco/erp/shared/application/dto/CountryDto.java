package com.digalco.erp.shared.application.dto;

import com.digalco.erp.shared.domain.valueobjects.geography.Country;
import io.swagger.v3.oas.annotations.media.Schema;

public record CountryDto(

        @Schema(description = "Código ISO 3166-1 alpha-2 del país", example = "ES")
        String countryCode,

        @Schema(description = "Nombre del país", example = "España")
        String name
) {

    public static CountryDto from(Country country) {
        if (country == null) {
            return null;
        }
        return new CountryDto(country.code().value(), country.name());
    }
}