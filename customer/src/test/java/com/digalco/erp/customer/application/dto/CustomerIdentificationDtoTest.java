package com.digalco.erp.customer.application.dto;

import com.digalco.erp.customer.domain.valueobjects.CustomerIdentification;
import com.digalco.erp.shared.application.dto.CountryDto;
import com.digalco.erp.shared.domain.valueobjects.identity.IdentificationType;
import com.digalco.erp.shared.domain.valueobjects.name.LegalName;
import com.digalco.erp.shared.domain.valueobjects.person.PersonType;
import com.digalco.erp.shared.domain.valueobjects.address.ResidenceType;
import com.digalco.erp.shared.domain.valueobjects.name.TradeName;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("CustomerIdentificationDto.toDomain()")
class CustomerIdentificationDtoTest {

    private static CustomerIdentificationDto baseDto(String tradeName) {
        return new CustomerIdentificationDto(
                1, new CountryDto("es", "España"), ResidenceType.SPAIN, "12345678E",
                IdentificationType.NIF_CIF_NIE, PersonType.LEGAL,
                "R1", new BigDecimal("15.00"),
                false,
                "Acme S.L.", tradeName, List.of("Empresa"),
                null);
    }

    @Nested
    @DisplayName("tradeName default")
    class TradeNameDefault {

        @Test
        @DisplayName("null tradeName in DTO is replicated from legalName")
        void nullTradeName_replicatedFromLegalName() {
            CustomerIdentification id = baseDto(null).toDomain();
            assertThat(id.tradeName().value()).isEqualTo(id.legalName().value());
            assertThat(id.tradeName().value()).isEqualTo("Acme S.L.");
        }

        @Test
        @DisplayName("non-null tradeName in DTO is preserved verbatim")
        void nonNullTradeName_preserved() {
            CustomerIdentification id = baseDto("Acme Market").toDomain();
            assertThat(id.tradeName()).isEqualTo(TradeName.create("Acme Market"));
            assertThat(id.tradeName()).isNotEqualTo(LegalName.create("Acme S.L."));
        }
    }

    @Nested
    @DisplayName("country composition")
    class CountryComposition {

        @Test
        @DisplayName("lowercase country code 'es' is upper-cased to 'ES' by the Country VO")
        void lowercaseCountryCode_upperCased() {
            CustomerIdentification id = baseDto(null).toDomain();
            assertThat(id.country().code().value()).isEqualTo("ES");
            assertThat(id.country().name()).isEqualTo("España");
        }

        @Test
        @DisplayName("Italian customer with 'IT' code is accepted (ADR-006 case study)")
        void italianAccepted() {
            CustomerIdentificationDto d = new CustomerIdentificationDto(
                    2, new CountryDto("IT", "Italia"), ResidenceType.EU, "IT12345678901",
                    IdentificationType.NIF_IVA, PersonType.LEGAL,
                    "R1", new BigDecimal("15.00"),
                    false,
                    "Acme IT S.R.L.", "Acme IT", List.of("Empresa"),
                    null);
            assertThat(d.toDomain().country().code().value()).isEqualTo("IT");
        }
    }
}
