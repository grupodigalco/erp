package com.digalco.erp.purchase.application.usecase;

import com.digalco.erp.purchase.application.dto.SyncPurchaseNoteCommand;
import com.digalco.erp.purchase.application.dto.SyncPurchaseNoteLineCommand;
import com.digalco.erp.purchase.application.error.PurchaseNoteSyncError;
import com.digalco.erp.purchase.application.ports.ErpPaymentMethodReferenceGateway;
import com.digalco.erp.purchase.application.ports.ErpProductReferenceGateway;
import com.digalco.erp.purchase.application.ports.ErpProviderReferenceGateway;
import com.digalco.erp.purchase.application.ports.ErpPurchaseNoteGateway;
import com.digalco.erp.purchase.domain.model.PurchaseNote;
import com.digalco.erp.purchase.domain.model.PurchaseNoteLine;
import com.digalco.erp.purchase.domain.model.vo.Channel;
import com.digalco.erp.purchase.domain.model.vo.MonetaryAmount;
import com.digalco.erp.purchase.domain.model.vo.PaymentMethodCode;
import com.digalco.erp.purchase.domain.model.vo.ProviderCode;
import com.digalco.erp.purchase.domain.model.vo.PurchaseNoteId;
import com.digalco.erp.purchase.domain.model.vo.Quantity;
import com.digalco.erp.shared.domain.exception.DomainException;
import com.digalco.erp.shared.result.Result;

public final class SyncPurchaseNoteUseCase {

    private final ErpPurchaseNoteGateway purchaseNoteRepository;
    private final ErpProviderReferenceGateway providerValidation;
    private final ErpPaymentMethodReferenceGateway paymentMethodValidation;
    private final ErpProductReferenceGateway productValidation;

    public SyncPurchaseNoteUseCase(ErpPurchaseNoteGateway purchaseNoteRepository,
                                    ErpProviderReferenceGateway providerValidation,
                                    ErpPaymentMethodReferenceGateway paymentMethodValidation,
                                    ErpProductReferenceGateway productValidation) {
        this.purchaseNoteRepository = purchaseNoteRepository;
        this.providerValidation = providerValidation;
        this.paymentMethodValidation = paymentMethodValidation;
        this.productValidation = productValidation;
    }

    public Result<PurchaseNoteId, PurchaseNoteSyncError> execute(SyncPurchaseNoteCommand command) {
        final PurchaseNote purchaseNote;
        try {
            purchaseNote = toDomain(command);
        } catch (DomainException | IllegalArgumentException ex) {
            return new Result.Error<>(new PurchaseNoteSyncError.DomainValidationError(ex.getMessage()));
        }

        if (purchaseNoteRepository.isAlreadyInvoiced(purchaseNote.id())) {
            return new Result.Error<>(new PurchaseNoteSyncError.AlreadyInvoiced(purchaseNote.id()));
        }
        if (!providerValidation.existsProvider(purchaseNote.providerCode())) {
            return new Result.Error<>(new PurchaseNoteSyncError.ProviderNotFound(purchaseNote.providerCode()));
        }
        if (!paymentMethodValidation.existsPaymentMethod(purchaseNote.paymentMethodCode())) {
            return new Result.Error<>(
                    new PurchaseNoteSyncError.PaymentMethodNotFound(purchaseNote.paymentMethodCode()));
        }
        for (PurchaseNoteLine line : purchaseNote.lines()) {
            if (!productValidation.existsProduct(line.productCode())) {
                return new Result.Error<>(new PurchaseNoteSyncError.ProductNotFound(line.productCode()));
            }
        }

        purchaseNoteRepository.save(purchaseNote);
        return new Result.Ok<>(purchaseNote.id());
    }

    private PurchaseNote toDomain(SyncPurchaseNoteCommand command) {
        return PurchaseNote.create(
                PurchaseNoteId.create(command.exercise(), command.noteNumber()),
                Channel.create(command.channel()),
                command.issueDate(),
                ProviderCode.create(command.providerCode()),
                PaymentMethodCode.create(command.paymentMethodCode()),
                MonetaryAmount.create(command.taxableBase()),
                MonetaryAmount.create(command.vatAmount()),
                MonetaryAmount.create(command.totalAmount()),
                command.lines().stream().map(SyncPurchaseNoteUseCase::toDomain).toList());
    }

    private static PurchaseNoteLine toDomain(SyncPurchaseNoteLineCommand line) {
        return PurchaseNoteLine.create(
                line.lineNumber(),
                line.productCode(),
                Quantity.create(line.quantity()),
                MonetaryAmount.create(line.unitPrice()),
                MonetaryAmount.create(line.subtotal()),
                line.description());
    }
}
