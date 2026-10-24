package com.digalco.erp.customer.application.usecase;

import com.digalco.erp.customer.application.dto.CustomerAddressDto;
import com.digalco.erp.customer.application.dto.CustomerCommercialDto;
import com.digalco.erp.customer.application.dto.CustomerContactDto;
import com.digalco.erp.customer.application.dto.CustomerDto;
import com.digalco.erp.customer.application.dto.CustomerIdentificationDto;
import com.digalco.erp.customer.application.dto.CustomerPaymentMethodDto;
import com.digalco.erp.customer.application.ports.CifValidatorPort;
import com.digalco.erp.customer.application.ports.ErpCustomerGateway;
import com.digalco.erp.customer.application.ports.PaymentDaysValidatorPort;
import com.digalco.erp.customer.application.ports.TechnicalError;
import com.digalco.erp.customer.domain.entities.Customer;
import com.digalco.erp.customer.infrastructure.erp.wingest.adapter.WingestCifValidator;
import com.digalco.erp.customer.infrastructure.erp.wingest.adapter.WingestPaymentDaysValidator;
import com.digalco.erp.customer.infrastructure.erp.wingest.testutil.CustomerMother;
import com.digalco.erp.shared.application.dto.CountryDto;
import com.digalco.erp.shared.application.usecase.LocatePaymentMethodUseCase;
import com.digalco.erp.shared.application.usecase.LocatePostalCodeUseCase;
import com.digalco.erp.shared.application.usecase.PaymentMethodError;
import com.digalco.erp.shared.application.usecase.PostalCodeError;
import com.digalco.erp.shared.domain.valueobjects.address.ResidenceType;
import com.digalco.erp.shared.domain.valueobjects.geography.Country;
import com.digalco.erp.shared.domain.valueobjects.identity.IdentificationType;
import com.digalco.erp.shared.domain.valueobjects.payment.BillingType;
import com.digalco.erp.shared.domain.valueobjects.person.PersonType;
import com.digalco.erp.shared.domain.valueobjects.shipping.TransportType;
import com.digalco.erp.shared.infrastructure.erp.projection.PaymentMethodProjection;
import com.digalco.erp.shared.infrastructure.erp.projection.PostalCodeProjection;
import com.digalco.erp.shared.result.Result;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("SyncCustomerUseCaseImpl (orchestration)")
class SyncCustomerUseCaseImplTest {

    private ErpCustomerGateway gateway;
    private LocatePaymentMethodUseCase locatePaymentMethodUseCase;
    private LocatePostalCodeUseCase locatePostalCodeUseCase;
    private CifValidatorPort cifValidator;
    private PaymentDaysValidatorPort paymentDaysValidator;
    private SyncCustomerUseCaseImpl useCase;

    @BeforeEach
    void setUp() {
        gateway = mock(ErpCustomerGateway.class);
        locatePaymentMethodUseCase = mock(LocatePaymentMethodUseCase.class);
        locatePostalCodeUseCase = mock(LocatePostalCodeUseCase.class);
        cifValidator = new WingestCifValidator();
        paymentDaysValidator = new WingestPaymentDaysValidator();
        useCase = new SyncCustomerUseCaseImpl(
                gateway,
                cifValidator,
                paymentDaysValidator,
                locatePaymentMethodUseCase,
                locatePostalCodeUseCase);
    }

    // --- DTO fixtures ------------------------------------------------------

    private static CustomerIdentificationDto identificationOf(String vatNumber) {
        return new CustomerIdentificationDto(
                1, new CountryDto("ES", "España"), ResidenceType.SPAIN, vatNumber,
                IdentificationType.NIF_CIF_NIE, PersonType.LEGAL,
                "R1", new BigDecimal("15.00"),
                false,
                "Acme S.L.", "Acme", List.of("Empresa"),
                null);
    }

    private static CustomerIdentificationDto identificationOf(String countryCode, String vatNumber) {
        return new CustomerIdentificationDto(
                1, new CountryDto(countryCode, "España"), ResidenceType.EU, vatNumber,
                IdentificationType.NIF_CIF_NIE, PersonType.LEGAL,
                "R1", new BigDecimal("15.00"),
                false,
                "Acme S.L.", "Acme", List.of("Empresa"),
                null);
    }

    private static CustomerCommercialDto commercialOf() {
        return new CustomerCommercialDto(
                BillingType.MONTHLY,
                new BigDecimal("1500.00"), "Cliente Final",
                "Zoca", TransportType.PAID, "Servicio Normal",
                "EUR");
    }

    private static CustomerPaymentMethodDto paymentMethodOf(List<Integer> paymentDays) {
        return new CustomerPaymentMethodDto("Recibo 30 días", paymentDays, null, null);
    }

    private static CustomerPaymentMethodDto paymentMethodOf(String name, List<Integer> paymentDays) {
        return new CustomerPaymentMethodDto(name, paymentDays, null, null);
    }

    private static CustomerAddressDto billingAddressOf() {
        return new CustomerAddressDto(
                "CL", "Río", "6", null, null,
                "A Coruña", "15010", "A Coruña", new CountryDto("ES", "España"));
    }

    private static CustomerContactDto contactOf() {
        return new CustomerContactDto(
                "+34", "981123456",
                "u" + "@" + "example.com",
                "Juan", "Pérez");
    }

    private static CustomerDto dtoOf(CustomerIdentificationDto identification,
                                     CustomerPaymentMethodDto paymentMethod,
                                     CustomerAddressDto billingAddress) {
        return new CustomerDto(
                identification,
                commercialOf(),
                paymentMethod,
                billingAddress,
                contactOf(),
                LocalDateTime.of(2024, 1, 15, 9, 30),
                null,
                true);
    }

    private static CustomerDto validDto() {
        return dtoOf(
                identificationOf("12345678E"),
                paymentMethodOf(List.of(15, 30)),
                billingAddressOf());
    }

    private static CustomerDto dtoWithBlankLegalName() {
        return new CustomerDto(
                new CustomerIdentificationDto(
                        1, new CountryDto("ES", "España"), ResidenceType.SPAIN, "12345678E",
                        IdentificationType.NIF_CIF_NIE, PersonType.LEGAL,
                        null, null, false,
                        "",
                        "Acme", List.of("Empresa"),
                        null),
                commercialOf(),
                paymentMethodOf(List.of(15, 30)),
                billingAddressOf(),
                contactOf(),
                LocalDateTime.of(2024, 1, 15, 9, 30),
                null,
                true);
    }

    // --- Default happy-path stubs (PM + postal both Ok) --------------------

    private void stubPaymentMethodOk() {
        when(locatePaymentMethodUseCase.locate(anyString()))
                .thenReturn(new Result.Ok<>(new PaymentMethodProjection("00", "Recibo 30 días", false)));
    }

    private void stubPostalCodeOk() {
        when(locatePostalCodeUseCase.locate(any(Country.class), anyString()))
                .thenReturn(new Result.Ok<>(new PostalCodeProjection(
                        "15010", "A Coruña", "A Coruña", "España", "ES")));
    }

    private void stubGatewayOk() {
        when(gateway.save(any(Customer.class), any(PaymentMethodProjection.class), any()))
                .thenAnswer(inv -> new Result.Ok<>(inv.getArgument(0)));
    }

    // --- Scenarios ---------------------------------------------------------

    @Nested
    @DisplayName("happy path")
    class HappyPath {

        @Test
        @DisplayName("structurally valid DTO + all lookups Ok → Ok(dto) after mapping")
        void okPath_allLookupsOk_returnsOkDto() {
            stubPaymentMethodOk();
            stubPostalCodeOk();
            stubGatewayOk();

            CustomerDto dto = validDto();
            Result<CustomerDto, ErrorSincronizacion> result = useCase.execute(dto);

            assertThat(result).isInstanceOf(Result.Ok.class);
            CustomerDto returned = ((Result.Ok<CustomerDto, ErrorSincronizacion>) result).value();
            // The dto must come from the gateway's domain Customer mapped back via CustomerDtoMapper.
            // We assert shape (code, legalName) rather than equality because the gateway stub
            // returns the same Customer it received.
            assertThat(returned.identification().code()).isEqualTo(1);
            assertThat(returned.identification().legalName()).isEqualTo("Acme S.L.");
        }

        @Test
        @DisplayName("structurally valid DTO with no billingAddress → postal lookup NOT called, gateway save called with null projection")
        void okPath_noBillingAddress_skipsPostalLookup() {
            stubPaymentMethodOk();
            stubGatewayOk();
            CustomerDto dto = dtoOf(
                    identificationOf("12345678E"),
                    paymentMethodOf(List.of(15, 30)),
                    null);

            Result<CustomerDto, ErrorSincronizacion> result = useCase.execute(dto);

            assertThat(result).isInstanceOf(Result.Ok.class);
            verify(locatePostalCodeUseCase, never()).locate(any(Country.class), anyString());
            verify(gateway).save(any(Customer.class), any(PaymentMethodProjection.class),
                    org.mockito.ArgumentMatchers.isNull());
        }
    }

    @Nested
    @DisplayName("DomainException handling (DTO → Domain mapping)")
    class DomainExceptionHandling {

        @Test
        @DisplayName("blank legalName → InvalidNameException → ValidationError; gateway + validators never called")
        void invalidName_becomesValidationError() {
            CustomerDto dto = dtoWithBlankLegalName();

            Result<CustomerDto, ErrorSincronizacion> result = useCase.execute(dto);

            assertThat(result).isInstanceOf(Result.Error.class);
            var cause = ((Result.Error<CustomerDto, ErrorSincronizacion>) result).cause();
            assertThat(cause).isInstanceOf(ErrorSincronizacion.ValidationError.class);
            assertThat(((ErrorSincronizacion.ValidationError) cause).message())
                    .contains("Invalid");
            verify(gateway, never()).save(any(Customer.class), any(PaymentMethodProjection.class), any());
        }
    }

    @Nested
    @DisplayName("CIF validation (vendor preflight, Wingest varchar(20))")
    class CifValidation {

        @Test
        @DisplayName("vat ES de 21 chars → ValidationError '...excede los 20...' didáctico + 0 lookup calls")
        void vat21Chars_esCif_returnsValidationError() {
            stubPaymentMethodOk();
            stubPostalCodeOk();
            CustomerDto dto = dtoOf(
                    identificationOf("X".repeat(21)),
                    paymentMethodOf(List.of(15, 30)),
                    billingAddressOf());

            Result<CustomerDto, ErrorSincronizacion> result = useCase.execute(dto);

            assertThat(result).isInstanceOf(Result.Error.class);
            ErrorSincronizacion cause =
                    ((Result.Error<CustomerDto, ErrorSincronizacion>) result).cause();
            assertThat(cause).isInstanceOf(ErrorSincronizacion.ValidationError.class);
            assertThat(((ErrorSincronizacion.ValidationError) cause).message())
                    .contains("20 caracteres")
                    .contains("tiene 21")
                    .contains("No se puede truncar");
            verify(locatePaymentMethodUseCase, never()).locate(anyString());
            verify(locatePostalCodeUseCase, never()).locate(any(Country.class), anyString());
            verify(gateway, never()).save(any(Customer.class), any(PaymentMethodProjection.class), any());
        }

        @Test
        @DisplayName("vat ES de exactamente 20 chars → en el cap, happy path (persiste)")
        void vat20Chars_esCif_accepts() {
            stubPaymentMethodOk();
            stubPostalCodeOk();
            stubGatewayOk();
            CustomerDto dto = dtoOf(
                    identificationOf("Z".repeat(20)),
                    paymentMethodOf(List.of(15, 30)),
                    billingAddressOf());

            Result<CustomerDto, ErrorSincronizacion> result = useCase.execute(dto);

            assertThat(result).isInstanceOf(Result.Ok.class);
        }

        @Test
        @DisplayName("vat ES de 20 chars con sin billingAddress → en el cap, happy path (persiste)")
        void vat20Chars_noBillingAddress_accepts() {
            stubPaymentMethodOk();
            stubGatewayOk();
            CustomerDto dto = dtoOf(
                    identificationOf("Z".repeat(20)),
                    paymentMethodOf(List.of(15, 30)),
                    null);

            Result<CustomerDto, ErrorSincronizacion> result = useCase.execute(dto);

            assertThat(result).isInstanceOf(Result.Ok.class);
        }

        @Test
        @DisplayName("vat PT de 19 chars → cif compuesto 21 chars → excede el cap")
        void vat19Chars_ptComposed_returnsValidationError() {
            stubPaymentMethodOk();
            stubPostalCodeOk();
            CustomerDto dto = dtoOf(
                    identificationOf("PT", "Y".repeat(19)),
                    paymentMethodOf(List.of(15, 30)),
                    billingAddressOf());

            Result<CustomerDto, ErrorSincronizacion> result = useCase.execute(dto);

            assertThat(result).isInstanceOf(Result.Error.class);
            ErrorSincronizacion cause =
                    ((Result.Error<CustomerDto, ErrorSincronizacion>) result).cause();
            assertThat(cause).isInstanceOf(ErrorSincronizacion.ValidationError.class);
            assertThat(((ErrorSincronizacion.ValidationError) cause).message())
                    .contains("tiene 21");
            verify(gateway, never()).save(any(Customer.class), any(PaymentMethodProjection.class), any());
        }

        @Test
        @DisplayName("PII: el mensaje NO contiene el cif crudo ni el prefijo reconocible")
        void errorMessage_doesNotEchoRawVat() {
            String rawVat = "ABCD" + "X".repeat(17);
            CustomerDto dto = dtoOf(
                    identificationOf(rawVat),
                    paymentMethodOf(List.of(15, 30)),
                    billingAddressOf());

            Result<CustomerDto, ErrorSincronizacion> result = useCase.execute(dto);

            ErrorSincronizacion cause =
                    ((Result.Error<CustomerDto, ErrorSincronizacion>) result).cause();
            assertThat(cause).isInstanceOf(ErrorSincronizacion.ValidationError.class);
            assertThat(((ErrorSincronizacion.ValidationError) cause).message())
                    .doesNotContain(rawVat)
                    .doesNotContain("ABCD");
        }
    }

    @Nested
    @DisplayName("Payment-days validation (vendor preflight, Wingest cap 2)")
    class PaymentDaysValidation {

        @Test
        @DisplayName("paymentDays de 3 → ValidationError 'Wingest sólo soporta hasta 2...'; lookups nunca enviados")
        void paymentDays_three_returnsValidationError() {
            CustomerDto dto = dtoOf(
                    identificationOf("12345678E"),
                    paymentMethodOf(List.of(5, 15, 30)),
                    billingAddressOf());

            Result<CustomerDto, ErrorSincronizacion> result = useCase.execute(dto);

            assertThat(result).isInstanceOf(Result.Error.class);
            ErrorSincronizacion cause =
                    ((Result.Error<CustomerDto, ErrorSincronizacion>) result).cause();
            assertThat(cause).isInstanceOf(ErrorSincronizacion.ValidationError.class);
            assertThat(((ErrorSincronizacion.ValidationError) cause).message())
                    .contains("Wingest sólo soporta hasta 2")
                    .contains("cliente tiene 3");
            verify(locatePaymentMethodUseCase, never()).locate(anyString());
            verify(locatePostalCodeUseCase, never()).locate(any(Country.class), anyString());
            verify(gateway, never()).save(any(Customer.class), any(PaymentMethodProjection.class), any());
        }

        @Test
        @DisplayName("paymentDays de 2 → happy path (persiste)")
        void paymentDays_two_accepts() {
            stubPaymentMethodOk();
            stubPostalCodeOk();
            stubGatewayOk();
            CustomerDto dto = dtoOf(
                    identificationOf("12345678E"),
                    paymentMethodOf(List.of(15, 30)),
                    billingAddressOf());

            Result<CustomerDto, ErrorSincronizacion> result = useCase.execute(dto);

            assertThat(result).isInstanceOf(Result.Ok.class);
        }

        @Test
        @DisplayName("paymentDays de 0 → happy path (persiste)")
        void paymentDays_empty_accepts() {
            stubPaymentMethodOk();
            stubPostalCodeOk();
            stubGatewayOk();
            CustomerDto dto = dtoOf(
                    identificationOf("12345678E"),
                    paymentMethodOf(List.of()),
                    billingAddressOf());

            Result<CustomerDto, ErrorSincronizacion> result = useCase.execute(dto);

            assertThat(result).isInstanceOf(Result.Ok.class);
        }
    }

    @Nested
    @DisplayName("payment-method lookup error translation")
    class PaymentMethodLookupErrors {

        @Test
        @DisplayName("locatePaymentMethod returns NotFound(name) → ValidationError 'ERP Externo no tiene forma de pago ...'")
        void notFound_returnsValidationError() {
            when(locatePaymentMethodUseCase.locate(anyString()))
                    .thenReturn(new Result.Error<>(new PaymentMethodError.NotFound("METODO INEXISTENTE")));

            CustomerDto dto = validDto();
            Result<CustomerDto, ErrorSincronizacion> result = useCase.execute(dto);

            assertThat(result).isInstanceOf(Result.Error.class);
            ErrorSincronizacion cause =
                    ((Result.Error<CustomerDto, ErrorSincronizacion>) result).cause();
            assertThat(cause).isInstanceOf(ErrorSincronizacion.ValidationError.class);
            assertThat(((ErrorSincronizacion.ValidationError) cause).message())
                    .isEqualTo("ERP Externo no tiene forma de pago 'METODO INEXISTENTE'");
            verify(locatePostalCodeUseCase, never()).locate(any(Country.class), anyString());
            verify(gateway, never()).save(any(Customer.class), any(PaymentMethodProjection.class), any());
        }

        @Test
        @DisplayName("locatePaymentMethod returns Validation(msg) → ValidationError verbatim")
        void validation_propagatesVerbatim() {
            when(locatePaymentMethodUseCase.locate(anyString()))
                    .thenReturn(new Result.Error<>(
                            new PaymentMethodError.Validation("paymentMethod mal formado")));

            CustomerDto dto = validDto();
            Result<CustomerDto, ErrorSincronizacion> result = useCase.execute(dto);

            assertThat(result).isInstanceOf(Result.Error.class);
            ErrorSincronizacion cause =
                    ((Result.Error<CustomerDto, ErrorSincronizacion>) result).cause();
            assertThat(cause).isInstanceOf(ErrorSincronizacion.ValidationError.class);
            assertThat(((ErrorSincronizacion.ValidationError) cause).message())
                    .isEqualTo("paymentMethod mal formado");
            verify(locatePostalCodeUseCase, never()).locate(any(Country.class), anyString());
            verify(gateway, never()).save(any(Customer.class), any(PaymentMethodProjection.class), any());
        }

        @Test
        @DisplayName("locatePaymentMethod returns Technical(msg) → TechnicalError verbatim")
        void technical_propagatesVerbatim() {
            when(locatePaymentMethodUseCase.locate(anyString()))
                    .thenReturn(new Result.Error<>(
                            new PaymentMethodError.Technical("JDBC pool exhausted")));

            CustomerDto dto = validDto();
            Result<CustomerDto, ErrorSincronizacion> result = useCase.execute(dto);

            assertThat(result).isInstanceOf(Result.Error.class);
            ErrorSincronizacion cause =
                    ((Result.Error<CustomerDto, ErrorSincronizacion>) result).cause();
            assertThat(cause).isInstanceOf(ErrorSincronizacion.TechnicalError.class);
            assertThat(((ErrorSincronizacion.TechnicalError) cause).message())
                    .isEqualTo("JDBC pool exhausted");
            verify(locatePostalCodeUseCase, never()).locate(any(Country.class), anyString());
            verify(gateway, never()).save(any(Customer.class), any(PaymentMethodProjection.class), any());
        }
    }

    @Nested
    @DisplayName("postal-code lookup error translation (gated by PM-Ok)")
    class PostalCodeLookupErrors {

        @Test
        @DisplayName("locatePostalCode returns Validation(msg) → ValidationError verbatim")
        void validation_propagatesVerbatim() {
            stubPaymentMethodOk();
            when(locatePostalCodeUseCase.locate(any(Country.class), anyString()))
                    .thenReturn(new Result.Error<>(
                            new PostalCodeError.Validation("postalCode con formato inválido")));

            CustomerDto dto = validDto();
            Result<CustomerDto, ErrorSincronizacion> result = useCase.execute(dto);

            assertThat(result).isInstanceOf(Result.Error.class);
            ErrorSincronizacion cause =
                    ((Result.Error<CustomerDto, ErrorSincronizacion>) result).cause();
            assertThat(cause).isInstanceOf(ErrorSincronizacion.ValidationError.class);
            assertThat(((ErrorSincronizacion.ValidationError) cause).message())
                    .isEqualTo("postalCode con formato inválido");
            verify(gateway, never()).save(any(Customer.class), any(PaymentMethodProjection.class), any());
        }

        @Test
        @DisplayName("locatePostalCode returns Technical(msg) → TechnicalError verbatim")
        void technical_propagatesVerbatim() {
            stubPaymentMethodOk();
            when(locatePostalCodeUseCase.locate(any(Country.class), anyString()))
                    .thenReturn(new Result.Error<>(
                            new PostalCodeError.Technical("JDBC connection timeout")));

            CustomerDto dto = validDto();
            Result<CustomerDto, ErrorSincronizacion> result = useCase.execute(dto);

            assertThat(result).isInstanceOf(Result.Error.class);
            ErrorSincronizacion cause =
                    ((Result.Error<CustomerDto, ErrorSincronizacion>) result).cause();
            assertThat(cause).isInstanceOf(ErrorSincronizacion.TechnicalError.class);
            assertThat(((ErrorSincronizacion.TechnicalError) cause).message())
                    .isEqualTo("JDBC connection timeout");
            verify(gateway, never()).save(any(Customer.class), any(PaymentMethodProjection.class), any());
        }

        @Test
        @DisplayName("customer sin billingAddress → locatePostalCode NUNCA se invoca (Q4 siempre llama cuando hay address)")
        void noBillingAddress_skipsPostalLookup() {
            stubPaymentMethodOk();
            stubGatewayOk();
            CustomerDto dto = dtoOf(
                    identificationOf("12345678E"),
                    paymentMethodOf(List.of(15, 30)),
                    null);

            useCase.execute(dto);

            verify(locatePostalCodeUseCase, never()).locate(any(Country.class), anyString());
        }
    }

    @Nested
    @DisplayName("payment-method projection: propagated verbatim to the gateway, without a second ERP query")
    class PaymentMethodProjectionPropagation {

        private static final PaymentMethodProjection PM_PROJECTION =
                new PaymentMethodProjection("00", "Recibo 30 días", false);

        @Test
        @DisplayName("the resolved projection reaches gateway.save verbatim (forpag + des + recimp)")
        void resolvedProjection_is_forwarded_verbatim_to_the_gateway() {
            when(locatePaymentMethodUseCase.locate(anyString()))
                    .thenReturn(new Result.Ok<>(PM_PROJECTION));
            stubPostalCodeOk();
            stubGatewayOk();

            useCase.execute(validDto());

            ArgumentCaptor<PaymentMethodProjection> captor =
                    ArgumentCaptor.forClass(PaymentMethodProjection.class);
            verify(gateway).save(any(Customer.class), captor.capture(), any());
            assertThat(captor.getValue().forpag()).isEqualTo(PM_PROJECTION.forpag());
            assertThat(captor.getValue().des()).isEqualTo(PM_PROJECTION.des());
            assertThat(captor.getValue().recimp()).isEqualTo(PM_PROJECTION.recimp());
        }

        @Test
        @DisplayName("locatePaymentMethod is invoked exactly once per sync (no second ERP query)")
        void locatePaymentMethod_is_invoked_exactly_once_per_sync() {
            when(locatePaymentMethodUseCase.locate(anyString()))
                    .thenReturn(new Result.Ok<>(PM_PROJECTION));
            stubPostalCodeOk();
            stubGatewayOk();

            useCase.execute(validDto());

            verify(locatePaymentMethodUseCase, times(1)).locate(anyString());
        }

        @Test
        @DisplayName("the ERP name carried by the gateway's Customer reaches the response DTO")
        void erp_payment_method_name_reaches_the_response_dto() {
            Customer erpCustomer = CustomerMother.aValidCustomer()
                    .withPaymentMethodName("Recibo 30/60 días")
                    .build();
            when(locatePaymentMethodUseCase.locate(anyString()))
                    .thenReturn(new Result.Ok<>(PM_PROJECTION));
            stubPostalCodeOk();
            when(gateway.save(any(Customer.class), any(PaymentMethodProjection.class), any()))
                    .thenReturn(new Result.Ok<>(erpCustomer));

            Result<CustomerDto, ErrorSincronizacion> result = useCase.execute(validDto());

            assertThat(result).isInstanceOf(Result.Ok.class);
            CustomerDto returned = ((Result.Ok<CustomerDto, ErrorSincronizacion>) result).value();
            assertThat(returned.paymentMethod().paymentMethod())
                    .as("the response DTO must carry the ERP payment-method name, not a null")
                    .isEqualTo("Recibo 30/60 días");
        }
    }

    @Nested
    @DisplayName("persistence failure → wrapped as ErrorSincronizacion.TechnicalError")
    class PersistenceFailure {

        @Test
        @DisplayName("gateway returns Error(PersistenceFailure) → wrapped verbatim en ErrorSincronizacion.TechnicalError")
        void persistenceFailure_wrappedAsTechnicalError() {
            stubPaymentMethodOk();
            stubPostalCodeOk();
            when(gateway.save(any(Customer.class), any(PaymentMethodProjection.class), any()))
                    .thenReturn(new Result.Error<>(
                            new TechnicalError.PersistenceFailure("constraint violation: duplicate key")));

            CustomerDto dto = validDto();
            Result<CustomerDto, ErrorSincronizacion> result = useCase.execute(dto);

            assertThat(result).isInstanceOf(Result.Error.class);
            ErrorSincronizacion cause =
                    ((Result.Error<CustomerDto, ErrorSincronizacion>) result).cause();
            assertThat(cause).isInstanceOf(ErrorSincronizacion.TechnicalError.class);
            assertThat(((ErrorSincronizacion.TechnicalError) cause).message())
                    .isEqualTo("constraint violation: duplicate key");
        }
    }
}