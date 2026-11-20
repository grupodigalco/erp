package com.digalco.erp.provider.application.dto;

import com.digalco.erp.provider.domain.valueobjects.ProviderIdentification;
import com.digalco.erp.shared.application.dto.CountryDto;
import com.digalco.erp.shared.domain.valueobjects.address.ResidenceType;
import com.digalco.erp.shared.domain.valueobjects.geography.Country;
import com.digalco.erp.shared.domain.valueobjects.identity.Code;
import com.digalco.erp.shared.domain.valueobjects.identity.IdentificationType;
import com.digalco.erp.shared.domain.valueobjects.identity.VatNumber;
import com.digalco.erp.shared.domain.valueobjects.name.LegalName;
import com.digalco.erp.shared.domain.valueobjects.name.TradeName;
import com.digalco.erp.shared.domain.valueobjects.person.PersonType;
import com.digalco.erp.shared.domain.valueobjects.tax.FinancialExpenseRate;
import com.digalco.erp.shared.domain.valueobjects.tax.VatRegime;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

@Schema(description = ProviderSchemaDescriptions.PROVIDER_IDENTIFICATION_DESC)
public record ProviderIdentificationDto(

        @Schema(description = "Código interno del proveedor en Datom", example = "3366")
        Integer code,

        @Schema(description = "País fiscal del proveedor (código ISO alpha-2 + nombre)",
                example = "{\"countryCode\":\"DE\",\"name\":\"Alemania\"}")
        CountryDto country,

        @Schema(description = "Tipo de residencia fiscal del proveedor (SPAIN, EU, NON_EU, CANARY_ISLANDS)", example = "EU")
        ResidenceType residenceType,

        @Schema(description = "Número de identificación fiscal del proveedor (NIF/CIF/VAT) sin prefijo de país", example = "146349520")
        String vatNumber,

        @Schema(description = "Tipo de documento de identificación fiscal del proveedor (NIF_CIF_NIE, NIF_IVA, PASSPORT, OFFICIAL_DOCUMENT, RESIDENCE_CERTIFICATE, OTHER_DOCUMENT, NOT_CENSUSED)", example = "NIF_CIF_NIE")
        IdentificationType identificationType,

        @Schema(description = "Tipo de persona del proveedor (PHYSICAL = física, LEGAL = jurídica)", example = "LEGAL")
        PersonType personType,

        @Schema(description = "Régimen de IVA del proveedor en Datom: código del catálogo de regímenes (2 caracteres alfanuméricos, p. ej. R1). Se acepta con cualquier combinación de mayúsculas y minúsculas y se normaliza a mayúsculas. El mapeo al ERP Externo se resuelve en el adaptador.", example = "null", nullable = true)
        String vatRegime,

        @Schema(description = "Porcentaje de gastos financieros del proveedor (0.00 a 100.00, 2 decimales)", example = "0.00")
        @Digits(integer = 3, fraction = 2)
        BigDecimal financialExpenseRate,

        @Schema(description = "Indica si el proveedor está sujeto a 'inversión del sujeto pasivo' (reverse charge)", example = "false")
        boolean taxInvestment,

        @Schema(description = "Razón social o nombre legal del proveedor (obligatorio)", example = "CHG-Meridian AG")
        @NotNull
        String legalName,

        @Schema(description = "Nombre comercial del proveedor. Si es nulo se replica el valor de legalName", example = "CHG-Meridian AG")
        String tradeName
) {

    public static ProviderIdentificationDto from(ProviderIdentification id) {
        return new ProviderIdentificationDto(
                id.code().value(),
                CountryDto.from(id.country()),
                id.residenceType(),
                id.vatNumber().value(),
                id.identificationType(),
                id.personType(),
                id.vatRegime() == null ? null : id.vatRegime().code(),
                id.financialExpenseRate() == null ? null : id.financialExpenseRate().value(),
                id.taxInvestment(),
                id.legalName() == null ? null : id.legalName().value(),
                id.tradeName() == null ? null : id.tradeName().value()
        );
    }

    public ProviderIdentification toDomain() {
        Country fiscalCountry = Country.create(country.countryCode(), country.name());
        VatNumber vat = VatNumber.create(fiscalCountry.code(), vatNumber);
        LegalName resolvedLegalName = LegalName.create(legalName);
        TradeName resolvedTradeName = tradeName == null
                ? TradeName.create(legalName)
                : TradeName.create(tradeName);
        return ProviderIdentification.create(
                Code.create(code),
                fiscalCountry,
                residenceType,
                vat,
                identificationType,
                personType,
                VatRegime.of(vatRegime),
                FinancialExpenseRate.of(financialExpenseRate),
                taxInvestment,
                resolvedLegalName,
                resolvedTradeName);
    }
}