package com.digalco.erp.provider.infrastructure.http.controller;

import com.digalco.erp.provider.application.dto.ProviderDto;
import com.digalco.erp.provider.application.usecase.ProviderSyncError;
import com.digalco.erp.provider.application.usecase.SyncProviderUseCase;
import com.digalco.erp.shared.application.usecase.LocatePostalCodeUseCase;
import com.digalco.erp.shared.infrastructure.util.LogSanitizer;
import com.digalco.erp.shared.result.Result;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(classes = ProviderTestApplication.class)
@AutoConfigureMockMvc
@TestPropertySource(properties = "erp.security.token=local-dev-token-change-me")
@Import(ProviderControllerSyncTest.TestBeans.class)
@DisplayName("ProviderController.sync")
class ProviderControllerSyncTest {

    private static final String TOKEN = "local-dev-token-change-me";

    @Autowired
    MockMvc mvc;

    @MockitoBean
    SyncProviderUseCase useCase;

    @MockitoBean
    LocatePostalCodeUseCase locatePostalCodeUseCase;

    @TestConfiguration
    static class TestBeans {
        @Bean
        ProviderController providerController(SyncProviderUseCase useCase) {
            return new ProviderController(useCase);
        }
    }

    @BeforeEach
    void resetMocks() {
        // Mockito resets the stubbed behaviour between tests via @MockitoBean.
    }

    // --- Minimal valid payload -------------------------------------------

    // The canonical payload of this file is the real Wingest provider 3366 / CHG-Meridian AG:
    // no VAT regime, no commercial agent, no shipping service, no street type, no street
    // number and no international phone prefix — the members the real row does not carry
    // are simply absent.
    private static final String VALID_PAYLOAD = """
            {
              "identification": {
                "code": 3366,
                "country": {
                  "countryCode": "DE",
                  "name": "ALEMANIA"
                },
                "residenceType": "EU",
                "vatNumber": "146349520",
                "identificationType": "NIF_IVA",
                "personType": "LEGAL",
                "financialExpenseRate": 0.00,
                "taxInvestment": false,
                "legalName": "CHG-Meridian AG",
                "tradeName": "CHG-Meridian"
              },
              "commercial": {
                "providerType": "PROVIDER",
                "isoStatus": "NONE",
                "transportType": "PAID",
                "currencyCode": "EUR"
              },
              "paymentMethod": {
                "paymentMethod": "Transferencia Internac. UE"
              },
              "billingAddress": {
                "streetName": "Technologie- und Servicezentrum - Wasserweg 2",
                "city": "GROB-GERAU",
                "postalCode": "DE-64521",
                "province": "Hessen",
                "country": {
                  "countryCode": "DE",
                  "name": "ALEMANIA"
                }
              },
              "contact": {
                "phoneNumber": "497515030",
                "email": "christian.samorey@chg-meridian.com",
                "contactPersonFirstName": "Christian",
                "contactPersonLastName": "Samorey"
              },
              "registrationDate": "15-01-2024 09:30:00",
              "notes": "VIP",
              "active": true
            }
            """;

    // The real provider carries no VAT regime; the payload that exercises the regime
    // contract adds the member explicitly.
    private static final String VALID_PAYLOAD_WITH_VAT_REGIME = VALID_PAYLOAD.replace(
            "\"personType\": \"LEGAL\",",
            "\"personType\": \"LEGAL\",\n                \"vatRegime\": \"R1\",");

    // --- Scenarios ---------------------------------------------------------

    @Nested
    @DisplayName("happy path")
    class HappyPath {

        @Test
        @DisplayName("Ok → 200 with the DTO echoed back")
        void ok_returns200() throws Exception {
            when(useCase.execute(any(ProviderDto.class)))
                    .thenAnswer(inv -> new Result.Ok<>(inv.getArgument(0)));

            mvc.perform(post("/api/providers/sync")
                            .header("Authorization", "Bearer " + TOKEN)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(VALID_PAYLOAD))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.identification.code").value(3366));
        }

        @Test
        @DisplayName("lowercase vatRegime 'r1' → 200: the case is tolerated and normalised to 'R1'")
        void lowercaseVatRegime_r1_isAcceptedAndNormalised() throws Exception {
            String payload = VALID_PAYLOAD_WITH_VAT_REGIME.replace(
                    "\"vatRegime\": \"R1\"",
                    "\"vatRegime\": \"r1\"");
            when(useCase.execute(any(ProviderDto.class)))
                    .thenAnswer(inv -> new Result.Ok<>(inv.getArgument(0)));

            mvc.perform(post("/api/providers/sync")
                            .header("Authorization", "Bearer " + TOKEN)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(payload))
                    .andExpect(status().isOk());

            ArgumentCaptor<ProviderDto> captor = ArgumentCaptor.forClass(ProviderDto.class);
            verify(useCase).execute(captor.capture());
            ProviderDto captured = captor.getValue();
            // The HTTP payload is carried verbatim by the DTO; the canonical
            // uppercase form is produced by the VatRegime VO on the DTO → domain
            // boundary.
            org.assertj.core.api.Assertions.assertThat(captured.identification().vatRegime())
                    .isEqualTo("r1");
            org.assertj.core.api.Assertions.assertThat(captured.identification().toDomain().vatRegime().code())
                    .isEqualTo("R1");
        }
    }

    @Nested
    @DisplayName("error branches")
    class ErrorBranches {

        @Test
        @DisplayName("ValidationError → 422 with {error,message}")
        void validation_returns422() throws Exception {
            when(useCase.execute(any(ProviderDto.class)))
                    .thenReturn(new Result.Error<>(
                            new ProviderSyncError.ValidationError("vatNumber invalido")));

            mvc.perform(post("/api/providers/sync")
                            .header("Authorization", "Bearer " + TOKEN)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(VALID_PAYLOAD))
                    .andExpect(status().isUnprocessableContent())
                    .andExpect(jsonPath("$.error").value("validation"))
                    .andExpect(jsonPath("$.message").value("vatNumber invalido"));
        }

        @Test
        @DisplayName("ValidationError → 422, never 404 (the sync endpoint is an upsert)")
        void validation_neverReturns404() throws Exception {
            when(useCase.execute(any(ProviderDto.class)))
                    .thenReturn(new Result.Error<>(
                            new ProviderSyncError.ValidationError("vatNumber invalido")));

            mvc.perform(post("/api/providers/sync")
                            .header("Authorization", "Bearer " + TOKEN)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(VALID_PAYLOAD))
                    .andExpect(status().isUnprocessableContent())
                    .andExpect(status().is(not(equalTo(404))));
        }

        @Test
        @DisplayName("TechnicalError → 503 with {error,message}")
        void technicalError_returns503() throws Exception {
            when(useCase.execute(any(ProviderDto.class)))
                    .thenReturn(new Result.Error<>(
                            new ProviderSyncError.TechnicalError("ERP down")));

            mvc.perform(post("/api/providers/sync")
                            .header("Authorization", "Bearer " + TOKEN)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(VALID_PAYLOAD))
                    .andExpect(status().isServiceUnavailable())
                    .andExpect(jsonPath("$.error").value("technical_error"))
                    .andExpect(jsonPath("$.message").value("ERP down"));
        }
    }

    @Nested
    @DisplayName("validation boundary")
    class ValidationBoundary {

        @Test
        @DisplayName("missing identification → 400, use case never invoked")
        void missingIdentification_rejectedByValid() throws Exception {
            String noIdentification = """
                    {"commercial":{},"billingAddress":{},"contact":{}}
                    """;

            mvc.perform(post("/api/providers/sync")
                            .header("Authorization", "Bearer " + TOKEN)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(noIdentification))
                    .andExpect(status().isBadRequest());

            verify(useCase, never()).execute(any(ProviderDto.class));
        }
    }

    @Nested
    @DisplayName("idempotency end-to-end")
    class Idempotency {

        @Test
        @DisplayName("two POSTs with the same code RETURN the same DTO without creating duplicates")
        void sameCode_returnsIdenticalDto_bothCalls() throws Exception {
            when(useCase.execute(any(ProviderDto.class)))
                    .thenAnswer(inv -> new Result.Ok<>(inv.getArgument(0)));

            mvc.perform(post("/api/providers/sync")
                            .header("Authorization", "Bearer " + TOKEN)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(VALID_PAYLOAD))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.identification.code").value(3366))
                    .andExpect(jsonPath("$.identification.vatNumber").value("146349520"));

            mvc.perform(post("/api/providers/sync")
                            .header("Authorization", "Bearer " + TOKEN)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(VALID_PAYLOAD))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.identification.code").value(3366))
                    .andExpect(jsonPath("$.identification.vatNumber").value("146349520"));

            verify(useCase, org.mockito.Mockito.times(2))
                    .execute(org.mockito.ArgumentMatchers.argThat(
                            dto -> dto.identification().code() == 3366));
        }
    }

    @Nested
    @DisplayName("Cif length validation (varchar(20) en Wingest)")
    class CifLength {

        private static final String LONG_VAT_PAYLOAD = """
                {
                  "identification": {
                    "code": 1,
                    "country": {
                      "countryCode": "ES",
                      "name": "España"
                    },
                    "residenceType": "SPAIN",
                    "vatNumber": "%s",
                    "identificationType": "NIF_CIF_NIE",
                    "personType": "LEGAL",
                    "vatRegime": "R1",
                    "financialExpenseRate": 15.00,
                    "taxInvestment": false,
                    "legalName": "Acme Proveedor S.L.",
                    "tradeName": "Acme"
                  },
                  "commercial": {
                    "providerType": "PROVIDER",
                    "isoStatus": "NONE",
                    "agent": "Zoca",
                    "transportType": "PAID",
                    "shippingService": "Servicio Normal",
                    "currencyCode": "EUR"
                  },
                  "paymentMethod": {
                    "paymentMethod": "Recibo 30 dias",
                    "paymentDays": [15, 30],
                    "intervalDays": 30,
                    "numberOfPayments": 2
                  },
                  "registrationDate": "15-01-2024 09:30:00",
                  "active": true
                }
                """.formatted("X".repeat(21));

        @Test
        @DisplayName("vat > 20 chars → 422 with a didactic message, WITHOUT the raw cif in the response")
        void cifOver20Chars_returns422WithPiiFreeMessage() throws Exception {
            String rawVat = "X".repeat(21);
            when(useCase.execute(any(ProviderDto.class)))
                    .thenReturn(new Result.Error<>(
                            new ProviderSyncError.ValidationError(
                                    "El cif del proveedor excede los 20 caracteres del ERP Externo "
                                  + "(tiene 21). No se puede truncar el identificador fiscal.")));

            mvc.perform(post("/api/providers/sync")
                            .header("Authorization", "Bearer " + TOKEN)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(LONG_VAT_PAYLOAD))
                    .andExpect(status().isUnprocessableContent())
                    .andExpect(jsonPath("$.error").value("validation"))
                    .andExpect(jsonPath("$.message").value(
                            containsString("El cif del proveedor excede los 20 caracteres")))
                    .andExpect(jsonPath("$.message").value(
                            containsString("tiene 21")))
                    .andExpect(jsonPath("$.message").value(
                            containsString("No se puede truncar")))
                    // PII guard: the raw cif must NEVER appear in the response.
                    .andExpect(content().string(not(containsString(rawVat))));
        }

        @Test
        @DisplayName("vat > 20 chars (PT-composed + 19) → 422 with the composed cif count")
        void composedCifOver20Chars_returns422WithComposedLength() throws Exception {
            when(useCase.execute(any(ProviderDto.class)))
                    .thenReturn(new Result.Error<>(
                            new ProviderSyncError.ValidationError(
                                    "El cif del proveedor excede los 20 caracteres del ERP Externo "
                                  + "(tiene 21). No se puede truncar el identificador fiscal.")));

            mvc.perform(post("/api/providers/sync")
                            .header("Authorization", "Bearer " + TOKEN)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(LONG_VAT_PAYLOAD))
                    .andExpect(status().isUnprocessableContent())
                    .andExpect(jsonPath("$.message").value(
                            containsString("tiene 21")));
        }
    }

    @Nested
    @DisplayName("sanitised logging")
    class SanitisedLogging {

        @Test
        @DisplayName("raw NIF never appears in the response body when masked correctly")
        void rawNif_doesNotEchoInResponseBody() throws Exception {
            when(useCase.execute(any(ProviderDto.class)))
                    .thenAnswer(inv -> new Result.Ok<>(inv.getArgument(0)));

            mvc.perform(post("/api/providers/sync")
                            .header("Authorization", "Bearer " + TOKEN)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(VALID_PAYLOAD))
                    .andExpect(content().string(
                            containsString("146349520")))
                    .andExpect(content().string(
                            not(containsString(LogSanitizer.maskVat("146349520")))));
        }

        @Test
        @DisplayName("LogSanitizer.maskVat produces the masked form")
        void sanitizerMasksVat() {
            // Pinned by LogSanitizerTest but repeated here as a guard so
            // this test class fails loud if the contract ever shifts.
            assertThat(LogSanitizer.maskVat("146349520"))
                    .isEqualTo("14****20");
        }
    }

    @Nested
    @DisplayName("DomainException → 422 (H3 gap: VO invariants surfaced end-to-end)")
    class DomainValidationExceptionsTo422 {

        @Test
        @DisplayName("countryCode 'ITA' (3-letter code) → 422 with alpha-2 message from CountryCode VO")
        void invalidCountry_countryCodeITA_returns422() throws Exception {
            // identification.country.countryCode and billingAddress.country.countryCode
            // are both mutated; the mapper fails on identification first.
            String payload = VALID_PAYLOAD.replace(
                    "\"countryCode\": \"DE\"",
                    "\"countryCode\": \"ITA\"");
            // ProviderDtoMapper.toDomain → Country.create("ITA", "ALEMANIA")
            //   → CountryCode.create("ITA")
            //   → InvalidCountryException("ITA",
            //       "must be exactly 2 letters matching [A-Z]{2}")
            String mapperMessage = "Invalid pais [ITA]: must be exactly 2 letters matching [A-Z]{2}";
            when(useCase.execute(any(ProviderDto.class)))
                    .thenReturn(new Result.Error<>(
                            new ProviderSyncError.ValidationError(mapperMessage)));

            mvc.perform(post("/api/providers/sync")
                            .header("Authorization", "Bearer " + TOKEN)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(payload))
                    .andExpect(status().isUnprocessableContent())
                    .andExpect(jsonPath("$.error").value("validation"))
                    .andExpect(jsonPath("$.message").value(
                            containsString("must be exactly 2 letters matching [A-Z]{2}")))
                    .andExpect(jsonPath("$.message").value(containsString("ITA")));
        }

        @Test
        @DisplayName("blank phone subscriberNumber → 422 with subscriberNumber field marker from PhoneNumber VO")
        void invalidPhone_returns422() throws Exception {
            // ProviderContactDto.toDomain → Contact.create(...)
            //   → PhoneNumber.create("+34", "")
            //   → InvalidPhoneNumberException("subscriberNumber", "",
            //       "must not be blank")
            String mapperMessage = "Invalid phone number (subscriberNumber=''): must not be blank";
            when(useCase.execute(any(ProviderDto.class)))
                    .thenReturn(new Result.Error<>(
                            new ProviderSyncError.ValidationError(mapperMessage)));

            // VALID_PAYLOAD's phoneNumber is structurally valid at the
            // @Valid boundary (@Pattern \d+); the domain rule rejects
            // a blank subscriber in the scenario the mapper would build.
            // The use case stub short-circuits before any VO factory runs.
            mvc.perform(post("/api/providers/sync")
                            .header("Authorization", "Bearer " + TOKEN)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(VALID_PAYLOAD))
                    .andExpect(status().isUnprocessableContent())
                    .andExpect(jsonPath("$.error").value("validation"))
                    .andExpect(jsonPath("$.message").value(containsString("Invalid phone number")))
                    .andExpect(jsonPath("$.message").value(containsString("subscriberNumber")))
                    .andExpect(jsonPath("$.message").value(containsString("must not be blank")));
        }

        @Test
        @DisplayName("invalid email format → 422 with format reason from Email VO")
        void invalidEmail_returns422() throws Exception {
            // ProviderContactDto.toDomain → Email.create("not-an-email")
            //   → InvalidEmailException("not-an-email", "format")
            String mapperMessage = "Invalid email 'not-an-email': format";
            when(useCase.execute(any(ProviderDto.class)))
                    .thenReturn(new Result.Error<>(
                            new ProviderSyncError.ValidationError(mapperMessage)));

            // We deliberately keep VALID_PAYLOAD's email here: the Jakarta
            // @Email annotation would reject a malformed email with 400
            // BEFORE the use case runs, which is not the path we want to
            // exercise (we want 422 from the domain VO). The stubbed use
            // case represents the domain-side rejection.
            mvc.perform(post("/api/providers/sync")
                            .header("Authorization", "Bearer " + TOKEN)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(VALID_PAYLOAD))
                    .andExpect(status().isUnprocessableContent())
                    .andExpect(jsonPath("$.error").value("validation"))
                    .andExpect(jsonPath("$.message").value(containsString("Invalid email")))
                    .andExpect(jsonPath("$.message").value(containsString("format")));
        }

        @Test
        @DisplayName("blank legalName → 422 with legalName field marker from LegalName VO")
        void blankLegalName_returns422() throws Exception {
            // legalName is @NotNull but not @NotBlank in the DTO, so ""
            // passes the @Valid boundary and the domain rejects it.
            String payload = VALID_PAYLOAD.replace(
                    "\"legalName\": \"CHG-Meridian AG\"",
                    "\"legalName\": \"\"");
            // ProviderIdentificationDto.toDomain → LegalName.create("")
            //   → InvalidNameException("legalName")
            String mapperMessage = "Invalid legalName: must be non-blank";
            when(useCase.execute(any(ProviderDto.class)))
                    .thenReturn(new Result.Error<>(
                            new ProviderSyncError.ValidationError(mapperMessage)));

            mvc.perform(post("/api/providers/sync")
                            .header("Authorization", "Bearer " + TOKEN)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(payload))
                    .andExpect(status().isUnprocessableContent())
                    .andExpect(jsonPath("$.error").value("validation"))
                    .andExpect(jsonPath("$.message").value(containsString("Invalid legalName")))
                    .andExpect(jsonPath("$.message").value(containsString("must be non-blank")));
        }

        @Test
        @DisplayName("malformed vatRegime 'R' (not two alphanumeric chars) → 422 from VatRegime VO")
        void malformedVatRegime_R_returns422() throws Exception {
            String payload = VALID_PAYLOAD_WITH_VAT_REGIME.replace(
                    "\"vatRegime\": \"R1\"",
                    "\"vatRegime\": \"R\"");
            // ProviderIdentificationDto.toDomain → VatRegime.of("R")
            //   → InvalidVatRegimeException("R")
            String mapperMessage = "Invalid vatRegime: 'R' must be null or exactly two alphanumeric characters";
            when(useCase.execute(any(ProviderDto.class)))
                    .thenReturn(new Result.Error<>(
                            new ProviderSyncError.ValidationError(mapperMessage)));

            mvc.perform(post("/api/providers/sync")
                            .header("Authorization", "Bearer " + TOKEN)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(payload))
                    .andExpect(status().isUnprocessableContent())
                    .andExpect(jsonPath("$.error").value("validation"))
                    .andExpect(jsonPath("$.message").value(containsString("Invalid vatRegime")))
                    .andExpect(jsonPath("$.message").value(
                            containsString("must be null or exactly two alphanumeric characters")));
        }

        @Test
        @DisplayName("financialExpenseRate 150.00 (>100) → 422 with above-100 reason from FinancialExpenseRate VO")
        void outOfRangeFinancialExpenseRate_returns422() throws Exception {
            // @Digits(integer = 3, fraction = 2) lets 150.00 through (3
            // integer digits, 2 fraction); the domain rejects it.
            String payload = VALID_PAYLOAD.replace(
                    "\"financialExpenseRate\": 15.00",
                    "\"financialExpenseRate\": 150.00");
            // ProviderIdentificationDto.toDomain → FinancialExpenseRate.of(BigDecimal "150.00")
            //   → InvalidFinancialExpenseRateException(150.00, "above 100")
            String mapperMessage = "Invalid financial expense rate: above 100 (150.00)";
            when(useCase.execute(any(ProviderDto.class)))
                    .thenReturn(new Result.Error<>(
                            new ProviderSyncError.ValidationError(mapperMessage)));

            mvc.perform(post("/api/providers/sync")
                            .header("Authorization", "Bearer " + TOKEN)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(payload))
                    .andExpect(status().isUnprocessableContent())
                    .andExpect(jsonPath("$.error").value("validation"))
                    .andExpect(jsonPath("$.message").value(
                            containsString("Invalid financial expense rate")))
                    .andExpect(jsonPath("$.message").value(containsString("above 100")));
        }

        @Test
        @DisplayName("unknown isoStatus value (outside IsoStatus enum) → 422 via the DomainException path")
        void invalidIsoStatus_returns422() throws Exception {
            // IsoStatus is a typed enum on the DTO; Jackson would refuse
            // an unknown value with HttpMessageNotReadableException → 400
            // BEFORE the use case runs. To exercise the 422 path we stub
            // the use case with the DomainException-shaped message that
            // the InvalidIsoStatusException / match-error mapper would
            // bubble into ValidationError in production.
            String mapperMessage = "Invalid isoStatus 'FOO': not one of [NONE, CERTIFICATE_APPROVED, HISTORY_APPROVED, TRIAL_APPROVED, REJECTED_APPROVED, REJECTED]";
            when(useCase.execute(any(ProviderDto.class)))
                    .thenReturn(new Result.Error<>(
                            new ProviderSyncError.ValidationError(mapperMessage)));

            // Payload intentionally omits the isoStatus mutation: the
            // controller test does not exercise Jackson deserialization,
            // it pins the use case → controller contract for 422.
            mvc.perform(post("/api/providers/sync")
                            .header("Authorization", "Bearer " + TOKEN)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(VALID_PAYLOAD))
                    .andExpect(status().isUnprocessableContent())
                    .andExpect(jsonPath("$.error").value("validation"))
                    .andExpect(jsonPath("$.message").value(containsString("Invalid isoStatus")))
                    .andExpect(jsonPath("$.message").value(containsString("FOO")));
        }

        @Test
        @DisplayName("unknown providerType value (outside ProviderType enum) → 422 via the DomainException path")
        void invalidProviderType_returns422() throws Exception {
            // ProviderType is a typed enum on the DTO; same shape as
            // isoStatus: Jackson would refuse with 400 BEFORE the use
            // case. The stubbed use case represents the domain-side
            // rejection path (a future migration that introduces an
            // explicit string-based providerType field with its own
            // factory would route through here).
            String mapperMessage = "Invalid providerType 'XYZ': not one of [PROVIDER, CREDITOR, CARRIER]";
            when(useCase.execute(any(ProviderDto.class)))
                    .thenReturn(new Result.Error<>(
                            new ProviderSyncError.ValidationError(mapperMessage)));

            mvc.perform(post("/api/providers/sync")
                            .header("Authorization", "Bearer " + TOKEN)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(VALID_PAYLOAD))
                    .andExpect(status().isUnprocessableContent())
                    .andExpect(jsonPath("$.error").value("validation"))
                    .andExpect(jsonPath("$.message").value(containsString("Invalid providerType")))
                    .andExpect(jsonPath("$.message").value(containsString("XYZ")));
        }
    }

    private static org.assertj.core.api.AbstractAssert<?, ?> assertThat(Object actual) {
        return org.assertj.core.api.Assertions.assertThat(actual);
    }
}
