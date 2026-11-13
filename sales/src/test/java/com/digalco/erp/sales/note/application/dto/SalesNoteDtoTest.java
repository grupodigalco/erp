package com.digalco.erp.sales.note.application.dto;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.digalco.erp.shared.infrastructure.http.RestDateSerializationConfiguration;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

class SalesNoteDtoTest {

    // The bridge serves with Jackson 3 and the shared REST date policy (ADR-061), so the test
    // deserializes with the very same mapper instead of the Jackson 2 that springdoc drags in.
    private final JsonMapper objectMapper = restDateMapper();

    private final Validator validator = Validation.buildDefaultValidatorFactory().getValidator();

    private static JsonMapper restDateMapper() {
        JsonMapper.Builder builder = JsonMapper.builder();
        new RestDateSerializationConfiguration().restDateSerializationCustomizer().customize(builder);
        return builder.build();
    }

    @Test
    @DisplayName("A complete payload is deserialized into the sales note DTO")
    void a_complete_payload_is_deserialized_into_the_sales_note_dto() throws Exception {
        String json = """
                {
                  "exercise": 2026,
                  "series": "MAIN",
                  "number": 42,
                  "dates": {
                    "issueDate": "15-01-2026",
                    "deliveryDate": "20-01-2026",
                    "orderDate": "10-01-2026"
                  },
                  "references": {
                    "orderReference": "ORD-1001",
                    "customerOrderReference": "CUST-2001",
                    "webOrderReference": "WEB-3001"
                  },
                  "customer": {
                    "code": 1001,
                    "tradeName": "Cliente Uno S.L."
                  },
                  "commercialAgent": "Agente Comercial",
                  "paymentMethod": {
                    "paymentMethod": "Transferencia Bancaria",
                    "paymentDays": [10, 20],
                    "intervalDays": 30,
                    "numberOfPayments": 2
                  },
                  "billingType": "MONTHLY",
                  "taxConfiguration": {
                    "vatRegime": "R1",
                    "vatExemption": "NONE",
                    "vatRates": [
                      { "vatType": "STANDARD", "rate": 21.00 },
                      { "vatType": "REDUCED", "rate": 10.00 }
                    ],
                    "withholding": {
                      "rate": 15.00,
                      "base": 1000.00,
                      "amount": 150.00
                    }
                  },
                  "totals": {
                    "taxableBase": 1000.00,
                    "taxAmount": 210.00,
                    "withholdingAmount": 0.00,
                    "total": 1210.00,
                    "breakdown": [
                      {
                        "vatType": "STANDARD",
                        "percentage": 21.00,
                        "taxableBase": 800.00,
                        "taxAmount": 168.00,
                        "totalAmount": 968.00
                      },
                      {
                        "vatType": "REDUCED",
                        "percentage": 10.00,
                        "taxableBase": 200.00,
                        "taxAmount": 20.00,
                        "totalAmount": 220.00
                      }
                    ]
                  },
                  "shippingDetails": {
                    "transportType": "PAID",
                    "deliveryAddress": {
                      "streetType": "CL",
                      "streetName": "Río Condomiñas",
                      "streetNumber": "6",
                      "floor": "4º",
                      "apartment": "E",
                      "city": "A Coruña",
                      "postalCode": "15010",
                      "province": "A Coruña",
                      "country": { "countryCode": "ES", "name": "Spain" }
                    },
                    "carrier": { "code": 7, "name": "Transportista Rápido" },
                    "packageCount": 3,
                    "weight": 12.500,
                    "tracking": { "code": "TRK-001", "url": "https://tracking.example/TRK-001" },
                    "freightCost": 45.00
                  },
                  "observations": {
                    "publicObservations": "Observación visible para el cliente",
                    "internalObservations": "Observación interna"
                  },
                  "currency": { "currency": "EUR", "exchangeRate": 1.000000 },
                  "lines": [
                    {
                      "hierarchy": {
                        "lineNumber": 1,
                        "role": "STANDALONE",
                        "parentLineNumber": null,
                        "mainComponent": false
                      },
                      "sku": "SKU-0001",
                      "description": "Producto A",
                      "weight": 1.500,
                      "intrastatCode": null,
                      "quantity": 2.000,
                      "warranty": { "type": "STANDARD", "days": 365 },
                      "pricing": {
                        "unitCost": 10.00,
                        "unitPrice": 20.00,
                        "discount": {
                          "kind": "PERCENTAGE_CASCADE",
                          "percentageSteps": [10.00, 5.00],
                          "fixedAmount": null
                        }
                      },
                      "taxInfo": { "vatType": "STANDARD", "vatRate": 21.00 },
                      "serialNumbers": ["SN-1", "SN-2"],
                      "batches": []
                    },
                    {
                      "hierarchy": {
                        "lineNumber": 3,
                        "role": "PACK_COMPONENT",
                        "parentLineNumber": 2,
                        "mainComponent": true
                      },
                      "sku": "SKU-0002",
                      "description": "Componente de pack",
                      "weight": 0.500,
                      "intrastatCode": "8471",
                      "quantity": 1.000,
                      "warranty": { "type": "NONE", "days": 0 },
                      "pricing": {
                        "unitCost": 1.00,
                        "unitPrice": 2.00,
                        "discount": null
                      },
                      "taxInfo": { "vatType": "REDUCED", "vatRate": 10.00 },
                      "serialNumbers": [],
                      "batches": [
                        { "batchNumber": "BATCH-1", "quantity": 1.000 }
                      ]
                    }
                  ]
                }
                """;

        SalesNoteDto dto = objectMapper.readValue(json, SalesNoteDto.class);

        assertThat(dto.exercise()).isEqualTo(2026);
        assertThat(dto.series()).isEqualTo("MAIN");
        assertThat(dto.number()).isEqualTo(42);
        assertThat(dto.commercialAgent()).isEqualTo("Agente Comercial");
        assertThat(dto.billingType()).isEqualTo("MONTHLY");

        assertThat(dto.dates().issueDate()).isEqualTo(LocalDate.of(2026, 1, 15));
        assertThat(dto.dates().deliveryDate()).isEqualTo(LocalDate.of(2026, 1, 20));
        assertThat(dto.dates().orderDate()).isEqualTo(LocalDate.of(2026, 1, 10));

        assertThat(dto.references().orderReference()).isEqualTo("ORD-1001");
        assertThat(dto.references().customerOrderReference()).isEqualTo("CUST-2001");
        assertThat(dto.references().webOrderReference()).isEqualTo("WEB-3001");

        assertThat(dto.customer().code()).isEqualTo(1001);
        assertThat(dto.customer().tradeName()).isEqualTo("Cliente Uno S.L.");

        assertThat(dto.paymentMethod().paymentMethod()).isEqualTo("Transferencia Bancaria");
        assertThat(dto.paymentMethod().paymentDays()).containsExactly(10, 20);
        assertThat(dto.paymentMethod().intervalDays()).isEqualTo(30);
        assertThat(dto.paymentMethod().numberOfPayments()).isEqualTo(2);

        assertThat(dto.taxConfiguration().vatRegime()).isEqualTo("R1");
        assertThat(dto.taxConfiguration().vatExemption()).isEqualTo("NONE");
        assertThat(dto.taxConfiguration().vatRates()).hasSize(2);
        assertThat(dto.taxConfiguration().vatRates().get(0).vatType()).isEqualTo("STANDARD");
        assertThat(dto.taxConfiguration().vatRates().get(0).rate()).isEqualByComparingTo("21.00");
        assertThat(dto.taxConfiguration().withholding().rate()).isEqualByComparingTo("15.00");
        assertThat(dto.taxConfiguration().withholding().base()).isEqualByComparingTo("1000.00");
        assertThat(dto.taxConfiguration().withholding().amount()).isEqualByComparingTo("150.00");

        assertThat(dto.totals().taxableBase()).isEqualByComparingTo("1000.00");
        assertThat(dto.totals().taxAmount()).isEqualByComparingTo("210.00");
        assertThat(dto.totals().withholdingAmount()).isEqualByComparingTo("0.00");
        assertThat(dto.totals().total()).isEqualByComparingTo("1210.00");
        assertThat(dto.totals().breakdown()).hasSize(2);
        assertThat(dto.totals().breakdown().get(1).vatType()).isEqualTo("REDUCED");
        assertThat(dto.totals().breakdown().get(1).percentage()).isEqualByComparingTo("10.00");
        assertThat(dto.totals().breakdown().get(1).totalAmount()).isEqualByComparingTo("220.00");

        assertThat(dto.shippingDetails().transportType()).isEqualTo("PAID");
        assertThat(dto.shippingDetails().deliveryAddress().city()).isEqualTo("A Coruña");
        assertThat(dto.shippingDetails().deliveryAddress().country().countryCode()).isEqualTo("ES");
        assertThat(dto.shippingDetails().carrier().code()).isEqualTo(7);
        assertThat(dto.shippingDetails().carrier().name()).isEqualTo("Transportista Rápido");
        assertThat(dto.shippingDetails().packageCount()).isEqualTo(3);
        assertThat(dto.shippingDetails().weight()).isEqualByComparingTo("12.500");
        assertThat(dto.shippingDetails().tracking().code()).isEqualTo("TRK-001");
        assertThat(dto.shippingDetails().tracking().url()).isEqualTo("https://tracking.example/TRK-001");
        assertThat(dto.shippingDetails().freightCost()).isEqualByComparingTo("45.00");

        assertThat(dto.observations().publicObservations()).isEqualTo("Observación visible para el cliente");
        assertThat(dto.observations().internalObservations()).isEqualTo("Observación interna");

        assertThat(dto.currency().currency()).isEqualTo("EUR");
        assertThat(dto.currency().exchangeRate()).isEqualByComparingTo(new BigDecimal("1.000000"));

        assertThat(dto.lines()).hasSize(2);
        assertThat(dto.lines().get(0).hierarchy().lineNumber()).isEqualTo(1);
        assertThat(dto.lines().get(0).hierarchy().role()).isEqualTo("STANDALONE");
        assertThat(dto.lines().get(0).hierarchy().parentLineNumber()).isNull();
        assertThat(dto.lines().get(0).hierarchy().mainComponent()).isFalse();
        assertThat(dto.lines().get(0).sku()).isEqualTo("SKU-0001");
        assertThat(dto.lines().get(0).description()).isEqualTo("Producto A");
        assertThat(dto.lines().get(0).weight()).isEqualByComparingTo("1.500");
        assertThat(dto.lines().get(0).quantity()).isEqualByComparingTo("2.000");
        assertThat(dto.lines().get(0).warranty().type()).isEqualTo("STANDARD");
        assertThat(dto.lines().get(0).warranty().days()).isEqualTo(365);
        assertThat(dto.lines().get(0).pricing().unitCost()).isEqualByComparingTo("10.00");
        assertThat(dto.lines().get(0).pricing().unitPrice()).isEqualByComparingTo("20.00");
        assertThat(dto.lines().get(0).pricing().discount().kind()).isEqualTo("PERCENTAGE_CASCADE");
        assertThat(dto.lines().get(0).pricing().discount().percentageSteps())
                .containsExactly(new BigDecimal("10.00"), new BigDecimal("5.00"));
        assertThat(dto.lines().get(0).pricing().discount().fixedAmount()).isNull();
        assertThat(dto.lines().get(0).taxInfo().vatType()).isEqualTo("STANDARD");
        assertThat(dto.lines().get(0).taxInfo().vatRate()).isEqualByComparingTo("21.00");
        assertThat(dto.lines().get(0).serialNumbers()).containsExactly("SN-1", "SN-2");
        assertThat(dto.lines().get(0).batches()).isEmpty();

        assertThat(dto.lines().get(1).hierarchy().role()).isEqualTo("PACK_COMPONENT");
        assertThat(dto.lines().get(1).hierarchy().parentLineNumber()).isEqualTo(2);
        assertThat(dto.lines().get(1).hierarchy().mainComponent()).isTrue();
        assertThat(dto.lines().get(1).intrastatCode()).isEqualTo("8471");
        assertThat(dto.lines().get(1).pricing().discount()).isNull();
        assertThat(dto.lines().get(1).serialNumbers()).isEmpty();
        assertThat(dto.lines().get(1).batches()).hasSize(1);
        assertThat(dto.lines().get(1).batches().get(0).batchNumber()).isEqualTo("BATCH-1");
        assertThat(dto.lines().get(1).batches().get(0).quantity()).isEqualByComparingTo("1.000");
    }

    @Test
    @DisplayName("A minimal payload keeps the optional sections empty and the mandatory ones present")
    void a_minimal_payload_keeps_the_optional_sections_empty_and_the_mandatory_ones_present() throws Exception {
        String json = """
                {
                  "exercise": 2026,
                  "series": "RECTIFYING",
                  "number": 7,
                  "dates": { "orderDate": "05-03-2026" },
                  "references": {},
                  "customer": { "code": 55, "tradeName": "Cliente Mínimo" },
                  "taxConfiguration": {
                    "vatRegime": "R2",
                    "vatExemption": "EXEMPT",
                    "vatRates": []
                  },
                  "totals": {
                    "taxableBase": 0.00,
                    "taxAmount": 0.00,
                    "withholdingAmount": 0.00,
                    "total": 0.00,
                    "breakdown": []
                  },
                  "observations": {},
                  "currency": { "currency": "GBP" }
                }
                """;

        SalesNoteDto dto = objectMapper.readValue(json, SalesNoteDto.class);

        assertThat(dto.exercise()).isEqualTo(2026);
        assertThat(dto.series()).isEqualTo("RECTIFYING");
        assertThat(dto.number()).isEqualTo(7);

        assertThat(dto.dates()).isNotNull();
        assertThat(dto.dates().orderDate()).isEqualTo(LocalDate.of(2026, 3, 5));
        assertThat(dto.dates().issueDate()).isNull();
        assertThat(dto.dates().deliveryDate()).isNull();

        assertThat(dto.references()).isNotNull();
        assertThat(dto.references().orderReference()).isNull();
        assertThat(dto.references().customerOrderReference()).isNull();
        assertThat(dto.references().webOrderReference()).isNull();

        assertThat(dto.customer().code()).isEqualTo(55);
        assertThat(dto.customer().tradeName()).isEqualTo("Cliente Mínimo");

        assertThat(dto.commercialAgent()).isNull();
        assertThat(dto.paymentMethod()).isNull();
        assertThat(dto.billingType()).isNull();
        assertThat(dto.shippingDetails()).isNull();

        assertThat(dto.taxConfiguration().vatRegime()).isEqualTo("R2");
        assertThat(dto.taxConfiguration().vatExemption()).isEqualTo("EXEMPT");
        assertThat(dto.taxConfiguration().vatRates()).isEmpty();
        assertThat(dto.taxConfiguration().withholding()).isNull();

        assertThat(dto.totals().taxableBase()).isEqualByComparingTo("0.00");
        assertThat(dto.totals().withholdingAmount()).isEqualByComparingTo("0.00");
        assertThat(dto.totals().breakdown()).isEmpty();

        assertThat(dto.observations()).isNotNull();
        assertThat(dto.observations().publicObservations()).isNull();
        assertThat(dto.observations().internalObservations()).isNull();

        assertThat(dto.currency().currency()).isEqualTo("GBP");
        assertThat(dto.currency().exchangeRate()).isNull();

        assertThat(dto.lines()).isNull();
    }

    @Test
    @DisplayName("A date in a format other than dd-MM-yyyy is rejected")
    void a_date_in_a_format_other_than_dd_mm_yyyy_is_rejected() {
        String json = """
                {
                  "exercise": 2026,
                  "series": "MAIN",
                  "number": 42,
                  "dates": { "orderDate": "2026-01-10" }
                }
                """;

        assertThatThrownBy(() -> objectMapper.readValue(json, SalesNoteDto.class))
                .isInstanceOf(JacksonException.class);
    }

    @Test
    @DisplayName("A payload without the mandatory order date fails the presence validation")
    void a_payload_without_the_mandatory_order_date_fails_the_presence_validation() throws Exception {
        String json = """
                {
                  "exercise": 2026,
                  "series": "MAIN",
                  "number": 42,
                  "dates": { "issueDate": "15-01-2026" }
                }
                """;

        SalesNoteDto dto = objectMapper.readValue(json, SalesNoteDto.class);

        Set<ConstraintViolation<SalesNoteDto>> violations = validator.validate(dto);

        assertThat(violations)
                .extracting(violation -> violation.getPropertyPath().toString())
                .contains("dates.orderDate");
    }
}
