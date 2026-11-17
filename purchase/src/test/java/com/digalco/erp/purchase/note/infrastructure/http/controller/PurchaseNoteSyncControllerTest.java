package com.digalco.erp.purchase.note.infrastructure.http.controller;

import com.digalco.erp.purchase.note.application.dto.PurchaseNoteDto;
import com.digalco.erp.purchase.note.application.dto.PurchaseNoteDto;
import com.digalco.erp.purchase.note.application.usecase.PurchaseNoteAlreadyInvoicedException;
import com.digalco.erp.purchase.note.application.usecase.PurchaseNotePaymentMethodNotFoundException;
import com.digalco.erp.purchase.note.application.usecase.PurchaseNoteProductNotFoundException;
import com.digalco.erp.purchase.note.application.usecase.PurchaseNoteProviderNotFoundException;
import com.digalco.erp.purchase.note.application.usecase.SyncPurchaseNoteUseCase;
import com.digalco.erp.purchase.note.domain.exception.InvalidPurchaseNoteValueException;
import com.digalco.erp.purchase.note.domain.model.vo.PurchaseNoteId;
import com.digalco.erp.shared.domain.exception.MalformedPayloadException;
import com.digalco.erp.shared.domain.exception.TechnicalFailureException;
import com.digalco.erp.shared.infrastructure.security.ApplicationSecurityProperties;
import com.digalco.erp.shared.infrastructure.http.GlobalExceptionHandler;
import com.digalco.erp.shared.infrastructure.security.SecurityConfig;
import com.digalco.erp.shared.infrastructure.security.SwaggerUserDetailsService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(PurchaseNoteSyncController.class)
@AutoConfigureMockMvc
@Import({SecurityConfig.class, SwaggerUserDetailsService.class,
        GlobalExceptionHandler.class, PurchaseNoteSyncControllerTest.TestBeans.class})
@EnableConfigurationProperties(ApplicationSecurityProperties.class)
@TestPropertySource(properties = "erp.security.token=local-dev-token-change-me")
@DisplayName("PurchaseNoteSyncController.sync")
class PurchaseNoteSyncControllerTest {

    private static final String TOKEN = "local-dev-token-change-me";

    private static final String VALID_PAYLOAD = """
            {
              "exercise": 2026,
              "series": "MAIN",
              "number": 42,
              "dates": {
                "issueDate": "01-03-2026",
                "deliveryDate": "05-03-2026",
                "orderDate": "25-02-2026"
              },
              "references": {},
              "provider": {"code": 42, "tradeName": "Proveedor Uno"},
              "paymentMethod": {"paymentMethod": "C1"},
              "taxConfiguration": {
                "vatRegime": "R1",
                "vatExemption": "NONE",
                "vatRates": [{"vatType": "STANDARD", "percentage": 21.00}]
              },
              "totals": {
                "taxableBase": 30.00,
                "taxAmount": 6.30,
                "withholdingAmount": 0.00,
                "total": 36.30,
                "breakdown": [
                  {"vatType": "STANDARD", "percentage": 21.00, "taxableBase": 30.00,
                   "taxAmount": 6.30, "totalAmount": 36.30}
                ]
              },
              "observations": {},
              "currency": {"currency": "EUR"},
              "lines": [
                {
                  "lineNumber": 1,
                  "sku": "ART-1",
                  "description": "Materia prima",
                  "weight": 1.500,
                  "quantity": 2.000,
                  "warrantyDays": -1,
                  "pricing": {
                    "unitCost": 10.00,
                    "unitPrice": 15.00,
                    "discount": {"kind": "NONE"}
                  },
                  "taxInfo": {"vatType": "STANDARD", "vatRate": 21.00}
                }
              ]
            }
            """;

    // The note the use case returns: the state that the external ERP really holds.
    private static final PurchaseNoteDto PERSISTED_NOTE = new PurchaseNoteDto(
            2026,
            "MAIN",
            42,
            new PurchaseNoteDto.Dates(LocalDate.of(2026, 3, 1), null, LocalDate.of(2026, 2, 25)),
            new PurchaseNoteDto.References(null, null, null),
            new PurchaseNoteDto.Provider(42, null),
            null,
            new PurchaseNoteDto.PaymentMethod("Contado", null, null, null),
            null,
            new PurchaseNoteDto.TaxConfiguration("R1", "NONE",
                    List.of(new PurchaseNoteDto.VatRate("STANDARD", new BigDecimal("21.00"))), null),
            new PurchaseNoteDto.Totals(new BigDecimal("30.00"), new BigDecimal("6.30"),
                    new BigDecimal("0.00"), new BigDecimal("36.30"),
                    List.of(new PurchaseNoteDto.BreakdownLine("STANDARD", new BigDecimal("21.00"),
                            new BigDecimal("30.00"), new BigDecimal("6.30"), new BigDecimal("36.30")))),
            null,
            new PurchaseNoteDto.Observations(null, null),
            new PurchaseNoteDto.Currency("EUR", null),
            List.of(new PurchaseNoteDto.Line(
                    1,
                    "ART-1",
                    "Materia prima",
                    new BigDecimal("1.500"),
                    new BigDecimal("2.000"),
                    null,
                    new PurchaseNoteDto.Pricing(new BigDecimal("10.00"), new BigDecimal("15.00"),
                            new PurchaseNoteDto.Discount("NONE", List.of(), null)),
                    new PurchaseNoteDto.TaxInfo("STANDARD", new BigDecimal("21.00")),
                    List.of(),
                    List.of())));

    // Datom sends the code of the carrier as text, exactly as it is sent today.
    private static final String CARRIER_AS_TEXT_PAYLOAD = """
            {
              "exercise": 2026,
              "series": "MAIN",
              "number": 42,
              "dates": {
                "issueDate": "01-03-2026",
                "deliveryDate": "05-03-2026",
                "orderDate": "25-02-2026"
              },
              "references": {},
              "provider": {"code": 42, "tradeName": "Proveedor Uno"},
              "paymentMethod": {"paymentMethod": "C1"},
              "taxConfiguration": {
                "vatRegime": "R1",
                "vatExemption": "NONE",
                "vatRates": [{"vatType": "STANDARD", "percentage": 21.00}]
              },
              "totals": {
                "taxableBase": 30.00,
                "taxAmount": 6.30,
                "withholdingAmount": 0.00,
                "total": 36.30,
                "breakdown": [
                  {"vatType": "STANDARD", "percentage": 21.00, "taxableBase": 30.00,
                   "taxAmount": 6.30, "totalAmount": 36.30}
                ]
              },
              "shippingDetails": {"transportType": "PAID", "carrier": {"code": "7", "name": "Seur"}},
              "observations": {},
              "currency": {"currency": "EUR"},
              "lines": [
                {
                  "lineNumber": 1,
                  "sku": "ART-1",
                  "description": "Materia prima",
                  "weight": 1.500,
                  "quantity": 2.000,
                  "warrantyDays": -1,
                  "pricing": {
                    "unitCost": 10.00,
                    "unitPrice": 15.00,
                    "discount": {"kind": "NONE"}
                  },
                  "taxInfo": {"vatType": "STANDARD", "vatRate": 21.00}
                }
              ]
            }
            """;

    @Autowired
    MockMvc mvc;
    @MockitoBean
    SyncPurchaseNoteUseCase useCase;

    @TestConfiguration
    static class TestBeans {

        @Bean
        PurchaseNoteSyncController purchaseNoteSyncController(SyncPurchaseNoteUseCase useCase) {
            return new PurchaseNoteSyncController(useCase);
        }
    }

    @Nested
    @DisplayName("happy path")
    class HappyPath {

        @Test
        @DisplayName("a valid purchase note returns 200 with the rehydrated purchase note")
        void validPurchaseNote_returns200WithTheRehydratedPurchaseNote() throws Exception {
            when(useCase.execute(any(PurchaseNoteDto.class)))
                    .thenReturn(PERSISTED_NOTE);

            mvc.perform(post("/api/purchase-notes/sync")
                            .header("Authorization", "Bearer " + TOKEN)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(VALID_PAYLOAD))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.exercise").value(2026))
                    .andExpect(jsonPath("$.series").value("MAIN"))
                    .andExpect(jsonPath("$.number").value(42))
                    .andExpect(jsonPath("$.provider.code").value(42))
                    .andExpect(jsonPath("$.totals.taxableBase").value(30.00))
                    .andExpect(jsonPath("$.totals.total").value(36.30))
                    .andExpect(jsonPath("$.lines[0].lineNumber").value(1))
                    .andExpect(jsonPath("$.lines[0].sku").value("ART-1"))
                    .andExpect(jsonPath("$.lines[0].quantity").value(2.000))
                    .andExpect(jsonPath("$.currency.currency").value("EUR"));
        }

        @Test
        @DisplayName("the response is the whole document and not only the identity of the note")
        void theResponseIsTheWholeDocumentAndNotOnlyTheIdentityOfTheNote() throws Exception {
            when(useCase.execute(any(PurchaseNoteDto.class)))
                    .thenReturn(PERSISTED_NOTE);

            String body = mvc.perform(post("/api/purchase-notes/sync")
                            .header("Authorization", "Bearer " + TOKEN)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(VALID_PAYLOAD))
                    .andExpect(status().isOk())
                    .andReturn().getResponse().getContentAsString();

            assertThat(body).contains("\"lines\"").contains("\"totals\"").contains("\"currency\"");
        }

        @Test
        @DisplayName("the command reaches the use case with the whole payload of Datom")
        void theCommandReachesTheUseCaseWithTheWholePayload() throws Exception {
            when(useCase.execute(any(PurchaseNoteDto.class)))
                    .thenReturn(PERSISTED_NOTE);

            mvc.perform(post("/api/purchase-notes/sync")
                            .header("Authorization", "Bearer " + TOKEN)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(VALID_PAYLOAD))
                    .andExpect(status().isOk());

            ArgumentCaptor<PurchaseNoteDto> captor = ArgumentCaptor.forClass(PurchaseNoteDto.class);
            verify(useCase).execute(captor.capture());
            PurchaseNoteDto command = captor.getValue();
            assertThat(command.exercise()).isEqualTo(2026);
            assertThat(command.series()).isEqualTo("MAIN");
            assertThat(command.number()).isEqualTo(42);
            assertThat(command.dates().issueDate()).isEqualTo(LocalDate.of(2026, 3, 1));
            assertThat(command.dates().orderDate()).isEqualTo(LocalDate.of(2026, 2, 25));
            assertThat(command.provider().code()).isEqualTo(42);
            assertThat(command.provider().tradeName()).isEqualTo("Proveedor Uno");
            assertThat(command.paymentMethod().paymentMethod()).isEqualTo("C1");
            assertThat(command.taxConfiguration().vatRegime()).isEqualTo("R1");
            assertThat(command.taxConfiguration().vatExemption()).isEqualTo("NONE");
            assertThat(command.taxConfiguration().vatRates()).hasSize(1);
            assertThat(command.taxConfiguration().vatRates().get(0).vatType()).isEqualTo("STANDARD");
            assertThat(command.totals().taxableBase()).isEqualByComparingTo("30.00");
            assertThat(command.totals().taxAmount()).isEqualByComparingTo("6.30");
            assertThat(command.totals().total()).isEqualByComparingTo("36.30");
            assertThat(command.totals().breakdown()).hasSize(1);
            assertThat(command.currency().currency()).isEqualTo("EUR");
            assertThat(command.lines()).hasSize(1);
            assertThat(command.lines().get(0).lineNumber()).isEqualTo(1);
            assertThat(command.lines().get(0).sku()).isEqualTo("ART-1");
            assertThat(command.lines().get(0).quantity()).isEqualByComparingTo("2.000");
            assertThat(command.lines().get(0).pricing().unitPrice()).isEqualByComparingTo("15.00");
            assertThat(command.lines().get(0).taxInfo().vatType()).isEqualTo("STANDARD");
        }
    }

    @Nested
    @DisplayName("error branches")
    class ErrorBranches {

        @Test
        @DisplayName("an already invoiced note returns 409 with {error,message}")
        void alreadyInvoiced_returns409() throws Exception {
            when(useCase.execute(any(PurchaseNoteDto.class)))
                    .thenThrow(new PurchaseNoteAlreadyInvoicedException(PurchaseNoteId.create(2026, 42)));

            mvc.perform(post("/api/purchase-notes/sync")
                            .header("Authorization", "Bearer " + TOKEN)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(VALID_PAYLOAD))
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.error").value("already_invoiced"))
                    .andExpect(jsonPath("$.message").value(containsString("already invoiced")));
        }

        @Test
        @DisplayName("an unknown provider returns 422 with error provider_not_found")
        void unknownProvider_returns422WithProviderNotFound() throws Exception {
            when(useCase.execute(any(PurchaseNoteDto.class)))
                    .thenThrow(new PurchaseNoteProviderNotFoundException(42));

            mvc.perform(post("/api/purchase-notes/sync")
                            .header("Authorization", "Bearer " + TOKEN)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(VALID_PAYLOAD))
                    .andExpect(status().isUnprocessableContent())
                    .andExpect(jsonPath("$.error").value("provider_not_found"))
                    .andExpect(jsonPath("$.message").value(containsString("42")));
        }

        @Test
        @DisplayName("an unknown payment method returns 422 with error payment_method_not_found")
        void unknownPaymentMethod_returns422WithPaymentMethodNotFound() throws Exception {
            when(useCase.execute(any(PurchaseNoteDto.class)))
                    .thenThrow(new PurchaseNotePaymentMethodNotFoundException("C1"));

            mvc.perform(post("/api/purchase-notes/sync")
                            .header("Authorization", "Bearer " + TOKEN)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(VALID_PAYLOAD))
                    .andExpect(status().isUnprocessableContent())
                    .andExpect(jsonPath("$.error").value("payment_method_not_found"))
                    .andExpect(jsonPath("$.message").value(containsString("C1")));
        }

        @Test
        @DisplayName("an unknown product returns 422 with error product_not_found")
        void unknownProduct_returns422WithProductNotFound() throws Exception {
            when(useCase.execute(any(PurchaseNoteDto.class)))
                    .thenThrow(new PurchaseNoteProductNotFoundException(List.of("ART-1")));

            mvc.perform(post("/api/purchase-notes/sync")
                            .header("Authorization", "Bearer " + TOKEN)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(VALID_PAYLOAD))
                    .andExpect(status().isUnprocessableContent())
                    .andExpect(jsonPath("$.error").value("product_not_found"))
                    .andExpect(jsonPath("$.message").value(containsString("ART-1")));
        }

        @Test
        @DisplayName("a broken domain invariant returns 400 with error validation")
        void brokenDomainInvariant_returns400WithValidation() throws Exception {
            when(useCase.execute(any(PurchaseNoteDto.class)))
                    .thenThrow(new InvalidPurchaseNoteValueException("lines", "99.00",
                            "does not match the sum of the line totals '30.00'"));

            mvc.perform(post("/api/purchase-notes/sync")
                            .header("Authorization", "Bearer " + TOKEN)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(VALID_PAYLOAD))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.error").value("validation"))
                    .andExpect(jsonPath("$.message").value(containsString("99.00")));
        }

        @Test
        @DisplayName("a malformed payload returns 400 with error validation")
        void malformedPayload_returns400WithValidation() throws Exception {
            when(useCase.execute(any(PurchaseNoteDto.class)))
                    .thenThrow(new MalformedPayloadException("the payload is malformed") {
                    });

            mvc.perform(post("/api/purchase-notes/sync")
                            .header("Authorization", "Bearer " + TOKEN)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(VALID_PAYLOAD))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.error").value("validation"));
        }

        @Test
        @DisplayName("a technical failure of the ERP returns 503 with error technical_error")
        void technicalFailure_returns503WithTechnicalError() throws Exception {
            when(useCase.execute(any(PurchaseNoteDto.class)))
                    .thenThrow(new TechnicalFailureException("connectivity: db down"));

            mvc.perform(post("/api/purchase-notes/sync")
                            .header("Authorization", "Bearer " + TOKEN)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(VALID_PAYLOAD))
                    .andExpect(status().isServiceUnavailable())
                    .andExpect(jsonPath("$.error").value("technical_error"))
                    .andExpect(jsonPath("$.message").value(containsString("connectivity")));
        }
    }

    @Nested
    @DisplayName("validation boundary")
    class ValidationBoundary {

        @Test
        @DisplayName("malformed JSON returns 400 and never invokes the use case")
        void malformedJson_returns400WithoutInvokingUseCase() throws Exception {
            mvc.perform(post("/api/purchase-notes/sync")
                            .header("Authorization", "Bearer " + TOKEN)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"exercise\": 2026,"))
                    .andExpect(status().isBadRequest());

            verify(useCase, never()).execute(any(PurchaseNoteDto.class));
        }

        @Test
        @DisplayName("a missing mandatory field returns 400 and never invokes the use case")
        void missingMandatoryField_returns400WithoutInvokingUseCase() throws Exception {
            mvc.perform(post("/api/purchase-notes/sync")
                            .header("Authorization", "Bearer " + TOKEN)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(VALID_PAYLOAD.replace("\"series\": \"MAIN\",", "")))
                    .andExpect(status().isBadRequest());

            verify(useCase, never()).execute(any(PurchaseNoteDto.class));
        }
    }

    @Nested
    @DisplayName("carrier code as text")
    class CarrierCodeAsText {

        @Test
        @DisplayName("the code of the carrier sent as text is not rejected with 400")
        void theCarrierCodeSentAsTextIsNotRejectedWith400() throws Exception {
            when(useCase.execute(any(PurchaseNoteDto.class)))
                    .thenReturn(PERSISTED_NOTE);

            int status = mvc.perform(post("/api/purchase-notes/sync")
                            .header("Authorization", "Bearer " + TOKEN)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(CARRIER_AS_TEXT_PAYLOAD))
                    .andReturn().getResponse().getStatus();

            assertThat(status)
                    .as("Datom sends the code of the carrier as text and the contract must accept it")
                    .isNotEqualTo(400);
        }

        @Test
        @DisplayName("the code of the carrier sent as text reaches the use case as a number")
        void theCarrierCodeSentAsTextReachesTheUseCaseAsANumber() throws Exception {
            when(useCase.execute(any(PurchaseNoteDto.class)))
                    .thenReturn(PERSISTED_NOTE);

            mvc.perform(post("/api/purchase-notes/sync")
                            .header("Authorization", "Bearer " + TOKEN)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(CARRIER_AS_TEXT_PAYLOAD))
                    .andExpect(status().isOk());

            ArgumentCaptor<PurchaseNoteDto> captor = ArgumentCaptor.forClass(PurchaseNoteDto.class);
            verify(useCase).execute(captor.capture());
            assertThat(captor.getValue().shippingDetails().carrier().code()).isEqualTo(7);
        }
    }

    @Nested
    @DisplayName("security")
    class Security {

        @Test
        @DisplayName("a request without a Bearer token returns 401")
        void missingToken_returns401() throws Exception {
            mvc.perform(post("/api/purchase-notes/sync")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(VALID_PAYLOAD))
                    .andExpect(status().isUnauthorized());
        }
    }
}
