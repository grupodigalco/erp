package com.digalco.erp.catalog.infrastructure.http.controller;

import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.digalco.erp.catalog.application.dto.ProductDto;
import com.digalco.erp.catalog.application.usecase.ProductSyncError;
import com.digalco.erp.catalog.application.usecase.SyncProductUseCase;
import com.digalco.erp.shared.result.Result;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(classes = ProductTestApplication.class)
@AutoConfigureMockMvc
@TestPropertySource(properties = "erp.security.token=local-dev-token-change-me")
@DisplayName("ProductController.sync")
class ProductControllerSyncTest {

    private static final String TOKEN = "local-dev-token-change-me";

    @Autowired
    MockMvc mvc;

    @MockitoBean
    SyncProductUseCase useCase;

    private static final String VALID_PAYLOAD = """
            {
              "sku": "PROD-0001",
              "name": "Taladro percutor 800W",
              "description": "Taladro percutor de 800 W con percusión",
              "warrantyDays": 24,
              "obsolete": false,
              "notes": "",
              "category": "HERRAMIENTAS",
              "type": "CATALOG",
              "serialTracked": true,
              "intrastatCode": "1",
              "vatType": "STANDARD"
            }
            """;

    @Nested
    @DisplayName("happy path")
    class HappyPath {

        @Test
        @DisplayName("Ok → 200 with the DTO echoed back")
        void ok_returns200WithSerializedDto() throws Exception {
            when(useCase.execute(any(ProductDto.class)))
                    .thenAnswer(inv -> new Result.Ok<>(inv.getArgument(0)));

            mvc.perform(post("/api/products/sync")
                            .header("Authorization", "Bearer " + TOKEN)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(VALID_PAYLOAD))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.sku").value("PROD-0001"))
                    .andExpect(jsonPath("$.name").value("Taladro percutor 800W"))
                    .andExpect(jsonPath("$.description").value("Taladro percutor de 800 W con percusión"))
                    .andExpect(jsonPath("$.warrantyDays").value(24))
                    .andExpect(jsonPath("$.obsolete").value(false))
                    .andExpect(jsonPath("$.notes").value(""))
                    .andExpect(jsonPath("$.category").value("HERRAMIENTAS"))
                    .andExpect(jsonPath("$.type").value("CATALOG"))
                    .andExpect(jsonPath("$.serialTracked").value(true))
                    .andExpect(jsonPath("$.intrastatCode").value("1"))
                    .andExpect(jsonPath("$.vatType").value("STANDARD"));
        }
    }

    @Nested
    @DisplayName("error branches")
    class ErrorBranches {

        @Test
        @DisplayName("ValidationError → 422 with {error,message}")
        void validation_returns422() throws Exception {
            when(useCase.execute(any(ProductDto.class)))
                    .thenReturn(new Result.Error<>(
                            new ProductSyncError.ValidationError("Invalid sku: must not be blank")));

            mvc.perform(post("/api/products/sync")
                            .header("Authorization", "Bearer " + TOKEN)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(VALID_PAYLOAD))
                    .andExpect(status().isUnprocessableContent())
                    .andExpect(jsonPath("$.error").value("validation"))
                    .andExpect(jsonPath("$.message").value(containsString("must not be blank")));
        }

        @Test
        @DisplayName("TechnicalError → 503")
        void technicalError_returns503() throws Exception {
            when(useCase.execute(any(ProductDto.class)))
                    .thenReturn(new Result.Error<>(
                            new ProductSyncError.TechnicalError("erp down")));

            mvc.perform(post("/api/products/sync")
                            .header("Authorization", "Bearer " + TOKEN)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(VALID_PAYLOAD))
                    .andExpect(status().isServiceUnavailable());
        }

        @Test
        @DisplayName("TechnicalError → 503 with {error:technical_error,message}")
        void technicalError_returns503WithCanonicalBody() throws Exception {
            when(useCase.execute(any(ProductDto.class)))
                    .thenReturn(new Result.Error<>(
                            new ProductSyncError.TechnicalError("erp down")));

            mvc.perform(post("/api/products/sync")
                            .header("Authorization", "Bearer " + TOKEN)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(VALID_PAYLOAD))
                    .andExpect(status().isServiceUnavailable())
                    .andExpect(jsonPath("$.error").value("technical_error"))
                    .andExpect(jsonPath("$.message").value("erp down"));
        }

        @Test
        @DisplayName("ValidationError → 422 with {error:validation,message}")
        void validation_returns422WithCanonicalBody() throws Exception {
            when(useCase.execute(any(ProductDto.class)))
                    .thenReturn(new Result.Error<>(
                            new ProductSyncError.ValidationError("Invalid sku: must not be blank")));

            mvc.perform(post("/api/products/sync")
                            .header("Authorization", "Bearer " + TOKEN)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(VALID_PAYLOAD))
                    .andExpect(status().isUnprocessableContent())
                    .andExpect(jsonPath("$.error").value("validation"))
                    .andExpect(jsonPath("$.message").value(containsString("must not be blank")));
        }

        @Test
        @DisplayName("ValidationError → 422 and never 404")
        void validation_neverReturns404() throws Exception {
            when(useCase.execute(any(ProductDto.class)))
                    .thenReturn(new Result.Error<>(
                            new ProductSyncError.ValidationError("Invalid sku: must not be blank")));

            var response = mvc.perform(post("/api/products/sync")
                            .header("Authorization", "Bearer " + TOKEN)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(VALID_PAYLOAD))
                    .andExpect(status().isUnprocessableContent())
                    .andReturn();

            assertThat(response.getResponse().getStatus()).isNotEqualTo(404);
        }
    }

    @Nested
    @DisplayName("validation boundary")
    class ValidationBoundary {

        private static String jsonOrNull(String value) {
            return value == null ? "null" : "\"" + value + "\"";
        }

        private static String payloadWith(String sku, String name, String category, String type) {
            return """
                    {
                      "sku": %s,
                      "name": %s,
                      "description": "Taladro percutor de 800 W con percusión",
                      "warrantyDays": 24,
                      "obsolete": false,
                      "notes": "",
                      "category": %s,
                      "type": %s,
                      "serialTracked": true,
                      "intrastatCode": "1",
                      "vatType": "STANDARD"
                    }
                    """.formatted(jsonOrNull(sku), jsonOrNull(name), jsonOrNull(category), jsonOrNull(type));
        }

        @Test
        @DisplayName("malformed JSON → 400")
        void malformedJson_returns400() throws Exception {
            mvc.perform(post("/api/products/sync")
                            .header("Authorization", "Bearer " + TOKEN)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"sku\": \"PROD-0001\","))
                    .andExpect(status().isBadRequest());

            verify(useCase, never()).execute(any(ProductDto.class));
        }

        // The stub is lenient on purpose: when the payload is rejected at the
        // web layer the use case is never invoked, so the stub stays unused.
        private void stubUseCaseOk() {
            lenient().when(useCase.execute(any(ProductDto.class)))
                    .thenAnswer(inv -> new Result.Ok<>(inv.getArgument(0)));
        }

        @Test
        @DisplayName("sku absent → 400 and the use case is not invoked")
        void absentSku_returns400WithoutInvokingUseCase() throws Exception {
            stubUseCaseOk();

            mvc.perform(post("/api/products/sync")
                            .header("Authorization", "Bearer " + TOKEN)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(payloadWith(null, "Taladro percutor 800W", "HERRAMIENTAS", "CATALOG")))
                    .andExpect(status().isBadRequest());

            verify(useCase, never()).execute(any(ProductDto.class));
        }

        @Test
        @DisplayName("blank sku → 400 and the use case is not invoked")
        void blankSku_returns400WithoutInvokingUseCase() throws Exception {
            stubUseCaseOk();

            mvc.perform(post("/api/products/sync")
                            .header("Authorization", "Bearer " + TOKEN)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(payloadWith("", "Taladro percutor 800W", "HERRAMIENTAS", "CATALOG")))
                    .andExpect(status().isBadRequest());

            verify(useCase, never()).execute(any(ProductDto.class));
        }

        @Test
        @DisplayName("name absent → 400 and the use case is not invoked")
        void absentName_returns400WithoutInvokingUseCase() throws Exception {
            stubUseCaseOk();

            mvc.perform(post("/api/products/sync")
                            .header("Authorization", "Bearer " + TOKEN)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(payloadWith("PROD-0001", null, "HERRAMIENTAS", "CATALOG")))
                    .andExpect(status().isBadRequest());

            verify(useCase, never()).execute(any(ProductDto.class));
        }

        @Test
        @DisplayName("blank name → 400 and the use case is not invoked")
        void blankName_returns400WithoutInvokingUseCase() throws Exception {
            stubUseCaseOk();

            mvc.perform(post("/api/products/sync")
                            .header("Authorization", "Bearer " + TOKEN)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(payloadWith("PROD-0001", "", "HERRAMIENTAS", "CATALOG")))
                    .andExpect(status().isBadRequest());

            verify(useCase, never()).execute(any(ProductDto.class));
        }

        @Test
        @DisplayName("category absent → 400 and the use case is not invoked")
        void absentCategory_returns400WithoutInvokingUseCase() throws Exception {
            stubUseCaseOk();

            mvc.perform(post("/api/products/sync")
                            .header("Authorization", "Bearer " + TOKEN)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(payloadWith("PROD-0001", "Taladro percutor 800W", null, "CATALOG")))
                    .andExpect(status().isBadRequest());

            verify(useCase, never()).execute(any(ProductDto.class));
        }

        @Test
        @DisplayName("blank category → 400 and the use case is not invoked")
        void blankCategory_returns400WithoutInvokingUseCase() throws Exception {
            stubUseCaseOk();

            mvc.perform(post("/api/products/sync")
                            .header("Authorization", "Bearer " + TOKEN)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(payloadWith("PROD-0001", "Taladro percutor 800W", "", "CATALOG")))
                    .andExpect(status().isBadRequest());

            verify(useCase, never()).execute(any(ProductDto.class));
        }

        @Test
        @DisplayName("type absent → 400 and the use case is not invoked")
        void absentType_returns400WithoutInvokingUseCase() throws Exception {
            stubUseCaseOk();

            mvc.perform(post("/api/products/sync")
                            .header("Authorization", "Bearer " + TOKEN)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(payloadWith("PROD-0001", "Taladro percutor 800W", "HERRAMIENTAS", null)))
                    .andExpect(status().isBadRequest());

            verify(useCase, never()).execute(any(ProductDto.class));
        }

        @Test
        @DisplayName("blank type → 400 and the use case is not invoked")
        void blankType_returns400WithoutInvokingUseCase() throws Exception {
            stubUseCaseOk();

            mvc.perform(post("/api/products/sync")
                            .header("Authorization", "Bearer " + TOKEN)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(payloadWith("PROD-0001", "Taladro percutor 800W", "HERRAMIENTAS", "")))
                    .andExpect(status().isBadRequest());

            verify(useCase, never()).execute(any(ProductDto.class));
        }

        @Test
        @DisplayName("vatType absent → 400 and the use case is not invoked")
        void absentVatType_returns400WithoutInvokingUseCase() throws Exception {
            stubUseCaseOk();

            mvc.perform(post("/api/products/sync")
                            .header("Authorization", "Bearer " + TOKEN)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(VALID_PAYLOAD.replace("\"vatType\": \"STANDARD\"", "\"vatType\": null")))
                    .andExpect(status().isBadRequest());

            verify(useCase, never()).execute(any(ProductDto.class));
        }

        @Test
        @DisplayName("blank vatType → 400 and the use case is not invoked")
        void blankVatType_returns400WithoutInvokingUseCase() throws Exception {
            stubUseCaseOk();

            mvc.perform(post("/api/products/sync")
                            .header("Authorization", "Bearer " + TOKEN)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(VALID_PAYLOAD.replace("\"vatType\": \"STANDARD\"", "\"vatType\": \"\"")))
                    .andExpect(status().isBadRequest());

            verify(useCase, never()).execute(any(ProductDto.class));
        }
    }

    @Nested
    @DisplayName("end-to-end idempotency")
    class Idempotency {

        @Test
        @DisplayName("two POSTs with the same payload invoke the use case twice and return the same DTO")
        void samePayload_callsUseCaseTwiceWithSameResult() throws Exception {
            when(useCase.execute(any(ProductDto.class)))
                    .thenAnswer(inv -> new Result.Ok<>(inv.getArgument(0)));

            mvc.perform(post("/api/products/sync")
                            .header("Authorization", "Bearer " + TOKEN)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(VALID_PAYLOAD))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.sku").value("PROD-0001"))
                    .andExpect(jsonPath("$.warrantyDays").value(24));

            mvc.perform(post("/api/products/sync")
                            .header("Authorization", "Bearer " + TOKEN)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(VALID_PAYLOAD))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.sku").value("PROD-0001"))
                    .andExpect(jsonPath("$.warrantyDays").value(24));

            verify(useCase, times(2)).execute(any(ProductDto.class));
        }
    }

    @Nested
    @DisplayName("sanitised logging")
    class SanitisedLogging {

        private ch.qos.logback.classic.Logger controllerLogger;
        private ListAppender<ILoggingEvent> appender;
        private ch.qos.logback.classic.Level previousLevel;

        @BeforeEach
        void attachAppender() {
            controllerLogger = (ch.qos.logback.classic.Logger) LoggerFactory.getLogger(ProductController.class);
            // The test logback config keeps the root logger at WARN, so INFO
            // would never reach the appender.
            previousLevel = controllerLogger.getLevel();
            controllerLogger.setLevel(ch.qos.logback.classic.Level.INFO);
            appender = new ListAppender<>();
            appender.start();
            controllerLogger.addAppender(appender);
        }

        @AfterEach
        void detachAppender() {
            controllerLogger.detachAppender(appender);
            controllerLogger.setLevel(previousLevel);
            appender.stop();
        }

        @Test
        @DisplayName("the log line contains the serialized product payload")
        void logLine_containsSerializedPayload() throws Exception {
            when(useCase.execute(any(ProductDto.class)))
                    .thenAnswer(inv -> new Result.Ok<>(inv.getArgument(0)));

            mvc.perform(post("/api/products/sync")
                            .header("Authorization", "Bearer " + TOKEN)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(VALID_PAYLOAD))
                    .andExpect(status().isOk());

            assertThat(appender.list)
                    .isNotEmpty();
            String logged = appender.list.get(appender.list.size() - 1).getFormattedMessage();
            assertThat(logged).startsWith("sync ");
            // ProductDto has no vatNumber/email/phone field, so the sanitizer
            // masks nothing and the payload appears verbatim in the log.
            assertThat(logged).contains("\"sku\":\"PROD-0001\"")
                    .contains("\"name\":\"Taladro percutor 800W\"")
                    .contains("\"warrantyDays\":24")
                    .contains("\"type\":\"CATALOG\"")
                    .contains("\"vatType\":\"STANDARD\"");
        }
    }
}
