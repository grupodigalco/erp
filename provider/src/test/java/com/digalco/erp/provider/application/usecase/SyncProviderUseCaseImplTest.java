package com.digalco.erp.provider.application.usecase;

import com.digalco.erp.provider.application.dto.ProviderAddressDto;
import com.digalco.erp.provider.application.dto.ProviderCommercialDto;
import com.digalco.erp.provider.application.dto.ProviderContactDto;
import com.digalco.erp.provider.application.dto.ProviderDto;
import com.digalco.erp.provider.application.dto.ProviderIdentificationDto;
import com.digalco.erp.provider.application.dto.ProviderPaymentMethodDto;
import com.digalco.erp.provider.application.ports.CifValidatorPort;
import com.digalco.erp.provider.application.ports.ErpProviderGateway;
import com.digalco.erp.provider.application.ports.PaymentDaysValidatorPort;
import com.digalco.erp.shared.application.ports.TechnicalError;
import com.digalco.erp.provider.domain.entities.Provider;
import com.digalco.erp.provider.domain.valueobjects.IsoStatus;
import com.digalco.erp.provider.domain.valueobjects.ProviderType;
import com.digalco.erp.provider.infrastructure.erp.wingest.adapter.WingestProviderCifValidator;
import com.digalco.erp.provider.infrastructure.erp.wingest.adapter.WingestProviderPaymentDaysValidator;
import com.digalco.erp.provider.infrastructure.erp.wingest.testutil.ProviderMother;
import com.digalco.erp.provider.testutil.Provider3366;
import com.digalco.erp.shared.application.dto.CountryDto;
import com.digalco.erp.shared.application.projection.PaymentMethodProjection;
import com.digalco.erp.shared.application.usecase.LocatePaymentMethodUseCase;
import com.digalco.erp.shared.application.usecase.LocatePostalCodeUseCase;
import com.digalco.erp.shared.application.usecase.PaymentMethodError;
import com.digalco.erp.shared.application.usecase.PostalCodeError;
import com.digalco.erp.shared.domain.exception.TechnicalFailureException;
import com.digalco.erp.shared.domain.valueobjects.address.ResidenceType;
import com.digalco.erp.shared.domain.valueobjects.geography.Country;
import com.digalco.erp.shared.domain.valueobjects.identity.IdentificationType;
import com.digalco.erp.shared.domain.valueobjects.person.PersonType;
import com.digalco.erp.shared.domain.valueobjects.shipping.TransportType;
import com.digalco.erp.shared.result.Result;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.ArgumentMatchers;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("SyncProviderUseCaseImpl (orchestration)")
class SyncProviderUseCaseImplTest {

    private ErpProviderGateway gateway;
    private LocatePaymentMethodUseCase locatePaymentMethodUseCase;
    private LocatePostalCodeUseCase locatePostalCodeUseCase;
    private CifValidatorPort cifValidator;
    private PaymentDaysValidatorPort paymentDaysValidator;
    private SyncProviderUseCaseImpl useCase;

    @BeforeEach
    void setUp() {
        gateway = mock(ErpProviderGateway.class);
        locatePaymentMethodUseCase = mock(LocatePaymentMethodUseCase.class);
        locatePostalCodeUseCase = mock(LocatePostalCodeUseCase.class);
        cifValidator = new WingestProviderCifValidator();
        paymentDaysValidator = new WingestProviderPaymentDaysValidator();
        useCase = new SyncProviderUseCaseImpl(
                gateway,
                cifValidator,
                paymentDaysValidator,
                locatePaymentMethodUseCase,
                locatePostalCodeUseCase);
    }

    // --- DTO fixtures ------------------------------------------------------

    // The canonical provider of this file is the real Wingest provider 3366 / CHG-Meridian AG.
    private static ProviderIdentificationDto identificationOf(String vatNumber) {
        return new ProviderIdentificationDto(
                Provider3366.CODE,
                new CountryDto(Provider3366.COUNTRY_CODE, Provider3366.COUNTRY_NAME),
                ResidenceType.EU, vatNumber,
                IdentificationType.NIF_IVA, PersonType.LEGAL,
                null, BigDecimal.ZERO, false,
                Provider3366.LEGAL_NAME, Provider3366.TRADE_NAME);
    }

    // An explicitly Spanish instance: the subject of the CIF-length rules is the
    // country prefix of the composed cif, so the country is part of the data.
    private static ProviderIdentificationDto identificationEs(String vatNumber) {
        return new ProviderIdentificationDto(
                Provider3366.CODE, new CountryDto("ES", "España"), ResidenceType.SPAIN, vatNumber,
                IdentificationType.NIF_CIF_NIE, PersonType.LEGAL,
                "R1", new BigDecimal("15.00"), false,
                "Proveedor S.L.", "Proveedor");
    }

    // An explicitly Portuguese instance: the composed cif carries the country prefix.
    private static ProviderIdentificationDto identificationPt(String vatNumber) {
        return new ProviderIdentificationDto(
                Provider3366.CODE, new CountryDto("PT", "Portugal"), ResidenceType.EU, vatNumber,
                IdentificationType.NIF_IVA, PersonType.LEGAL,
                "R1", new BigDecimal("15.00"), false,
                "Proveedor S.L.", "Proveedor");
    }

    private static ProviderCommercialDto commercialOf() {
        return new ProviderCommercialDto(
                "PROVIDER", "NONE", null,
                TransportType.PAID, null, "EUR");
    }

    private static ProviderDto dtoWithCommercial(ProviderCommercialDto commercial) {
        return new ProviderDto(
                identificationOf(Provider3366.VAT_NUMBER),
                commercial,
                paymentMethodOf(List.of(15, 30)),
                billingAddressOf(),
                contactOf(),
                LocalDateTime.of(2024, 1, 15, 9, 30),
                null,
                true);
    }

    private static ProviderPaymentMethodDto paymentMethodOf(List<Integer> paymentDays) {
        return new ProviderPaymentMethodDto(Provider3366.PAYMENT_METHOD_NAME, paymentDays, null, null);
    }

    private static ProviderAddressDto billingAddressOf() {
        return new ProviderAddressDto(
                null, Provider3366.STREET, null, null, null,
                Provider3366.CITY, Provider3366.POSTAL_CODE, Provider3366.PROVINCE,
                new CountryDto(Provider3366.COUNTRY_CODE, Provider3366.COUNTRY_NAME));
    }

    private static ProviderContactDto contactOf() {
        return new ProviderContactDto(
                null, Provider3366.PHONE,
                Provider3366.EMAIL,
                Provider3366.CONTACT_FIRST_NAME, Provider3366.CONTACT_LAST_NAME);
    }

    private static ProviderDto dtoOf(ProviderIdentificationDto identification,
                                     ProviderPaymentMethodDto paymentMethod,
                                     ProviderAddressDto billingAddress) {
        return new ProviderDto(
                identification,
                commercialOf(),
                paymentMethod,
                billingAddress,
                contactOf(),
                LocalDateTime.of(2024, 1, 15, 9, 30),
                null,
                true);
    }

    private static ProviderDto validDto() {
        return dtoOf(
                identificationOf(Provider3366.VAT_NUMBER),
                paymentMethodOf(List.of(15, 30)),
                billingAddressOf());
    }

    private static ProviderDto dtoWithBlankLegalName() {
        return new ProviderDto(
                new ProviderIdentificationDto(
                        Provider3366.CODE,
                        new CountryDto(Provider3366.COUNTRY_CODE, Provider3366.COUNTRY_NAME),
                        ResidenceType.EU, Provider3366.VAT_NUMBER,
                        IdentificationType.NIF_IVA, PersonType.LEGAL,
                        null, null, false,
                        "",
                        Provider3366.TRADE_NAME),
                commercialOf(),
                paymentMethodOf(List.of(15, 30)),
                billingAddressOf(),
                contactOf(),
                LocalDateTime.of(2024, 1, 15, 9, 30),
                null,
                true);
    }

    // --- Default happy-path stubs -----------------------------------------

    private void stubPaymentMethodOk() {
        when(locatePaymentMethodUseCase.locate(anyString()))
                .thenReturn(new Result.Ok<>(Provider3366.PAYMENT_METHOD));
    }

    private void stubPostalCodeOk() {
        when(locatePostalCodeUseCase.locate(any(Country.class), anyString()))
                .thenReturn(new Result.Ok<>(Provider3366.POPULATION));
    }

    private void stubGatewayOk() {
        when(gateway.save(any(Provider.class), any(PaymentMethodProjection.class), any()))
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

            ProviderDto dto = validDto();
            Result<ProviderDto, ProviderSyncError> result = useCase.execute(dto);

            assertThat(result).isInstanceOf(Result.Ok.class);
            ProviderDto returned = ((Result.Ok<ProviderDto, ProviderSyncError>) result).value();
            assertThat(returned.identification().code()).isEqualTo(Provider3366.CODE);
            assertThat(returned.identification().legalName()).isEqualTo(Provider3366.LEGAL_NAME);
        }

        @Test
        @DisplayName("structurally valid DTO with no billingAddress → postal lookup NOT called, gateway save called with null projection")
        void okPath_noBillingAddress_skipsPostalLookup() {
            stubPaymentMethodOk();
            stubGatewayOk();
            ProviderDto dto = dtoOf(
                    identificationOf(Provider3366.VAT_NUMBER),
                    paymentMethodOf(List.of(15, 30)),
                    null);

            Result<ProviderDto, ProviderSyncError> result = useCase.execute(dto);

            assertThat(result).isInstanceOf(Result.Ok.class);
            verify(locatePostalCodeUseCase, never()).locate(any(Country.class), anyString());
            verify(gateway).save(any(Provider.class), any(PaymentMethodProjection.class),
                    isNull());
        }
    }

    @Nested
    @DisplayName("DomainException handling (DTO → Domain mapping)")
    class DomainExceptionHandling {

        @Test
        @DisplayName("blank legalName → InvalidNameException → ValidationError; gateway + validators never called")
        void invalidName_becomesValidationError() {
            ProviderDto dto = dtoWithBlankLegalName();

            Result<ProviderDto, ProviderSyncError> result = useCase.execute(dto);

            assertThat(result).isInstanceOf(Result.Error.class);
            var cause = ((Result.Error<ProviderDto, ProviderSyncError>) result).cause();
            assertThat(cause).isInstanceOf(ProviderSyncError.ValidationError.class);
            assertThat(((ProviderSyncError.ValidationError) cause).message())
                    .contains("Invalid");
            verify(gateway, never()).save(any(Provider.class), any(PaymentMethodProjection.class),
                    isNull());
        }
    }

    @Nested
    @DisplayName("MalformedPayloadException handling (DTO → Domain mapping)")
    class MalformedPayloadHandling {

        @Test
        @DisplayName("an unknown providerType token → MalformedPayload; gateway + validators never called")
        void unknownProviderType_becomesMalformedPayload() {
            ProviderDto dto = dtoWithCommercial(
                    new ProviderCommercialDto("XYZ", "NONE", null, TransportType.PAID, null, "EUR"));

            Result<ProviderDto, ProviderSyncError> result = useCase.execute(dto);

            assertThat(result).isInstanceOf(Result.Error.class);
            var cause = ((Result.Error<ProviderDto, ProviderSyncError>) result).cause();
            assertThat(cause).isInstanceOf(ProviderSyncError.MalformedPayload.class);
            assertThat(((ProviderSyncError.MalformedPayload) cause).message()).contains("XYZ");
            verify(gateway, never()).save(any(Provider.class), any(PaymentMethodProjection.class),
                    isNull());
        }

        @Test
        @DisplayName("an unknown isoStatus token → MalformedPayload; gateway + validators never called")
        void unknownIsoStatus_becomesMalformedPayload() {
            ProviderDto dto = dtoWithCommercial(
                    new ProviderCommercialDto("PROVIDER", "FOO", null, TransportType.PAID, null, "EUR"));

            Result<ProviderDto, ProviderSyncError> result = useCase.execute(dto);

            assertThat(result).isInstanceOf(Result.Error.class);
            var cause = ((Result.Error<ProviderDto, ProviderSyncError>) result).cause();
            assertThat(cause).isInstanceOf(ProviderSyncError.MalformedPayload.class);
            assertThat(((ProviderSyncError.MalformedPayload) cause).message()).contains("FOO");
            verify(gateway, never()).save(any(Provider.class), any(PaymentMethodProjection.class),
                    isNull());
        }
    }

    @Nested
    @DisplayName("CIF validation (vendor preflight, Wingest varchar(20))")
    class CifValidation {

        @Test
        @DisplayName("ES vat of 21 chars → didactic ValidationError '...excede los 20...' + 0 lookup calls")
        void vat21Chars_esCif_returnsValidationError() {
            stubPaymentMethodOk();
            stubPostalCodeOk();
            ProviderDto dto = dtoOf(
                    identificationEs("X".repeat(21)),
                    paymentMethodOf(List.of(15, 30)),
                    billingAddressOf());

            Result<ProviderDto, ProviderSyncError> result = useCase.execute(dto);

            assertThat(result).isInstanceOf(Result.Error.class);
            ProviderSyncError cause =
                    ((Result.Error<ProviderDto, ProviderSyncError>) result).cause();
            assertThat(cause).isInstanceOf(ProviderSyncError.ValidationError.class);
            assertThat(((ProviderSyncError.ValidationError) cause).message())
                    .contains("20 caracteres")
                    .contains("tiene 21")
                    .contains("No se puede truncar");
            verify(locatePaymentMethodUseCase, never()).locate(anyString());
            verify(locatePostalCodeUseCase, never()).locate(any(Country.class), anyString());
            verify(gateway, never()).save(any(Provider.class), any(PaymentMethodProjection.class),
                    isNull());
        }

        @Test
        @DisplayName("vat ES de exactamente 20 chars → en el cap, happy path (persiste)")
        void vat20Chars_esCif_accepts() {
            stubPaymentMethodOk();
            stubPostalCodeOk();
            stubGatewayOk();
            ProviderDto dto = dtoOf(
                    identificationEs("Z".repeat(20)),
                    paymentMethodOf(List.of(15, 30)),
                    billingAddressOf());

            Result<ProviderDto, ProviderSyncError> result = useCase.execute(dto);

            assertThat(result).isInstanceOf(Result.Ok.class);
        }

        @Test
        @DisplayName("vat PT de 19 chars → cif compuesto 21 chars → excede el cap")
        void vat19Chars_ptComposed_returnsValidationError() {
            stubPaymentMethodOk();
            stubPostalCodeOk();
            ProviderDto dto = dtoOf(
                    identificationPt("Y".repeat(19)),
                    paymentMethodOf(List.of(15, 30)),
                    billingAddressOf());

            Result<ProviderDto, ProviderSyncError> result = useCase.execute(dto);

            assertThat(result).isInstanceOf(Result.Error.class);
            ProviderSyncError cause =
                    ((Result.Error<ProviderDto, ProviderSyncError>) result).cause();
            assertThat(cause).isInstanceOf(ProviderSyncError.ValidationError.class);
            assertThat(((ProviderSyncError.ValidationError) cause).message())
                    .contains("tiene 21");
            verify(gateway, never()).save(any(Provider.class), any(PaymentMethodProjection.class),
                    isNull());
        }

        @Test
        @DisplayName("PII: the message does NOT contain the raw cif nor the recognisable prefix")
        void errorMessage_doesNotEchoRawVat() {
            String rawVat = "ABCD" + "X".repeat(17);
            ProviderDto dto = dtoOf(
                    identificationOf(rawVat),
                    paymentMethodOf(List.of(15, 30)),
                    billingAddressOf());

            Result<ProviderDto, ProviderSyncError> result = useCase.execute(dto);

            ProviderSyncError cause =
                    ((Result.Error<ProviderDto, ProviderSyncError>) result).cause();
            assertThat(cause).isInstanceOf(ProviderSyncError.ValidationError.class);
            assertThat(((ProviderSyncError.ValidationError) cause).message())
                    .doesNotContain(rawVat)
                    .doesNotContain("ABCD");
        }
    }

    @Nested
    @DisplayName("Payment-days validation (vendor preflight, Wingest cap 2)")
    class PaymentDaysValidation {

        @Test
        @DisplayName("paymentDays of 3 → ValidationError 'Wingest sólo soporta hasta 2...'; lookups never dispatched")
        void paymentDays_three_returnsValidationError() {
            ProviderDto dto = dtoOf(
                    identificationOf(Provider3366.VAT_NUMBER),
                    paymentMethodOf(List.of(5, 15, 30)),
                    billingAddressOf());

            Result<ProviderDto, ProviderSyncError> result = useCase.execute(dto);

            assertThat(result).isInstanceOf(Result.Error.class);
            ProviderSyncError cause =
                    ((Result.Error<ProviderDto, ProviderSyncError>) result).cause();
            assertThat(cause).isInstanceOf(ProviderSyncError.ValidationError.class);
            assertThat(((ProviderSyncError.ValidationError) cause).message())
                    .contains("Wingest sólo soporta hasta 2")
                    .contains("proveedor tiene 3");
            verify(locatePaymentMethodUseCase, never()).locate(anyString());
            verify(locatePostalCodeUseCase, never()).locate(any(Country.class), anyString());
            verify(gateway, never()).save(any(Provider.class), any(PaymentMethodProjection.class),
                    isNull());
        }

        @Test
        @DisplayName("paymentDays de 2 → happy path (persiste)")
        void paymentDays_two_accepts() {
            stubPaymentMethodOk();
            stubPostalCodeOk();
            stubGatewayOk();
            ProviderDto dto = dtoOf(
                    identificationOf(Provider3366.VAT_NUMBER),
                    paymentMethodOf(List.of(15, 30)),
                    billingAddressOf());

            Result<ProviderDto, ProviderSyncError> result = useCase.execute(dto);

            assertThat(result).isInstanceOf(Result.Ok.class);
        }

        @Test
        @DisplayName("paymentDays de 0 → happy path (persiste)")
        void paymentDays_empty_accepts() {
            stubPaymentMethodOk();
            stubPostalCodeOk();
            stubGatewayOk();
            ProviderDto dto = dtoOf(
                    identificationOf(Provider3366.VAT_NUMBER),
                    paymentMethodOf(List.of()),
                    billingAddressOf());

            Result<ProviderDto, ProviderSyncError> result = useCase.execute(dto);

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

            ProviderDto dto = validDto();
            Result<ProviderDto, ProviderSyncError> result = useCase.execute(dto);

            assertThat(result).isInstanceOf(Result.Error.class);
            ProviderSyncError cause =
                    ((Result.Error<ProviderDto, ProviderSyncError>) result).cause();
            assertThat(cause).isInstanceOf(ProviderSyncError.ValidationError.class);
            assertThat(((ProviderSyncError.ValidationError) cause).message())
                    .isEqualTo("ERP Externo no tiene forma de pago 'METODO INEXISTENTE'");
            verify(locatePostalCodeUseCase, never()).locate(any(Country.class), anyString());
            verify(gateway, never()).save(any(Provider.class), any(PaymentMethodProjection.class),
                    isNull());
        }

        @Test
        @DisplayName("locatePaymentMethod returns Validation(msg) → ValidationError verbatim")
        void validation_propagatesVerbatim() {
            when(locatePaymentMethodUseCase.locate(anyString()))
                    .thenReturn(new Result.Error<>(
                            new PaymentMethodError.Validation("paymentMethod mal formado")));

            ProviderDto dto = validDto();
            Result<ProviderDto, ProviderSyncError> result = useCase.execute(dto);

            assertThat(result).isInstanceOf(Result.Error.class);
            ProviderSyncError cause =
                    ((Result.Error<ProviderDto, ProviderSyncError>) result).cause();
            assertThat(cause).isInstanceOf(ProviderSyncError.ValidationError.class);
            assertThat(((ProviderSyncError.ValidationError) cause).message())
                    .isEqualTo("paymentMethod mal formado");
            verify(locatePostalCodeUseCase, never()).locate(any(Country.class), anyString());
            verify(gateway, never()).save(any(Provider.class), any(PaymentMethodProjection.class),
                    isNull());
        }

        @Test
        @DisplayName("locatePaymentMethod returns Technical(msg) → TechnicalError verbatim")
        void technical_propagatesVerbatim() {
            when(locatePaymentMethodUseCase.locate(anyString()))
                    .thenReturn(new Result.Error<>(
                            new PaymentMethodError.Technical("JDBC pool exhausted")));

            ProviderDto dto = validDto();
            Result<ProviderDto, ProviderSyncError> result = useCase.execute(dto);

            assertThat(result).isInstanceOf(Result.Error.class);
            ProviderSyncError cause =
                    ((Result.Error<ProviderDto, ProviderSyncError>) result).cause();
            assertThat(cause).isInstanceOf(ProviderSyncError.TechnicalError.class);
            assertThat(((ProviderSyncError.TechnicalError) cause).message())
                    .isEqualTo("JDBC pool exhausted");
            verify(locatePostalCodeUseCase, never()).locate(any(Country.class), anyString());
            verify(gateway, never()).save(any(Provider.class), any(PaymentMethodProjection.class),
                    isNull());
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

            ProviderDto dto = validDto();
            Result<ProviderDto, ProviderSyncError> result = useCase.execute(dto);

            assertThat(result).isInstanceOf(Result.Error.class);
            ProviderSyncError cause =
                    ((Result.Error<ProviderDto, ProviderSyncError>) result).cause();
            assertThat(cause).isInstanceOf(ProviderSyncError.ValidationError.class);
            assertThat(((ProviderSyncError.ValidationError) cause).message())
                    .isEqualTo("postalCode con formato inválido");
            verify(gateway, never()).save(any(Provider.class), any(PaymentMethodProjection.class),
                    isNull());
        }

        @Test
        @DisplayName("locatePostalCode returns Technical(msg) → TechnicalError verbatim")
        void technical_propagatesVerbatim() {
            stubPaymentMethodOk();
            when(locatePostalCodeUseCase.locate(any(Country.class), anyString()))
                    .thenReturn(new Result.Error<>(
                            new PostalCodeError.Technical("JDBC connection timeout")));

            ProviderDto dto = validDto();
            Result<ProviderDto, ProviderSyncError> result = useCase.execute(dto);

            assertThat(result).isInstanceOf(Result.Error.class);
            ProviderSyncError cause =
                    ((Result.Error<ProviderDto, ProviderSyncError>) result).cause();
            assertThat(cause).isInstanceOf(ProviderSyncError.TechnicalError.class);
            assertThat(((ProviderSyncError.TechnicalError) cause).message())
                    .isEqualTo("JDBC connection timeout");
            verify(gateway, never()).save(any(Provider.class), any(PaymentMethodProjection.class),
                    isNull());
        }

        @Test
        @DisplayName("provider without billingAddress → locatePostalCode is NEVER invoked")
        void noBillingAddress_skipsPostalLookup() {
            stubPaymentMethodOk();
            stubGatewayOk();
            ProviderDto dto = dtoOf(
                    identificationOf(Provider3366.VAT_NUMBER),
                    paymentMethodOf(List.of(15, 30)),
                    null);

            useCase.execute(dto);

            verify(locatePostalCodeUseCase, never()).locate(any(Country.class), anyString());
        }
    }

    @Nested
    @DisplayName("the resolved ERP payment-method reference travels down to the persistence layer")
    class PaymentMethodProjectionPropagation {

        private static final PaymentMethodProjection PM_PROJECTION = Provider3366.PAYMENT_METHOD;

        @Test
        @DisplayName("the resolved projection reaches gateway.save verbatim (paymentMethodCode + description + recalculatePayments)")
        void resolvedProjection_is_forwarded_verbatim_to_the_gateway() {
            when(locatePaymentMethodUseCase.locate(anyString()))
                    .thenReturn(new Result.Ok<>(PM_PROJECTION));
            stubPostalCodeOk();
            stubGatewayOk();

            useCase.execute(validDto());

            ArgumentCaptor<PaymentMethodProjection> captor =
                    ArgumentCaptor.forClass(PaymentMethodProjection.class);
            verify(gateway).save(any(Provider.class), captor.capture(), any());
            assertThat(captor.getValue().paymentMethodCode()).isEqualTo(PM_PROJECTION.paymentMethodCode());
            assertThat(captor.getValue().description()).isEqualTo(PM_PROJECTION.description());
            assertThat(captor.getValue().recalculatePayments()).isEqualTo(PM_PROJECTION.recalculatePayments());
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
        @DisplayName("the ERP name carried by the gateway's Provider reaches the response DTO")
        void erp_payment_method_name_reaches_the_response_dto() {
            Provider erpProvider = ProviderMother.aValidProvider()
                    .withPaymentMethodName("Recibo 30/60 días")
                    .build();
            when(locatePaymentMethodUseCase.locate(anyString()))
                    .thenReturn(new Result.Ok<>(PM_PROJECTION));
            stubPostalCodeOk();
            when(gateway.save(any(Provider.class), any(PaymentMethodProjection.class), any()))
                    .thenReturn(new Result.Ok<>(erpProvider));

            Result<ProviderDto, ProviderSyncError> result = useCase.execute(validDto());

            assertThat(result).isInstanceOf(Result.Ok.class);
            ProviderDto returned = ((Result.Ok<ProviderDto, ProviderSyncError>) result).value();
            assertThat(returned.paymentMethod().paymentMethod())
                    .as("the response DTO must carry the ERP payment-method name, not a null")
                    .isEqualTo("Recibo 30/60 días");
        }
    }

    @Nested
    @DisplayName("persistence failure → wrapped as ProviderSyncError.TechnicalError")
    class PersistenceFailure {

        @Test
        @DisplayName("gateway returns Error(PersistenceFailure) → wrapped verbatim en ProviderSyncError.TechnicalError")
        void persistenceFailure_wrappedAsTechnicalError() {
            stubPaymentMethodOk();
            stubPostalCodeOk();
            when(gateway.save(any(Provider.class), any(PaymentMethodProjection.class), any()))
                    .thenReturn(new Result.Error<>(
                            new TechnicalError.PersistenceFailure("constraint violation: duplicate key")));

            ProviderDto dto = validDto();
            Result<ProviderDto, ProviderSyncError> result = useCase.execute(dto);

            assertThat(result).isInstanceOf(Result.Error.class);
            ProviderSyncError cause =
                    ((Result.Error<ProviderDto, ProviderSyncError>) result).cause();
            assertThat(cause).isInstanceOf(ProviderSyncError.TechnicalError.class);
            assertThat(((ProviderSyncError.TechnicalError) cause).message())
                    .isEqualTo("constraint violation: duplicate key");
        }
    }

    @Nested
    @DisplayName("a technical failure of the reference read is never degraded to a 422 business error")
    class TechnicalFailurePropagation {

        @Test
        @DisplayName("locatePaymentMethod throws TechnicalFailureException → it propagates untouched")
        void technicalFailureFromPaymentMethodLookup_propagatesUntouched() {
            when(locatePaymentMethodUseCase.locate(anyString()))
                    .thenThrow(new TechnicalFailureException("connectivity: db down"));

            assertThatThrownBy(() -> useCase.execute(validDto()))
                    .isInstanceOf(TechnicalFailureException.class)
                    .hasMessageContaining("connectivity");

            verify(gateway, never()).save(any(Provider.class), any(PaymentMethodProjection.class), any());
        }

        @Test
        @DisplayName("locatePostalCode throws TechnicalFailureException → it propagates untouched")
        void technicalFailureFromPostalCodeLookup_propagatesUntouched() {
            stubPaymentMethodOk();
            when(locatePostalCodeUseCase.locate(any(Country.class), anyString()))
                    .thenThrow(new TechnicalFailureException("connectivity: db down"));

            assertThatThrownBy(() -> useCase.execute(validDto()))
                    .isInstanceOf(TechnicalFailureException.class)
                    .hasMessageContaining("connectivity");

            verify(gateway, never()).save(any(Provider.class), any(PaymentMethodProjection.class), any());
        }
    }
}
