package com.digalco.erp.customer.application.dto;

import com.digalco.erp.customer.domain.exception.InvalidCustomerException;
import com.digalco.erp.shared.application.dto.CountryDto;
import com.digalco.erp.shared.domain.valueobjects.address.ResidenceType;
import com.digalco.erp.shared.domain.valueobjects.identity.IdentificationType;
import com.digalco.erp.shared.domain.valueobjects.payment.BillingType;
import com.digalco.erp.shared.domain.valueobjects.person.PersonType;
import com.digalco.erp.shared.domain.valueobjects.shipping.TransportType;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("CustomerDto — the country is mandatory at the HTTP boundary")
class CustomerCountryPresenceTest {

    private static ValidatorFactory factory;
    private static Validator validator;

    @BeforeAll
    static void initValidator() {
        factory = Validation.buildDefaultValidatorFactory();
        validator = factory.getValidator();
    }

    @AfterAll
    static void closeValidator() {
        if (factory != null) {
            factory.close();
        }
    }

    private static CustomerIdentificationDto identificationDto(CountryDto country) {
        return new CustomerIdentificationDto(
                1, country, ResidenceType.SPAIN, "12345678E",
                IdentificationType.NIF_CIF_NIE, PersonType.LEGAL,
                "R1", new BigDecimal("15.00"),
                false,
                "Acme S.L.", "Acme", List.of("Empresa"),
                null);
    }

    private static CustomerAddressDto addressDto(CountryDto country) {
        return new CustomerAddressDto(
                "CL", "Río Condomiñas", "6", "4º", "E",
                "A Coruña", "15010", "A Coruña", country);
    }

    private static CustomerCommercialDto commercialDto() {
        return new CustomerCommercialDto(
                BillingType.MONTHLY, new BigDecimal("1500.00"),
                "Cliente Final", "Zoca", TransportType.PAID,
                "Servicio Normal", "EUR");
    }

    private static CustomerPaymentMethodDto paymentMethodDto() {
        return new CustomerPaymentMethodDto("Recibo 30 días", List.of(15, 30), null, null);
    }

    private static CustomerDto dto(CustomerIdentificationDto identification, CustomerAddressDto address) {
        return new CustomerDto(
                identification, commercialDto(), paymentMethodDto(),
                address, null,
                LocalDateTime.of(2024, 1, 15, 9, 30),
                "VIP", true);
    }

    private static Set<String> violatedPaths(CustomerDto dto) {
        return validator.validate(dto).stream()
                .map(ConstraintViolation::getPropertyPath)
                .map(Object::toString)
                .collect(Collectors.toSet());
    }

    @Nested
    @DisplayName("Bean Validation — a null country is a malformed payload (400)")
    class PresenceValidation {

        @Test
        @DisplayName("identification.country absent → violation on identification.country")
        void nullIdentificationCountry_isRejected() {
            CustomerDto dto = dto(identificationDto(null), addressDto(new CountryDto("ES", "España")));
            assertThat(violatedPaths(dto)).contains("identification.country");
        }

        @Test
        @DisplayName("billingAddress.country absent → violation on billingAddress.country")
        void nullBillingAddressCountry_isRejected() {
            CustomerDto dto = dto(identificationDto(new CountryDto("ES", "España")), addressDto(null));
            assertThat(violatedPaths(dto)).contains("billingAddress.country");
        }

        @Test
        @DisplayName("a fully populated payload raises no country violation")
        void completePayload_hasNoCountryViolation() {
            CustomerDto dto = dto(
                    identificationDto(new CountryDto("ES", "España")),
                    addressDto(new CountryDto("ES", "España")));
            assertThat(violatedPaths(dto)).doesNotContain("identification.country", "billingAddress.country");
        }
    }

    @Nested
    @DisplayName("toDomain() — defensive mapping (no NullPointerException)")
    class DefensiveMapping {

        @Test
        @DisplayName("identification.country absent → InvalidCustomerException(country), not a NPE")
        void nullIdentificationCountry_raisesDomainException() {
            CustomerDto dto = dto(identificationDto(null), addressDto(new CountryDto("ES", "España")));
            assertThatThrownBy(dto::toDomain)
                    .isInstanceOf(InvalidCustomerException.class)
                    .satisfies(ex -> assertThat(((InvalidCustomerException) ex).fieldName())
                            .isEqualTo("country"));
        }

        @Test
        @DisplayName("billingAddress.country absent → InvalidCustomerException(billingAddress.country), not a NPE")
        void nullBillingAddressCountry_raisesDomainException() {
            CustomerDto dto = dto(identificationDto(new CountryDto("ES", "España")), addressDto(null));
            assertThatThrownBy(dto::toDomain)
                    .isInstanceOf(InvalidCustomerException.class)
                    .satisfies(ex -> assertThat(((InvalidCustomerException) ex).fieldName())
                            .isEqualTo("billingAddress.country"));
        }
    }
}
