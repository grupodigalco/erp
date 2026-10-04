package com.digalco.erp.customer.application.usecase;

import com.digalco.erp.customer.application.dto.CustomerDto;
import com.digalco.erp.customer.application.dto.CustomerIdentificationDto;
import com.digalco.erp.customer.application.dto.CustomerPaymentMethodDto;
import com.digalco.erp.customer.application.ports.ErpCustomerGateway;
import com.digalco.erp.customer.domain.entities.Customer;
import com.digalco.erp.shared.application.dto.CountryDto;
import com.digalco.erp.shared.domain.exception.InvalidNameException;
import com.digalco.erp.shared.domain.valueobjects.BillingType;
import com.digalco.erp.shared.domain.valueobjects.IdentificationType;
import com.digalco.erp.shared.domain.valueobjects.PersonType;
import com.digalco.erp.shared.domain.valueobjects.ResidenceType;
import com.digalco.erp.shared.domain.valueobjects.TransportType;
import com.digalco.erp.shared.result.Result;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("SyncCustomerUseCaseImpl")
class SyncCustomerUseCaseImplTest {

    private ErpCustomerGateway gateway;
    private SyncCustomerUseCaseImpl useCase;

    @BeforeEach
    void setUp() {
        gateway = mock(ErpCustomerGateway.class);
        useCase = new SyncCustomerUseCaseImpl(gateway);
    }

    // --- DTO fixtures ------------------------------------------------------

    private static CustomerDto validDto() {
        return new CustomerDto(
                new CustomerIdentificationDto(
                        1, new CountryDto("ES", "España"), ResidenceType.SPAIN, "12345678E",
                        IdentificationType.NIF_CIF_NIE, PersonType.LEGAL,
                        "R1", new BigDecimal("15.00"),
                        false,
                        "Acme S.L.", "Acme", List.of("Empresa"),
                        null),
                new com.digalco.erp.customer.application.dto.CustomerCommercialDto(
                        BillingType.MONTHLY,
                        new BigDecimal("1500.00"), "Cliente Final",
                        "Zoca", TransportType.PAID, "Servicio Normal",
                        com.digalco.erp.customer.domain.valueobjects.Currency.EUR),
                new CustomerPaymentMethodDto("Recibo 30 días", List.of(15, 30), null, null),
                new com.digalco.erp.customer.application.dto.CustomerAddressDto(
                        "CL", "Río", "6", null, null,
                        "A Coruña", "15010", "A Coruña", new CountryDto("ES", "España")),
                new com.digalco.erp.customer.application.dto.CustomerContactDto(
                        "+34", "981123456",
                        "u" + "@" + "example.com",
                        "Juan", "Pérez"),
                // registrationDate is required by the domain invariant —
                // every structurally valid DTO the use case accepts must
                // carry one. notes stays null (the only nullable scalar).
                java.time.LocalDateTime.of(2024, 1, 15, 9, 30),
                null,
                true);
    }

    private static CustomerDto dtoWithBlankLegalName() {
        return new CustomerDto(
                new CustomerIdentificationDto(
                        1, new CountryDto("ES", "España"), ResidenceType.SPAIN, "12345678E",
                        IdentificationType.NIF_CIF_NIE, PersonType.LEGAL,
                        null, null, false,
                        "", // blank → InvalidNameException
                        "Acme", List.of("Empresa"),
                        null),
                validDto().commercial(),
                validDto().paymentMethod(),
                validDto().billingAddress(),
                validDto().contact(),
                null, null, true);
    }

    // --- Scenarios ---------------------------------------------------------

    @Nested
    @DisplayName("happy path")
    class HappyPath {

        @Test
        @DisplayName("structurally valid DTO + gateway Ok → Ok(dto)")
        void okPath_propagatesGatewayResult() {
            CustomerDto dto = validDto();
            Result<CustomerDto, ErrorSincronizacion> gatewayResult =
                    new Result.Ok<>(dto);
            when(gateway.save(any(Customer.class))).thenReturn(gatewayResult);

            Result<CustomerDto, ErrorSincronizacion> result = useCase.execute(dto);

            assertThat(result).isInstanceOf(Result.Ok.class);
            assertThat(((Result.Ok<CustomerDto, ErrorSincronizacion>) result).value())
                    .isEqualTo(dto);
            verify(gateway).save(any(Customer.class));
        }
    }

    @Nested
    @DisplayName("DomainException handling")
    class DomainExceptionHandling {

        @Test
        @DisplayName("InvalidNameException → ValidationError; gateway never called")
        void invalidName_becomesValidationError() {
            CustomerDto dto = dtoWithBlankLegalName();
            Result<CustomerDto, ErrorSincronizacion> result = useCase.execute(dto);

            assertThat(result).isInstanceOf(Result.Error.class);
            var cause = ((Result.Error<CustomerDto, ErrorSincronizacion>) result).cause();
            assertThat(cause).isInstanceOf(ErrorSincronizacion.ValidationError.class);
            // Verify the captured exception was InvalidNameException by re-creating the same exception.
            String msg = ((ErrorSincronizacion.ValidationError) cause).message();
            assertThat(new InvalidNameException("legalName").getMessage()).isEqualTo(msg);
            // Also confirm we don't leak an InvalidVatNumberException.
            assertThat(msg).doesNotContain("VAT");
            verify(gateway, never()).save(any(Customer.class));  // mapper throws → save NOT called
        }
    }

    @Nested
    @DisplayName("gateway error propagation")
    class GatewayErrorPropagation {

        @Test
        @DisplayName("gateway returns Error(NotFound) → propagated unchanged")
        void notFound_propagated() {
            CustomerDto dto = validDto();
            Result<CustomerDto, ErrorSincronizacion> gatewayResult =
                    new Result.Error<>(new ErrorSincronizacion.NotFound());
            when(gateway.save(any(Customer.class))).thenReturn(gatewayResult);

            Result<CustomerDto, ErrorSincronizacion> result = useCase.execute(dto);

            assertThat(result).isInstanceOf(Result.Error.class);
            assertThat(((Result.Error<CustomerDto, ErrorSincronizacion>) result).cause())
                    .isInstanceOf(ErrorSincronizacion.NotFound.class);
        }

        @Test
        @DisplayName("gateway returns Error(TechnicalError) → propagated unchanged")
        void technicalError_propagated() {
            CustomerDto dto = validDto();
            Result<CustomerDto, ErrorSincronizacion> gatewayResult =
                    new Result.Error<>(new ErrorSincronizacion.TechnicalError("ERP down"));
            when(gateway.save(any(Customer.class))).thenReturn(gatewayResult);

            Result<CustomerDto, ErrorSincronizacion> result = useCase.execute(dto);

            assertThat(result).isInstanceOf(Result.Error.class);
            var cause = ((Result.Error<CustomerDto, ErrorSincronizacion>) result).cause();
            assertThat(cause).isInstanceOf(ErrorSincronizacion.TechnicalError.class);
            assertThat(((ErrorSincronizacion.TechnicalError) cause).message())
                    .isEqualTo("ERP down");
        }

        @Test
        @DisplayName("gateway returns Error(ValidationError) → propagated unchanged (postal code / payment method)")
        void validationError_propagated_directly_from_gateway() {
            CustomerDto dto = validDto();
            Result<CustomerDto, ErrorSincronizacion> gatewayResult =
                    new Result.Error<>(new ErrorSincronizacion.ValidationError("Postal code rejected"));
            when(gateway.save(any(Customer.class))).thenReturn(gatewayResult);

            Result<CustomerDto, ErrorSincronizacion> result = useCase.execute(dto);

            assertThat(result).isInstanceOf(Result.Error.class);
            var cause = ((Result.Error<CustomerDto, ErrorSincronizacion>) result).cause();
            assertThat(cause).isInstanceOf(ErrorSincronizacion.ValidationError.class);
            assertThat(((ErrorSincronizacion.ValidationError) cause).message())
                    .isEqualTo("Postal code rejected");
        }
    }
}
