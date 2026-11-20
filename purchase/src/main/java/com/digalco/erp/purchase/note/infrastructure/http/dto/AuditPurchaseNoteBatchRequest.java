package com.digalco.erp.purchase.note.infrastructure.http.dto;

import com.digalco.erp.purchase.note.application.dto.AuditPurchaseNoteBatchCommand;
import com.digalco.erp.purchase.note.application.dto.PurchaseNoteDto;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;
import java.util.List;

@Schema(description = "Datos de la auditoría por lotes de albaranes de compra contra el ERP Externo")
public record AuditPurchaseNoteBatchRequest(

        @Schema(description = "Fecha de emisión inicial del rango auditado, inclusiva (dd-MM-yyyy)",
                example = "01-03-2026")
        @NotNull
        LocalDate from,

        @Schema(description = "Fecha de emisión final del rango auditado, inclusiva (dd-MM-yyyy)",
                example = "31-03-2026")
        @NotNull
        LocalDate to,

        @Schema(description = "Albaranes de compra que Datom envía y que se auditan contra el ERP Externo",
                example = "[" + NOTE + "]")
        @NotNull
        @Valid
        List<PurchaseNoteDto> notes
) {

    private static final String NOTE = "{\"exercise\":2026,\"series\":\"MAIN\",\"number\":42,\"dates\":{\"issueDate\":\"01-03-2026\",\"deliveryDate\":\"05-03-2026\",\"orderDate\":\"25-02-2026\"},\"references\":{\"orderReference\":\"PED-2026-42\",\"customerOrderReference\":null,\"webOrderReference\":null},\"provider\":{\"code\":3366,\"tradeName\":\"CHG-Meridian AG\"},\"commercialAgent\":null,\"paymentMethod\":{\"paymentMethod\":\"Transferencia Internac. UE\",\"paymentDays\":[10,20],\"intervalDays\":30},\"billingType\":\"MONTHLY\",\"taxConfiguration\":{\"vatRegime\":\"RE\",\"vatExemption\":\"NONE\",\"vatRates\":[{\"vatType\":\"STANDARD\",\"percentage\":21.0}],\"withholding\":null},\"totals\":{\"taxableBase\":1508.5,\"taxAmount\":316.79,\"withholdingAmount\":0.0,\"total\":1825.29,\"breakdown\":[{\"vatType\":\"STANDARD\",\"percentage\":21.0,\"taxableBase\":1508.5,\"taxAmount\":316.79,\"totalAmount\":1825.29}]},\"shippingDetails\":{\"transportType\":\"PAID\",\"carrier\":{\"code\":7,\"name\":\"SEUR\"},\"weight\":13.12,\"tracking\":{\"code\":\"TRK-42\",\"url\":\"https://tracking.example.com/42\"},\"freightCost\":null},\"observations\":{\"publicObservations\":\"Albarán de compra con dos líneas y descuento en cascada\",\"internalObservations\":\"Pendiente de revisar\"},\"currency\":{\"currency\":\"EUR\",\"exchangeRate\":1.0},\"lines\":[{\"lineNumber\":1,\"sku\":\"HP00156\",\"description\":\"Ordenador HP 8000 Elite USDT Reacondicionado\",\"weight\":6.5,\"quantity\":2.0,\"warrantyDays\":365,\"pricing\":{\"unitCost\":780.0,\"unitPrice\":850.0,\"discount\":{\"kind\":\"PERCENTAGE_CASCADE\",\"percentageSteps\":[10.0,5.0]}},\"taxInfo\":{\"vatType\":\"STANDARD\",\"vatRate\":21.0},\"serialNumbers\":[\"HP8000ELITE-8X2R51\",\"HP8000ELITE-7T4K92\"],\"batches\":[]},{\"lineNumber\":2,\"sku\":\"RATUSB\",\"description\":\"Ratón USB Reacondicionado\",\"weight\":0.12,\"quantity\":4.0,\"warrantyDays\":365,\"pricing\":{\"unitCost\":5.0,\"unitPrice\":15.0,\"discount\":{\"kind\":\"FIXED_AMOUNT\",\"fixedAmount\":5.0}},\"taxInfo\":{\"vatType\":\"STANDARD\",\"vatRate\":21.0},\"serialNumbers\":[],\"batches\":[]}]}";

    public AuditPurchaseNoteBatchCommand toCommand() {
        return new AuditPurchaseNoteBatchCommand(from, to, notes == null ? List.of() : notes);
    }
}
