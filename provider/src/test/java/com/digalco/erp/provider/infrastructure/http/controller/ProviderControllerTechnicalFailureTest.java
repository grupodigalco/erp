package com.digalco.erp.provider.infrastructure.http.controller;

import com.digalco.erp.provider.application.dto.ProviderAddressDto;
import com.digalco.erp.provider.application.dto.ProviderCommercialDto;
import com.digalco.erp.provider.application.dto.ProviderContactDto;
import com.digalco.erp.provider.application.dto.ProviderDto;
import com.digalco.erp.provider.application.dto.ProviderIdentificationDto;
import com.digalco.erp.provider.application.dto.ProviderPaymentMethodDto;
import com.digalco.erp.provider.application.usecase.SyncProviderUseCase;
import com.digalco.erp.provider.infrastructure.erp.wingest.adapter.WingestProviderCifValidator;
import com.digalco.erp.provider.infrastructure.erp.wingest.adapter.WingestProviderPaymentDaysValidator;
import com.digalco.erp.provider.infrastructure.erp.wingest.gateway.WingestProviderGateway;
import com.digalco.erp.provider.infrastructure.erp.wingest.repository.WingestProviderJpaRepository;
import com.digalco.erp.provider.testutil.Provider3366;
import com.digalco.erp.shared.application.dto.CountryDto;
import com.digalco.erp.shared.application.projection.PaymentMethodProjection;
import com.digalco.erp.shared.application.projection.PostalCodeProjection;
import com.digalco.erp.shared.application.usecase.LocatePaymentMethodUseCase;
import com.digalco.erp.shared.application.usecase.LocatePostalCodeUseCase;
import com.digalco.erp.shared.domain.valueobjects.address.ResidenceType;
import com.digalco.erp.shared.domain.valueobjects.geography.Country;
import com.digalco.erp.shared.domain.valueobjects.identity.IdentificationType;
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

@DisplayName("ProviderController.sync — reload post-save fallido (cadena completa)")
class ProviderControllerTechnicalFailureTest {

    private ProviderController controller;

    @BeforeEach
    void setUp() {
        WingestProviderJpaRepository repository = mock(WingestProviderJpaRepository.class);
        when(repository.findById(anyInt())).thenReturn(Optional.empty());

        LocatePaymentMethodUseCase locatePaymentMethodUseCase = mock(LocatePaymentMethodUseCase.class);
        when(locatePaymentMethodUseCase.locate(anyString()))
                .thenReturn(new Result.Ok<>(new PaymentMethodProjection("00", "Recibo 30 días", false)));

        LocatePostalCodeUseCase locatePostalCodeUseCase = mock(LocatePostalCodeUseCase.class);
        when(locatePostalCodeUseCase.locate(any(Country.class), anyString()))
                .thenReturn(new Result.Ok<>(new PostalCodeProjection(
                        "15010", "A Coruña", "A Coruña", "España", "ES")));

        SyncProviderUseCase useCase = new SyncProviderUseCase(
                new WingestProviderGateway(repository),
                new WingestProviderCifValidator(),
                new WingestProviderPaymentDaysValidator(),
                locatePaymentMethodUseCase,
                locatePostalCodeUseCase);

        controller = new ProviderController(useCase);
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

    private static ProviderDto validDto() {
        return new ProviderDto(
                new ProviderIdentificationDto(
                        Provider3366.CODE,
                        new CountryDto(Provider3366.COUNTRY_CODE, Provider3366.COUNTRY_NAME),
                        ResidenceType.EU, Provider3366.VAT_NUMBER,
                        IdentificationType.NIF_IVA, PersonType.LEGAL,
                        null, BigDecimal.ZERO, false,
                        Provider3366.LEGAL_NAME, Provider3366.TRADE_NAME),
                new ProviderCommercialDto(
                        "PROVIDER", "NONE", null,
                        TransportType.PAID, null, "EUR"),
                new ProviderPaymentMethodDto(
                        Provider3366.PAYMENT_METHOD_NAME, List.of(15, 30), null, null),
                new ProviderAddressDto(
                        null, Provider3366.STREET, null, null, null,
                        Provider3366.CITY, Provider3366.POSTAL_CODE, Provider3366.PROVINCE,
                        new CountryDto(Provider3366.COUNTRY_CODE, Provider3366.COUNTRY_NAME)),
                new ProviderContactDto(
                        null, Provider3366.PHONE,
                        Provider3366.EMAIL,
                        Provider3366.CONTACT_FIRST_NAME, Provider3366.CONTACT_LAST_NAME),
                LocalDateTime.of(2024, 1, 15, 9, 30),
                null,
                true);
    }
}
