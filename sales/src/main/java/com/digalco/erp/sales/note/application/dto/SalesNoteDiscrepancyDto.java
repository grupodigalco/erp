package com.digalco.erp.sales.note.application.dto;

public record SalesNoteDiscrepancyDto(
        String documentKey,
        DiscrepancyScope scope,
        Integer lineNumber,
        DiscrepancyCode code,
        String field,
        String expectedValue,
        String actualValue,
        DiscrepancySeverity severity
) {
}
