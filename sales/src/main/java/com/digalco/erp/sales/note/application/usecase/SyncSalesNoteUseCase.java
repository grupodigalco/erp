package com.digalco.erp.sales.note.application.usecase;

import com.digalco.erp.catalog.application.usecase.LocateProductUseCase;
import com.digalco.erp.customer.application.usecase.LocateCustomerUseCase;
import com.digalco.erp.sales.note.application.dto.SalesNoteDto;
import com.digalco.erp.sales.note.application.mapper.SalesNoteDtoMapper;
import com.digalco.erp.sales.note.application.ports.ErpSalesNoteGateway;
import com.digalco.erp.sales.note.domain.entities.SalesNote;
import com.digalco.erp.shared.application.projection.PaymentMethodProjection;
import com.digalco.erp.shared.application.projection.PostalCodeProjection;

import java.util.List;
import java.util.Optional;

public final class SyncSalesNoteUseCase {

    private final ErpSalesNoteGateway gateway;

    private final SalesNoteDtoMapper mapper;

    private final LocateCustomerUseCase locateCustomerUseCase;

    private final SalesNotePaymentMethodResolver paymentMethodResolver;

    private final LocateProductUseCase locateProductUseCase;

    private final SalesNotePostalCodeResolver postalCodeResolver;

    public SyncSalesNoteUseCase(ErpSalesNoteGateway gateway, SalesNoteDtoMapper mapper,
                                LocateCustomerUseCase locateCustomerUseCase,
                                SalesNotePaymentMethodResolver paymentMethodResolver,
                                LocateProductUseCase locateProductUseCase,
                                SalesNotePostalCodeResolver postalCodeResolver) {
        this.gateway = gateway;
        this.mapper = mapper;
        this.locateCustomerUseCase = locateCustomerUseCase;
        this.paymentMethodResolver = paymentMethodResolver;
        this.locateProductUseCase = locateProductUseCase;
        this.postalCodeResolver = postalCodeResolver;
    }

    public SalesNoteDto execute(SalesNoteDto dto) {
        SalesNote note = mapper.toDomain(dto);
        Optional<ExternalSalesNoteStatus> status =
                gateway.findNoteStatus(note.id());
        if (status.isPresent() && status.get().invoiced()) {
            throw new SalesNoteAlreadyInvoicedException(note.id());
        }
        if (locateCustomerUseCase.locate(note.customer().code()).isEmpty()) {
            throw new SalesNoteCustomerNotFoundException(note.customer().code().value());
        }
        PaymentMethodProjection paymentMethod = paymentMethodResolver.resolve(note.paymentMethod());
        PostalCodeProjection postalCode = postalCodeResolver.resolve(
                note.shippingDetails() == null ? null : note.shippingDetails().deliveryAddress());
        requireExistingProducts(note);
        if (status.isEmpty()) {
            SalesNote rehydrated = gateway.create(note, paymentMethod, postalCode);
            return mapper.toDto(rehydrated);
        }
        SalesNote rehydrated = gateway.update(note, paymentMethod, postalCode);
        return mapper.toDto(rehydrated);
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
}
