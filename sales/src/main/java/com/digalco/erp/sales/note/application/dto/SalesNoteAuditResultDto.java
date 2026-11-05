package com.digalco.erp.sales.note.application.dto;

import java.util.List;

public record SalesNoteAuditResultDto(
        String documentKey,
        List<SalesNoteDiscrepancyDto> discrepancies
) {
}
