package com.digalco.erp.sales.note.application.usecase;

import com.digalco.erp.customer.application.usecase.LocateCustomerUseCase;
import com.digalco.erp.sales.note.application.dto.SalesNoteDto;
import com.digalco.erp.sales.note.application.mapper.SalesNoteDtoMapper;
import com.digalco.erp.sales.note.application.ports.ErpSalesNoteGateway;
import com.digalco.erp.sales.note.domain.entities.SalesNote;

import java.time.Instant;
import java.util.Optional;

public final class SyncSalesNoteUseCase {

    private final ErpSalesNoteGateway gateway;

    private final SalesNoteDtoMapper mapper;

    private final LocateCustomerUseCase locateCustomerUseCase;

    public SyncSalesNoteUseCase(ErpSalesNoteGateway gateway, SalesNoteDtoMapper mapper,
                                LocateCustomerUseCase locateCustomerUseCase) {
        this.gateway = gateway;
        this.mapper = mapper;
        this.locateCustomerUseCase = locateCustomerUseCase;
    }

    public SalesNoteSyncResult execute(SalesNoteDto dto) {
        SalesNote note = mapper.toDomain(dto);
        Optional<ExternalSalesNoteStatus> status =
                gateway.findNoteStatus(note.exercise(), note.series(), note.number());
        if (status.isPresent() && status.get().invoiced()) {
            throw new SalesNoteAlreadyInvoicedException(note.exercise().value(), note.series().code(),
                    note.number().value());
        }
        if (locateCustomerUseCase.locate(note.customer().code()).isEmpty()) {
            throw new SalesNoteCustomerNotFoundException(note.customer().code().value());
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
