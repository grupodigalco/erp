package com.digalco.erp.sales.note.application.usecase;

import com.digalco.erp.sales.note.application.dto.SalesNoteAuditResultDto;
import com.digalco.erp.sales.note.application.dto.SalesNoteDto;
import com.digalco.erp.sales.note.application.mapper.SalesNoteDtoMapper;
import com.digalco.erp.sales.note.domain.entities.SalesNote;

public final class AuditSalesNoteUseCase {

    private final SalesNoteAuditor auditor;

    private final SalesNoteDtoMapper mapper;

    public AuditSalesNoteUseCase(SalesNoteAuditor auditor, SalesNoteDtoMapper mapper) {
        this.auditor = auditor;
        this.mapper = mapper;
    }

    public SalesNoteAuditResultDto execute(SalesNoteDto dto) {
        SalesNote note = mapper.toDomain(dto);
        return auditor.audit(note);
    }
}
