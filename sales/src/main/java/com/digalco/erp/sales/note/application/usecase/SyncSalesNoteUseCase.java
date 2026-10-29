package com.digalco.erp.sales.note.application.usecase;

import com.digalco.erp.sales.note.application.dto.SalesNoteDto;
import com.digalco.erp.sales.note.application.mapper.SalesNoteDtoMapper;
import com.digalco.erp.sales.note.application.ports.ErpSalesNoteGateway;
import com.digalco.erp.sales.note.domain.entities.SalesNote;

import java.time.Instant;
import java.util.Optional;

public final class SyncSalesNoteUseCase {

    private final ErpSalesNoteGateway gateway;

    private final SalesNoteDtoMapper mapper;

    public SyncSalesNoteUseCase(ErpSalesNoteGateway gateway, SalesNoteDtoMapper mapper) {
        this.gateway = gateway;
        this.mapper = mapper;
    }

    public SalesNoteSyncResult execute(SalesNoteDto dto) {
        SalesNote note = mapper.toDomain(dto);
        Optional<ExternalSalesNoteStatus> status =
                gateway.findNoteStatus(note.exercise(), note.series(), note.number());
        if (status.isPresent() && status.get().invoiced()) {
            throw new SalesNoteAlreadyInvoicedException(note.exercise().value(), note.series().code(),
                    note.number().value());
        }
        if (status.isEmpty()) {
            gateway.create(note);
            return result(note, SalesNoteSyncResult.Action.CREATED);
        }
        gateway.update(note);
        return result(note, SalesNoteSyncResult.Action.UPDATED);
    }

    private static SalesNoteSyncResult result(SalesNote note, SalesNoteSyncResult.Action action) {
        return new SalesNoteSyncResult(note.exercise().value(), note.series().code(), note.number().value(),
                Instant.now(), action);
    }
}
