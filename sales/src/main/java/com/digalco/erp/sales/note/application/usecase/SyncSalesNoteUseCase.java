package com.digalco.erp.sales.note.application.usecase;

import com.digalco.erp.catalog.application.usecase.LocateProductUseCase;
import com.digalco.erp.customer.application.usecase.LocateCustomerUseCase;
import com.digalco.erp.sales.note.application.dto.SalesNoteDto;
import com.digalco.erp.sales.note.application.mapper.SalesNoteDtoMapper;
import com.digalco.erp.sales.note.application.ports.ErpSalesNoteGateway;
import com.digalco.erp.sales.note.domain.entities.SalesNote;
import com.digalco.erp.sales.note.domain.exception.InvalidSalesNoteValueException;
import com.digalco.erp.shared.application.projection.PaymentMethodProjection;
import com.digalco.erp.shared.application.usecase.LocatePaymentMethodUseCase;
import com.digalco.erp.shared.application.usecase.PaymentMethodError;
import com.digalco.erp.shared.domain.valueobjects.payment.PaymentMethod;
import com.digalco.erp.shared.result.Result;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public final class SyncSalesNoteUseCase {

    private final ErpSalesNoteGateway gateway;

    private final SalesNoteDtoMapper mapper;

    private final LocateCustomerUseCase locateCustomerUseCase;

    private final LocatePaymentMethodUseCase locatePaymentMethodUseCase;

    private final LocateProductUseCase locateProductUseCase;

    public SyncSalesNoteUseCase(ErpSalesNoteGateway gateway, SalesNoteDtoMapper mapper,
                                LocateCustomerUseCase locateCustomerUseCase,
                                LocatePaymentMethodUseCase locatePaymentMethodUseCase,
                                LocateProductUseCase locateProductUseCase) {
        this.gateway = gateway;
        this.mapper = mapper;
        this.locateCustomerUseCase = locateCustomerUseCase;
        this.locatePaymentMethodUseCase = locatePaymentMethodUseCase;
        this.locateProductUseCase = locateProductUseCase;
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
        PaymentMethodProjection paymentMethod = resolvePaymentMethod(note);
        requireExistingProducts(note);
        if (status.isEmpty()) {
            gateway.create(note, paymentMethod);
            return result(note, SalesNoteSyncResult.Action.CREATED);
        }
        gateway.update(note, paymentMethod);
        return result(note, SalesNoteSyncResult.Action.UPDATED);
    }

    // Every product of every line must exist in the external ERP before the note is persisted:
    // a line pointing to an unknown article would be written as a dangling reference.
    private void requireExistingProducts(SalesNote note) {
        List<String> missing = note.lines().stream()
                .map(line -> line.sku())
                .filter(sku -> !locateProductUseCase.existsBySku(sku))
                .map(sku -> sku.value())
                .distinct()
                .toList();
        if (!missing.isEmpty()) {
            throw new SalesNoteProductNotFoundException(missing);
        }
    }

    // The payment method is optional in the contract: a note that carries none has nothing to
    // resolve, so the catalogue is not consulted and the persistence layer receives an absent
    // projection.
    private PaymentMethodProjection resolvePaymentMethod(SalesNote note) {
        PaymentMethod paymentMethod = note.paymentMethod();
        if (paymentMethod == null) {
            return null;
        }
        String name = paymentMethod.paymentMethod().value();
        return switch (locatePaymentMethodUseCase.locate(name)) {
            case Result.Ok<PaymentMethodProjection, PaymentMethodError> ok -> ok.value();
            case Result.Error<PaymentMethodProjection, PaymentMethodError> error ->
                    throw paymentMethodFailure(error.cause(), name);
        };
    }

    // The sealed error of the catalogue decides what the sync reports: an unknown payment method
    // is a rule of the payload, an invalid one is a defect of the payload and a technical one is
    // a defect of the ERP, never of the caller.
    private static RuntimeException paymentMethodFailure(PaymentMethodError error, String name) {
        return switch (error) {
            case PaymentMethodError.NotFound notFound ->
                    new SalesNotePaymentMethodNotFoundException(notFound.name());
            case PaymentMethodError.Validation validation ->
                    new InvalidSalesNoteValueException("paymentMethod", name, validation.message());
            case PaymentMethodError.Technical technical ->
                    new SalesNotePaymentMethodLookupException(technical.message());
        };
    }

    private static SalesNoteSyncResult result(SalesNote note, SalesNoteSyncResult.Action action) {
        return new SalesNoteSyncResult(note.exercise().value(), note.series().code(), note.number().value(),
                Instant.now(), action);
    }
}
