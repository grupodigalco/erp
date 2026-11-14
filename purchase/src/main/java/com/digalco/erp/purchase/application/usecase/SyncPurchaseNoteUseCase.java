package com.digalco.erp.purchase.application.usecase;

import com.digalco.erp.purchase.application.dto.PurchaseNoteCommand;
import com.digalco.erp.purchase.application.dto.PurchaseNoteDto;
import com.digalco.erp.purchase.application.mapper.PurchaseNoteCommandMapper;
import com.digalco.erp.purchase.application.mapper.PurchaseNoteDtoMapper;
import com.digalco.erp.purchase.application.ports.ErpPurchaseNoteGateway;
import com.digalco.erp.purchase.application.ports.ErpPurchasePaymentMethodReferenceGateway;
import com.digalco.erp.purchase.application.ports.ErpPurchaseProductReferenceGateway;
import com.digalco.erp.purchase.application.ports.ErpPurchaseProviderReferenceGateway;
import com.digalco.erp.purchase.domain.model.PurchaseNote;
import com.digalco.erp.purchase.domain.model.PurchaseNoteLine;
import com.digalco.erp.shared.application.projection.PaymentMethodProjection;

import java.util.List;

public final class SyncPurchaseNoteUseCase {

    private final ErpPurchaseNoteGateway purchaseNoteRepository;
    private final ErpPurchaseProviderReferenceGateway providerReference;
    private final ErpPurchasePaymentMethodReferenceGateway paymentMethodReference;
    private final ErpPurchaseProductReferenceGateway productReference;
    private final PurchaseNoteDtoMapper mapper;

    public SyncPurchaseNoteUseCase(ErpPurchaseNoteGateway purchaseNoteRepository,
                                    ErpPurchaseProviderReferenceGateway providerReference,
                                    ErpPurchasePaymentMethodReferenceGateway paymentMethodReference,
                                    ErpPurchaseProductReferenceGateway productReference,
                                    PurchaseNoteDtoMapper mapper) {
        this.purchaseNoteRepository = purchaseNoteRepository;
        this.providerReference = providerReference;
        this.paymentMethodReference = paymentMethodReference;
        this.productReference = productReference;
        this.mapper = mapper;
    }

    // The use case throws: the mapper and the reference adapters already report the canonical
    // exceptions of the taxonomy, so nothing has to be translated here.
    // The answer is the document rehydrated from the ERP: the state that the external ERP
    // really holds, not the payload Datom sent.
    public PurchaseNoteDto execute(PurchaseNoteCommand command) {
        PurchaseNote purchaseNote = PurchaseNoteCommandMapper.toDomain(command,
                PurchaseNoteCommandMapper.Construction.VALIDATED);
        if (purchaseNoteRepository.isAlreadyInvoiced(purchaseNote.id())) {
            throw new PurchaseNoteAlreadyInvoicedException(purchaseNote.id());
        }
        if (!providerReference.existsProvider(purchaseNote.provider().code())) {
            throw new PurchaseNoteProviderNotFoundException(purchaseNote.provider().code().value());
        }
        // The resolved projection is not only the existence guard: it carries the code of the
        // catalogue row, and that code is what the ERP column holds.
        PaymentMethodProjection paymentMethod = paymentMethodReference.resolve(purchaseNote.paymentMethod());
        requireExistingProducts(purchaseNote);
        PurchaseNote persisted = purchaseNoteRepository.save(purchaseNote, paymentMethod);
        return mapper.toDto(persisted);
    }

    // Every product of every line must exist in the external ERP before the note is persisted:
    // a line pointing to an unknown article would be written as a dangling reference.
    private void requireExistingProducts(PurchaseNote note) {
        List<String> missing = note.lines().stream()
                .map(PurchaseNoteLine::sku)
                .filter(sku -> !productReference.existsProduct(sku))
                .map(sku -> sku.value())
                .distinct()
                .toList();
        if (!missing.isEmpty()) {
            throw new PurchaseNoteProductNotFoundException(missing);
        }
    }
}
