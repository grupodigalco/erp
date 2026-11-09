package com.digalco.erp.purchase.application.usecase;

import com.digalco.erp.purchase.application.dto.PurchaseNoteCommand;
import com.digalco.erp.purchase.application.error.PurchaseNoteSyncError;
import com.digalco.erp.purchase.application.mapper.PurchaseNoteCommandMapper;
import com.digalco.erp.purchase.application.ports.ErpPaymentMethodReferenceGateway;
import com.digalco.erp.purchase.application.ports.ErpProductReferenceGateway;
import com.digalco.erp.purchase.application.ports.ErpProviderReferenceGateway;
import com.digalco.erp.purchase.application.ports.ErpPurchaseNoteGateway;
import com.digalco.erp.purchase.domain.model.PurchaseNote;
import com.digalco.erp.purchase.domain.model.PurchaseNoteLine;
import com.digalco.erp.purchase.domain.model.vo.PurchaseNoteId;
import com.digalco.erp.shared.domain.exception.DomainException;
import com.digalco.erp.shared.domain.exception.MalformedPayloadException;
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

    public Result<PurchaseNoteId, PurchaseNoteSyncError> execute(PurchaseNoteCommand command) {
        final PurchaseNote purchaseNote;
        try {
            purchaseNote = PurchaseNoteCommandMapper.toDomain(command, PurchaseNoteCommandMapper.Construction.VALIDATED);
        } catch (MalformedPayloadException ex) {
            return new Result.Error<>(new PurchaseNoteSyncError.MalformedPayload(ex.getMessage()));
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

    }
