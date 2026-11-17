package com.digalco.erp.customer.infrastructure.http.controller;

import com.digalco.erp.customer.application.dto.CustomerAddressDto;
import com.digalco.erp.customer.application.dto.CustomerCommercialDto;
import com.digalco.erp.customer.application.dto.CustomerContactDto;
import com.digalco.erp.customer.application.dto.CustomerDto;
import com.digalco.erp.customer.application.dto.CustomerIdentificationDto;
import com.digalco.erp.customer.application.dto.CustomerPaymentMethodDto;
import com.digalco.erp.customer.application.usecase.SyncCustomerUseCase;
import com.digalco.erp.customer.infrastructure.erp.wingest.adapter.WingestCifValidator;
import com.digalco.erp.customer.infrastructure.erp.wingest.adapter.WingestCustomerGateway;
import com.digalco.erp.customer.infrastructure.erp.wingest.adapter.WingestPaymentDaysValidator;
import com.digalco.erp.customer.infrastructure.erp.wingest.repository.WingestCustomerJpaRepository;
import com.digalco.erp.shared.application.dto.CountryDto;
import com.digalco.erp.shared.application.projection.PaymentMethodProjection;
import com.digalco.erp.shared.application.projection.PostalCodeProjection;
import com.digalco.erp.shared.application.usecase.LocatePaymentMethodUseCase;
import com.digalco.erp.shared.application.usecase.LocatePostalCodeUseCase;
import com.digalco.erp.shared.domain.valueobjects.address.ResidenceType;
import com.digalco.erp.shared.domain.valueobjects.geography.Country;
import com.digalco.erp.shared.domain.valueobjects.identity.IdentificationType;
import com.digalco.erp.shared.domain.valueobjects.payment.BillingType;
import com.digalco.erp.shared.domain.valueobjects.person.PersonType;
import com.digalco.erp.shared.domain.valueobjects.shipping.TransportType;
import com.digalco.erp.shared.infrastructure.http.ErrorResponse;
import com.digalco.erp.shared.result.Result;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@DisplayName("CustomerController.sync — reload post-save fallido (cadena completa)")
class CustomerControllerTechnicalFailureTest {

    private CustomerController controller;

    @BeforeEach
    void setUp() {
        WingestCustomerJpaRepository repository = mock(WingestCustomerJpaRepository.class);
        when(repository.findById(anyInt())).thenReturn(Optional.empty());

        LocatePaymentMethodUseCase locatePaymentMethodUseCase = mock(LocatePaymentMethodUseCase.class);
        when(locatePaymentMethodUseCase.locate(anyString()))
                .thenReturn(new Result.Ok<>(new PaymentMethodProjection("00", "Recibo 30 días", false)));

        LocatePostalCodeUseCase locatePostalCodeUseCase = mock(LocatePostalCodeUseCase.class);
        when(locatePostalCodeUseCase.locate(any(Country.class), anyString()))
                .thenReturn(new Result.Ok<>(new PostalCodeProjection(
                        "15010", "A Coruña", "A Coruña", "España", "ES")));

        SyncCustomerUseCase useCase = new SyncCustomerUseCase(
                new WingestCustomerGateway(repository),
                new WingestCifValidator(),
                new WingestPaymentDaysValidator(),
                locatePaymentMethodUseCase,
                locatePostalCodeUseCase);

        controller = new CustomerController(useCase);
    }

    @Test
    @DisplayName("el reload post-save que no devuelve fila → 503 technical_error con el mensaje canónico")
    void reloadAfterSaveFindsNoRow_returns503TechnicalError() {
        ResponseEntity<?> response = controller.sync(validDto());

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
        assertThat(response.getBody()).isInstanceOf(ErrorResponse.class);
        ErrorResponse body = (ErrorResponse) response.getBody();
        assertThat(body.error()).isEqualTo("technical_error");
        assertThat(body.message())
                .contains("persistence_failure")
                .contains("missing after save");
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
                new CustomerCommercialDto(
                        BillingType.MONTHLY,
                        new BigDecimal("1500.00"), "Cliente Final",
                        "Zoca", TransportType.PAID, "Servicio Normal",
                        "EUR"),
                new CustomerPaymentMethodDto("Recibo 30 días", List.of(15, 30), null, null),
                new CustomerAddressDto(
                        "CL", "Río", "6", null, null,
                        "A Coruña", "15010", "A Coruña", new CountryDto("ES", "España")),
                new CustomerContactDto(
                        "+34", "981123456",
                        "u" + "@" + "example.com",
                        "Juan", "Pérez"),
                LocalDateTime.of(2024, 1, 15, 9, 30),
                null,
                true);
    }
}
