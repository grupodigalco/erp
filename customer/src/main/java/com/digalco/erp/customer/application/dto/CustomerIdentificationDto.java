package com.digalco.erp.customer.application.dto;

import com.digalco.erp.customer.domain.valueobjects.CustomerIdentification;
import com.digalco.erp.shared.application.dto.CountryDto;
import com.digalco.erp.shared.domain.valueobjects.IdentificationType;
import com.digalco.erp.shared.domain.valueobjects.PersonType;
import com.digalco.erp.shared.domain.valueobjects.ResidenceType;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.util.List;

/**
 * Identificación fiscal del cliente: códigos, tipo de persona, residencia
 * fiscal, régimen de IVA, retenciones, inversión del sujeto pasivo, nombres
 * legales y código de grupo al que pertenece el cliente en Datom.
 */
@Schema(description = "Identificación fiscal y nombres legales del cliente.")
public record CustomerIdentificationDto(

        @Schema(description = "Código interno del cliente en Datom", example = "1")
        Integer code,

        @Schema(description = "País fiscal del cliente (código ISO alpha-2 + nombre)")
        CountryDto country,

        @Schema(description = "Tipo de residencia fiscal del cliente (SPAIN, EU, NON_EU, CANARY_ISLANDS)", example = "SPAIN")
        ResidenceType residenceType,

        @Schema(description = "Número de identificación fiscal del cliente (NIF/CIF/VAT) sin prefijo de país", example = "12345678")
        String vatNumber,

        @Schema(description = "Tipo de documento de identificación fiscal del cliente (NIF_CIF_NIE, NIF_IVA, PASSPORT, OFFICIAL_DOCUMENT, RESIDENCE_CERTIFICATE, OTHER_DOCUMENT, NOT_CENSUSED)", example = "NIF_CIF_NIE")
        IdentificationType identificationType,

        @Schema(description = "Tipo de persona del cliente (PHYSICAL = física, LEGAL = jurídica)", example = "LEGAL")
        PersonType personType,

        @Schema(description = "Régimen de IVA del cliente en Datom (códigos de 2 caracteres: R1-R9, S1-SD, C1-C6, V1-V5). El mapeo al ERP Externo se resuelve en el use case; valores fuera del mapa lanzan error.")
        String vatRegime,

        @Schema(description = "Porcentaje de retención IRPF del cliente (0.00 a 100.00, 2 decimales)", example = "15.00")
        @Digits(integer = 3, fraction = 2)
        BigDecimal withholdings,

        @Schema(description = "Indica si el cliente está sujeto a 'inversión del sujeto pasivo' (reverse charge). Define el perfil fiscal del cliente.", example = "false")
        boolean taxInvestment,

        @Schema(description = "Razón social o nombre legal del cliente (obligatorio)", example = "Acme S.L.")
        @NotNull
        String legalName,

        @Schema(description = "Nombre comercial del cliente. Si es nulo se replica el valor de legalName", example = "Acme")
        String tradeName,

        @Schema(description = "Actividades del cliente en Datom (lista abierta: 'Particular', 'Empresa', 'Organismo Público', etc.). El cliente tiene al menos una; los valores específicos se mapean en el use case al ERP Externo.", example = "[\"Empresa\"]")
        @NotEmpty
        List<String> activity,

        @Schema(description = "Código del grupo al que pertenece el cliente en Datom. Null para clientes que no pertenecen a ningún grupo. El padre de un grupo es él mismo un cliente cuyo código coincide con este atributo en sus hijos.", example = "1234")
        Integer groupCode
) {

    /**
     * Builds a DTO from a domain {@link CustomerIdentification}. Inverse of
     * the validation performed by {@code CustomerMapper.toDomain}: unwraps
     * the inner VOs to their primitive form. The {@link Country} is wrapped
     * via {@link CountryDto#from(com.digalco.erp.shared.domain.valueobjects.Country)}
     * so the response round-trips the full {@code (code, name)} tuple.
     */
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
                id.legalName().value(),
                id.tradeName().value(),
                List.copyOf(id.activity().values()),
                id.groupCode() == null ? null : id.groupCode().value()
        );
    }
}