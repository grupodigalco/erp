package com.digalco.erp.purchase.note.application.usecase;

import com.digalco.erp.catalog.application.usecase.LocateProductUseCase;
import com.digalco.erp.purchase.note.application.dto.PurchaseNoteDto;
import com.digalco.erp.purchase.note.application.mapper.PurchaseNoteDtoMapper;
import com.digalco.erp.purchase.note.application.ports.ErpPurchaseNoteGateway;
import com.digalco.erp.purchase.note.domain.model.PurchaseNote;
import com.digalco.erp.purchase.note.domain.model.PurchaseNoteLine;
import com.digalco.erp.provider.application.usecase.LocateProviderUseCase;
import com.digalco.erp.shared.application.projection.PaymentMethodProjection;

import java.util.List;

public final class SyncPurchaseNoteUseCase {

    private final ErpPurchaseNoteGateway purchaseNoteRepository;
    private final LocateProviderUseCase locateProviderUseCase;
    private final LocateProductUseCase locateProductUseCase;
    private final PurchaseNotePaymentMethodResolver paymentMethodResolver;
    private final PurchaseNoteDtoMapper mapper;

    public SyncPurchaseNoteUseCase(ErpPurchaseNoteGateway purchaseNoteRepository,
                                    LocateProviderUseCase locateProviderUseCase,
                                    LocateProductUseCase locateProductUseCase,
                                    PurchaseNotePaymentMethodResolver paymentMethodResolver,
                                    PurchaseNoteDtoMapper mapper) {
        this.purchaseNoteRepository = purchaseNoteRepository;
        this.locateProviderUseCase = locateProviderUseCase;
        this.locateProductUseCase = locateProductUseCase;
        this.paymentMethodResolver = paymentMethodResolver;
        this.mapper = mapper;
    }

    // The use case throws: the mapper and the resolver already report the canonical exceptions of
    // the taxonomy, so nothing has to be translated here.
    // The answer is the document rehydrated from the ERP: the state that the external ERP
    // really holds, not the payload Datom sent.
    public PurchaseNoteDto execute(PurchaseNoteDto dto) {
        PurchaseNote purchaseNote = mapper.toDomain(dto, PurchaseNoteDtoMapper.Construction.VALIDATED);
        if (purchaseNoteRepository.isAlreadyInvoiced(purchaseNote.id())) {
            throw new PurchaseNoteAlreadyInvoicedException(purchaseNote.id());
        }
        if (!locateProviderUseCase.existsByCode(purchaseNote.provider().code())) {
            throw new PurchaseNoteProviderNotFoundException(purchaseNote.provider().code().value());
        }
        // The resolved projection is not only the existence guard: it carries the code of the
        // catalogue row, and that code is what the ERP column holds.
        PaymentMethodProjection paymentMethod = paymentMethodResolver.resolve(purchaseNote.paymentMethod());
        requireExistingProducts(purchaseNote);
        PurchaseNote persisted = purchaseNoteRepository.save(purchaseNote, paymentMethod);
        return mapper.toDto(persisted);
    }

    // Every product of every line must exist in the external ERP before the note is persisted:
    // a line pointing to an unknown article would be written as a dangling reference.
    private void requireExistingProducts(PurchaseNote note) {
        List<String> missing = note.lines().stream()
                .map(PurchaseNoteLine::sku)
                .filter(sku -> !locateProductUseCase.existsBySku(sku))
                .map(sku -> sku.value())
                .distinct()
                .toList();
        if (!missing.isEmpty()) {
            throw new PurchaseNoteProductNotFoundException(missing);
        }
    }
}
