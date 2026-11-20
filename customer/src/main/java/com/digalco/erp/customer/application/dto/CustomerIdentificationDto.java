package com.digalco.erp.customer.application.dto;

import com.digalco.erp.customer.domain.exception.InvalidCustomerException;
import com.digalco.erp.customer.domain.valueobjects.Activity;
import com.digalco.erp.customer.domain.valueobjects.CustomerIdentification;
import com.digalco.erp.customer.domain.valueobjects.GroupCode;
import com.digalco.erp.shared.application.dto.CountryDto;
import com.digalco.erp.shared.domain.valueobjects.identity.Code;
import com.digalco.erp.shared.domain.valueobjects.geography.Country;
import com.digalco.erp.shared.domain.valueobjects.identity.IdentificationType;
import com.digalco.erp.shared.domain.valueobjects.name.LegalName;
import com.digalco.erp.shared.domain.valueobjects.person.PersonType;
import com.digalco.erp.shared.domain.valueobjects.address.ResidenceType;
import com.digalco.erp.shared.domain.valueobjects.name.TradeName;
import com.digalco.erp.shared.domain.valueobjects.identity.VatNumber;
import com.digalco.erp.shared.domain.valueobjects.tax.VatRegime;
import com.digalco.erp.shared.domain.valueobjects.tax.WithholdingRate;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.util.List;

@Schema(description = CustomerSchemaDescriptions.CUSTOMER_IDENTIFICATION_DESC)
public record CustomerIdentificationDto(

        @Schema(description = "Código interno del cliente en Datom", example = "205")
        Integer code,

        @Schema(description = "País fiscal del cliente (código ISO alpha-2 + nombre). Obligatorio: sin él el payload está mal formado (400).")
        @NotNull
        CountryDto country,

        @Schema(description = "Tipo de residencia fiscal del cliente (SPAIN, EU, NON_EU, CANARY_ISLANDS)", example = "SPAIN")
        ResidenceType residenceType,

        @Schema(description = "Número de identificación fiscal del cliente (NIF/CIF/VAT) sin prefijo de país", example = "32659953E")
        String vatNumber,

        @Schema(description = "Tipo de documento de identificación fiscal del cliente (NIF_CIF_NIE, NIF_IVA, PASSPORT, OFFICIAL_DOCUMENT, RESIDENCE_CERTIFICATE, OTHER_DOCUMENT, NOT_CENSUSED)", example = "NIF_CIF_NIE")
        IdentificationType identificationType,

        @Schema(description = "Tipo de persona del cliente (PHYSICAL = física, LEGAL = jurídica)", example = "LEGAL")
        PersonType personType,

        @Schema(description = "Régimen de IVA del cliente en Datom: código del catálogo de regímenes (2 caracteres alfanuméricos, p. ej. R1). Se acepta con cualquier combinación de mayúsculas y minúsculas y se normaliza a mayúsculas. El mapeo al ERP Externo se resuelve en el adaptador.", example = "R1")
        String vatRegime,

        @Schema(description = "Porcentaje de retención IRPF del cliente (0.00 a 100.00, 2 decimales)", example = "0.00")
        @Digits(integer = 3, fraction = 2)
        BigDecimal withholdings,

        @Schema(description = "Indica si el cliente está sujeto a 'inversión del sujeto pasivo' (reverse charge). Define el perfil fiscal del cliente.", example = "false")
        boolean taxInvestment,

        @Schema(description = "Razón social o nombre legal del cliente (obligatorio)", example = "GRUPO DIGALCO")
        @NotNull
        String legalName,

        @Schema(description = "Nombre comercial del cliente. Si es nulo se replica el valor de legalName", example = "GRUPO DIGALCO")
        String tradeName,

        @Schema(description = "Actividades del cliente en Datom (lista abierta: 'Particular', 'Empresa', 'Organismo Público', etc.). El cliente tiene al menos una; los valores específicos se mapean en el use case al ERP Externo.", example = "[\"Distribución\"]")
        @NotEmpty
        List<String> activity,

        @Schema(description = "Código del grupo al que pertenece el cliente en Datom. Null para clientes que no pertenecen a ningún grupo. El padre de un grupo es él mismo un cliente cuyo código coincide con este atributo en sus hijos.", example = "null", nullable = true)
        Integer groupCode
) {

    public static CustomerIdentificationDto from(CustomerIdentification id) {
        return new CustomerIdentificationDto(
                id.code().value(),
                CountryDto.from(id.country()),
                id.residenceType(),
                id.vatNumber().value(),
                id.identificationType(),
                id.personType(),
                id.vatRegime() == null ? null : id.vatRegime().code(),
                id.withholdings() == null ? null : id.withholdings().value(),
                id.taxInvestment(),
                id.legalName() == null ? null : id.legalName().value(),
                id.tradeName() == null ? null : id.tradeName().value(),
                List.copyOf(id.activity().values()),
                id.groupCode() == null ? null : id.groupCode().value()
        );
    }

    public CustomerIdentification toDomain() {
        if (country == null) {
            throw new InvalidCustomerException("country");
        }
        Country fiscalCountry = Country.create(country.countryCode(), country.name());
        VatNumber vat = VatNumber.create(fiscalCountry.code(), vatNumber);
        LegalName resolvedLegalName = LegalName.create(legalName);
        TradeName resolvedTradeName = tradeName == null
                ? TradeName.create(legalName)
                : TradeName.create(tradeName);
        return CustomerIdentification.create(
                Code.create(code),
                fiscalCountry,
                residenceType,
                vat,
                identificationType,
                personType,
                VatRegime.of(vatRegime),
                WithholdingRate.of(withholdings),
                taxInvestment,
                resolvedLegalName,
                resolvedTradeName,
                activity == null ? null : Activity.create(activity),
                GroupCode.create(groupCode));
    }
}