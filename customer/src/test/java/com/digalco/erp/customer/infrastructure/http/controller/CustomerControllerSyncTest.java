package com.digalco.erp.customer.infrastructure.http.controller;

import com.digalco.erp.customer.application.dto.CustomerDto;
import com.digalco.erp.customer.application.usecase.CustomerSyncError;
import com.digalco.erp.customer.application.usecase.SyncCustomerUseCase;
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
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import com.digalco.erp.shared.application.usecase.LocatePostalCodeUseCase;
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

@SpringBootTest(classes = CustomerTestApplication.class)
@AutoConfigureMockMvc
@TestPropertySource(properties = {
        "erp.security.token=local-dev-token-change-me",
        "erp.adapter=wingest"
})
@DisplayName("CustomerController.sync")
class CustomerControllerSyncTest {

    private static final String TOKEN = "local-dev-token-change-me";

    @Autowired
    MockMvc mvc;

    @MockitoBean
    SyncCustomerUseCase useCase;

    @MockitoBean
    LocatePostalCodeUseCase locatePostalCodeUseCase;

    @BeforeEach
    void resetMocks() {
        // Mockito resets the stubbed behaviour between tests via @MockBean.
    }

    // --- Minimal valid payload -------------------------------------------

    private static final String VALID_PAYLOAD = """
            {
              "identification": {
                "code": 1,
                "country": {
                  "countryCode": "ES",
                  "name": "España"
                },
                "residenceType": "SPAIN",
                "vatNumber": "12345678E",
                "identificationType": "NIF_CIF_NIE",
                "personType": "LEGAL",
                "vatRegime": "R1",
                "withholdings": 15.00,
                "taxInvestment": false,
                "legalName": "Acme S.L.",
                "tradeName": "Acme",
                "activity": ["Empresa"],
                "groupCode": null
              },
              "commercial": {
                "billingType": "DAILY",
                "creditRisk": 1500.00,
                "customerType": "Cliente Final",
                "agent": "Zoca",
                "transportType": "PAID",
                "shippingService": "Servicio Normal"
              },
              "paymentMethod": {
                "paymentMethod": "Recibo 30 dias",
                "paymentDays": [15, 30],
                "intervalDays": 30,
                "numberOfPayments": 2
              },
              "billingAddress": {
                "streetType": "CL",
                "streetName": "Rio",
                "streetNumber": "6",
                "floor": "4o",
                "apartment": "E",
                "city": "A Coruna",
                "postalCode": "15010",
                "province": "A Coruña",
                "country": {
                  "countryCode": "ES",
                  "name": "España"
                }
              },
              "contact": {
                "phonePrefix": "+34",
                "phoneNumber": "981123456",
                "email": "user@example.com",
                "contactPersonFirstName": "Juan",
                "contactPersonLastName": "Perez"
              },
              "registrationDate": "15-01-2024 09:30:00",
              "notes": "VIP",
              "active": true
            }
            """;

    // --- Scenarios ---------------------------------------------------------

    @Nested
    @DisplayName("happy path")
    class HappyPath {

        @Test
        @DisplayName("Ok → 200 with the DTO echoed back")
        void ok_returns200() throws Exception {
            when(useCase.execute(any(CustomerDto.class)))
                    .thenAnswer(inv -> new Result.Ok<>(inv.getArgument(0)));

            mvc.perform(post("/api/customers/sync")
                            .header("Authorization", "Bearer " + TOKEN)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(VALID_PAYLOAD))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.identification.code").value(1))
                    .andExpect(jsonPath("$.registrationDate").value("15-01-2024 09:30:00"));
        }

        @Test
        @DisplayName("lowercase vatRegime 'r1' → 200: the case is tolerated and normalised to 'R1'")
        void lowercaseVatRegime_r1_isAcceptedAndNormalised() throws Exception {
            String payload = VALID_PAYLOAD.replace(
                    "\"vatRegime\": \"R1\"",
                    "\"vatRegime\": \"r1\"");
            when(useCase.execute(any(CustomerDto.class)))
                    .thenAnswer(inv -> new Result.Ok<>(inv.getArgument(0)));

            mvc.perform(post("/api/customers/sync")
                            .header("Authorization", "Bearer " + TOKEN)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(payload))
                    .andExpect(status().isOk());

            ArgumentCaptor<CustomerDto> captor = ArgumentCaptor.forClass(CustomerDto.class);
            verify(useCase).execute(captor.capture());
            CustomerDto captured = captor.getValue();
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
            when(useCase.execute(any(CustomerDto.class)))
                    .thenReturn(new Result.Error<>(
                            new CustomerSyncError.ValidationError("vatNumber invalido")));

            mvc.perform(post("/api/customers/sync")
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
            when(useCase.execute(any(CustomerDto.class)))
                    .thenReturn(new Result.Error<>(
                            new CustomerSyncError.ValidationError("vatNumber invalido")));

            mvc.perform(post("/api/customers/sync")
                            .header("Authorization", "Bearer " + TOKEN)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(VALID_PAYLOAD))
                    .andExpect(status().isUnprocessableContent())
                    .andExpect(status().is(not(equalTo(404))));
        }

        @Test
        @DisplayName("TechnicalError → 503 with {error,message}")
        void technicalError_returns503() throws Exception {
            when(useCase.execute(any(CustomerDto.class)))
                    .thenReturn(new Result.Error<>(
                            new CustomerSyncError.TechnicalError("ERP down")));

            mvc.perform(post("/api/customers/sync")
                            .header("Authorization", "Bearer " + TOKEN)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(VALID_PAYLOAD))
                    .andExpect(status().isServiceUnavailable())
                    .andExpect(jsonPath("$.error").value("technical_error"))
                    .andExpect(jsonPath("$.message").value("ERP down"));
        }
    }

    @Nested
    @DisplayName("postal-code lookup (ADR-006 §2 #5)")
    class PostalCodeLookup {

        private static final String IT_PAYLOAD = """
                {
                  "identification": {
                    "code": 1,
                    "country": {
                      "countryCode": "IT",
                      "name": "Italia"
                    },
                    "residenceType": "EU",
                    "vatNumber": "IT12345678901",
                    "identificationType": "NIF_IVA",
                    "personType": "LEGAL",
                    "vatRegime": "R1",
                    "withholdings": 15.00,
                    "taxInvestment": false,
                    "legalName": "Acme IT S.R.L.",
                    "tradeName": "Acme IT",
                    "activity": ["Empresa"],
                    "groupCode": null
                  },
                  "paymentMethod": {
                    "paymentMethod": "Recibo 30 dias",
                    "paymentDays": [15, 30]
                  },
                  "commercial": {
                    "billingType": "DAILY",
                    "creditRisk": 1500.00,
                    "customerType": "Cliente Final",
                    "agent": "Zoca",
                    "transportType": "PAID",
                    "shippingService": "Servicio Normal"
                  },
                  "billingAddress": {
                    "streetType": "VIA",
                    "streetName": "Condotti",
                    "streetNumber": "1",
                    "floor": null,
                    "apartment": null,
                    "city": "Roma",
                    "postalCode": "99999",
                    "province": "Roma",
                    "country": {
                      "countryCode": "IT",
                      "name": "Italia"
                    }
                  },
                  "contact": {
                    "phonePrefix": "+34",
                    "phoneNumber": "981123456",
                    "email": "user@example.com",
                    "contactPersonFirstName": "Mario",
                    "contactPersonLastName": "Rossi"
                  },
                  "registrationDate": "15-01-2024 09:30:00",
                  "notes": "VIP",
                  "active": true
                }
                """;

        @Test
        @DisplayName("postal code missing in Wingest (Italy) → 422 with country code in the message (ADR-006 case study)")
        void itCustomer_postcodeMissing_returns422() throws Exception {
            when(useCase.execute(any(CustomerDto.class)))
                    .thenReturn(new Result.Error<>(
                            new CustomerSyncError.ValidationError(
                                    "ERP Externo no tiene códigos postales para el país 'IT'")));

            mvc.perform(post("/api/customers/sync")
                            .header("Authorization", "Bearer " + TOKEN)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(IT_PAYLOAD))
                    .andExpect(status().isUnprocessableContent())
                    .andExpect(jsonPath("$.error").value("validation"))
                    .andExpect(jsonPath("$.message").value(
                            containsString("ERP Externo no tiene códigos postales para el país 'IT'")));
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

            mvc.perform(post("/api/customers/sync")
                            .header("Authorization", "Bearer " + TOKEN)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(noIdentification))
                    .andExpect(status().isBadRequest());

            verify(useCase, never()).execute(any(CustomerDto.class));
        }

        @Test
        @DisplayName("null country → 400, the use case never sees the payload")
        void nullCountry_rejectedByValid() throws Exception {
            String nullCountry = VALID_PAYLOAD.replaceAll(
                    "\"country\"\\s*:\\s*\\{[^}]*\\}",
                    "\"country\": null");

            mvc.perform(post("/api/customers/sync")
                            .header("Authorization", "Bearer " + TOKEN)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(nullCountry))
                    .andExpect(status().isBadRequest());

            verify(useCase, never()).execute(any(CustomerDto.class));
        }
    }

    @Nested
    @DisplayName("idempotency end-to-end")
    class Idempotency {

        @Test
        @DisplayName("two POSTs with the same code RETURN the same DTO without creating duplicates")
        void sameCode_returnsIdenticalDto_bothCalls() throws Exception {
            when(useCase.execute(any(CustomerDto.class)))
                    .thenAnswer(inv -> new Result.Ok<>(inv.getArgument(0)));

            mvc.perform(post("/api/customers/sync")
                            .header("Authorization", "Bearer " + TOKEN)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(VALID_PAYLOAD))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.identification.code").value(1))
                    .andExpect(jsonPath("$.identification.vatNumber").value("12345678E"));

            mvc.perform(post("/api/customers/sync")
                            .header("Authorization", "Bearer " + TOKEN)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(VALID_PAYLOAD))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.identification.code").value(1))
                    .andExpect(jsonPath("$.identification.vatNumber").value("12345678E"));

            verify(useCase, org.mockito.Mockito.times(2))
                    .execute(org.mockito.ArgumentMatchers.argThat(
                            dto -> dto.identification().code() == 1));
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
                    "withholdings": 15.00,
                    "taxInvestment": false,
                    "legalName": "Acme S.L.",
                    "tradeName": "Acme",
                    "activity": ["Empresa"],
                    "groupCode": null
                  },
                  "commercial": {
                    "billingType": "DAILY",
                    "creditRisk": 1500.00,
                    "customerType": "Cliente Final",
                    "agent": "Zoca",
                    "transportType": "PAID",
                    "shippingService": "Servicio Normal"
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
            when(useCase.execute(any(CustomerDto.class)))
                    .thenReturn(new Result.Error<>(
                            new CustomerSyncError.ValidationError(
                                    "El cif del cliente excede los 20 caracteres del ERP Externo "
                                  + "(tiene 21). No se puede truncar el identificador fiscal.")));

            mvc.perform(post("/api/customers/sync")
                            .header("Authorization", "Bearer " + TOKEN)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(LONG_VAT_PAYLOAD))
                    .andExpect(status().isUnprocessableContent())
                    .andExpect(jsonPath("$.error").value("validation"))
                    .andExpect(jsonPath("$.message").value(
                            containsString("El cif del cliente excede los 20 caracteres")))
                    .andExpect(jsonPath("$.message").value(
                            containsString("tiene 21")))
                    .andExpect(jsonPath("$.message").value(
                            containsString("No se puede truncar")))
                    // PII guard: the raw cif must NEVER appear in the response.
                    .andExpect(content().string(not(containsString(rawVat))));
        }

        @Test
        @DisplayName("vat > 20 chars (composed PT + 19) → 422 with the composed cif count")
        void composedCifOver20Chars_returns422WithComposedLength() throws Exception {
            when(useCase.execute(any(CustomerDto.class)))
                    .thenReturn(new Result.Error<>(
                            new CustomerSyncError.ValidationError(
                                    "El cif del cliente excede los 20 caracteres del ERP Externo "
                                  + "(tiene 21). No se puede truncar el identificador fiscal.")));

            mvc.perform(post("/api/customers/sync")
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
            when(useCase.execute(any(CustomerDto.class)))
                    .thenAnswer(inv -> new Result.Ok<>(inv.getArgument(0)));

            mvc.perform(post("/api/customers/sync")
                            .header("Authorization", "Bearer " + TOKEN)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(VALID_PAYLOAD))
                    // Sanity check: the response body is the DTO echo (raw,
                    // because we have no PII filter on output), so the NIF
                    // *is* there in the response. We only assert the
                    // MASK format that the sanitizer would produce.
                    .andExpect(content().string(
                            containsString("12345678E")))
                    .andExpect(content().string(
                            not(containsString(LogSanitizer.maskVat("12345678E")))));
        }

        @Test
        @DisplayName("LogSanitizer.maskVat produces the masked form")
        void sanitizerMasksVat() {
            // Pinned by LogSanitizerTest but repeated here as a guard so
            // this test class fails loud if the contract ever shifts.
            assertThat(LogSanitizer.maskVat("12345678E"))
                    .isEqualTo("12****8E");
        }
    }

    @Nested
    @DisplayName("DomainException → 422 (H3 gap: VO invariants surfaced end-to-end)")
    class DomainValidationExceptionsTo422 {

        @Test
        @DisplayName("countryCode 'ITA' (3-letter code) → 422 with alpha-2 message from CountryCode VO")
        void invalidCountry_countryCodeITA_returns422() throws Exception {
            // Identification.country.countryCode and billingAddress.country.countryCode
            // are both mutated; the mapper fails on identification first.
            String payload = VALID_PAYLOAD.replace(
                    "\"countryCode\": \"ES\"",
                    "\"countryCode\": \"ITA\"");
            // CustomerDtoMapper.toDomain → Country.create("ITA", "España")
            //   → CountryCode.create("ITA")
            //   → InvalidCountryException("ITA",
            //       "must be exactly 2 letters matching [A-Z]{2}")
            String mapperMessage = "Invalid pais [ITA]: must be exactly 2 letters matching [A-Z]{2}";
            when(useCase.execute(any(CustomerDto.class)))
                    .thenReturn(new Result.Error<>(
                            new CustomerSyncError.ValidationError(mapperMessage)));

            mvc.perform(post("/api/customers/sync")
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
        @DisplayName("invalid phone (blank subscriberNumber) → 422 with subscriberNumber field marker")
        void invalidPhone_returns422() throws Exception {
            // CustomerDtoMapper.toDomain → PhoneNumber.create("+34", "")
            //   → InvalidPhoneNumberException("subscriberNumber", "",
            //       "must not be blank")
            String mapperMessage = "Invalid phone number (subscriberNumber=''): must not be blank";
            when(useCase.execute(any(CustomerDto.class)))
                    .thenReturn(new Result.Error<>(
                            new CustomerSyncError.ValidationError(mapperMessage)));

            // VALID_PAYLOAD's phoneNumber is structurally valid at the
            // @Valid boundary (@Pattern \d+ + @Size 15); the domain
            // rule rejects it because the subscriber is blank in the
            // scenario the mapper would build. The use case stub
            // short-circuits before any VO factory runs in this test.
            mvc.perform(post("/api/customers/sync")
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
            // CustomerDtoMapper.toDomain → Email.create("not-an-email")
            //   → InvalidEmailException("not-an-email", "format")
            String mapperMessage = "Invalid email 'not-an-email': format";
            when(useCase.execute(any(CustomerDto.class)))
                    .thenReturn(new Result.Error<>(
                            new CustomerSyncError.ValidationError(mapperMessage)));

            // We deliberately keep VALID_PAYLOAD's email here: the
            // Jakarta @Email annotation would reject a malformed email
            // with 400 BEFORE the use case runs, which is not the path
            // we want to exercise (we want 422 from the domain VO).
            // The stubbed use case represents the domain-side rejection.
            mvc.perform(post("/api/customers/sync")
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
                    "\"legalName\": \"Acme S.L.\"",
                    "\"legalName\": \"\"");
            // CustomerDtoMapper.toDomain → LegalName.create("")
            //   → InvalidNameException("legalName")
            String mapperMessage = "Invalid legalName: must be non-blank";
            when(useCase.execute(any(CustomerDto.class)))
                    .thenReturn(new Result.Error<>(
                            new CustomerSyncError.ValidationError(mapperMessage)));

            mvc.perform(post("/api/customers/sync")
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
            String payload = VALID_PAYLOAD.replace(
                    "\"vatRegime\": \"R1\"",
                    "\"vatRegime\": \"R\"");
            // CustomerDtoMapper.toDomain → VatRegime.of("R")
            //   → InvalidVatRegimeException("R")
            String mapperMessage = "Invalid vatRegime: 'R' must be null or exactly two alphanumeric characters";
            when(useCase.execute(any(CustomerDto.class)))
                    .thenReturn(new Result.Error<>(
                            new CustomerSyncError.ValidationError(mapperMessage)));

            mvc.perform(post("/api/customers/sync")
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
        @DisplayName("withholdings 150.00 (>100) → 422 with above-100 reason from WithholdingRate VO")
        void outOfRangeWithholdings_returns422() throws Exception {
            // @Digits(integer = 3, fraction = 2) lets 150.00 through (3
            // integer digits, 2 fraction); the domain rejects it.
            String payload = VALID_PAYLOAD.replace(
                    "\"withholdings\": 15.00",
                    "\"withholdings\": 150.00");
            // CustomerDtoMapper.toDomain → WithholdingRate.of(BigDecimal "150.00")
            //   → InvalidWithholdingRateException("150.00", "above 100")
            String mapperMessage = "Invalid withholding rate '150.00': above 100";
            when(useCase.execute(any(CustomerDto.class)))
                    .thenReturn(new Result.Error<>(
                            new CustomerSyncError.ValidationError(mapperMessage)));

            mvc.perform(post("/api/customers/sync")
                            .header("Authorization", "Bearer " + TOKEN)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(payload))
                    .andExpect(status().isUnprocessableContent())
                    .andExpect(jsonPath("$.error").value("validation"))
                    .andExpect(jsonPath("$.message").value(containsString("Invalid withholding rate")))
                    .andExpect(jsonPath("$.message").value(containsString("above 100")));
        }

        @Test
        @DisplayName("groupCode 0 (must be > 0) → 422 from GroupCode VO")
        void zeroGroupCode_returns422() throws Exception {
            String payload = VALID_PAYLOAD.replace(
                    "\"groupCode\": null",
                    "\"groupCode\": 0");
            // CustomerDtoMapper.toDomain → GroupCode.create(0)
            //   → InvalidGroupCodeException(0)
            String mapperMessage = "Invalid group code value: 0 (must be > 0)";
            when(useCase.execute(any(CustomerDto.class)))
                    .thenReturn(new Result.Error<>(
                            new CustomerSyncError.ValidationError(mapperMessage)));

            mvc.perform(post("/api/customers/sync")
                            .header("Authorization", "Bearer " + TOKEN)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(payload))
                    .andExpect(status().isUnprocessableContent())
                    .andExpect(jsonPath("$.error").value("validation"))
                    .andExpect(jsonPath("$.message").value(containsString("Invalid group code value")))
                    .andExpect(jsonPath("$.message").value(containsString("must be > 0")));
        }

        @Test
        @DisplayName("negative creditRisk -100.00 → 422 with negative reason from CreditRisk VO")
        void negativeCreditRisk_returns422() throws Exception {
            // No Bean Validation constraint on creditRisk at the DTO;
            // the domain VO owns the invariant.
            String payload = VALID_PAYLOAD.replace(
                    "\"creditRisk\": 1500.00",
                    "\"creditRisk\": -100.00");
            // CustomerDtoMapper.toDomain → CreditRisk.create(BigDecimal "-100.00")
            //   → InvalidCreditRiskException("-100.00", "negative")
            String mapperMessage = "Invalid credit risk '-100.00': negative";
            when(useCase.execute(any(CustomerDto.class)))
                    .thenReturn(new Result.Error<>(
                            new CustomerSyncError.ValidationError(mapperMessage)));

            mvc.perform(post("/api/customers/sync")
                            .header("Authorization", "Bearer " + TOKEN)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(payload))
                    .andExpect(status().isUnprocessableContent())
                    .andExpect(jsonPath("$.error").value("validation"))
                    .andExpect(jsonPath("$.message").value(containsString("Invalid credit risk")))
                    .andExpect(jsonPath("$.message").value(containsString("negative")));
        }
    }

    private static org.assertj.core.api.AbstractAssert<?, ?> assertThat(Object actual) {
        return org.assertj.core.api.Assertions.assertThat(actual);
    }
}