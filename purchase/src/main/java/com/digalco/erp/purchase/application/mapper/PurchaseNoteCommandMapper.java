package com.digalco.erp.purchase.application.mapper;

import com.digalco.erp.purchase.application.dto.AuditPurchaseNoteCommand;
import com.digalco.erp.purchase.application.dto.AuditPurchaseNoteLineCommand;
import com.digalco.erp.purchase.application.dto.SyncPurchaseNoteCommand;
import com.digalco.erp.purchase.application.dto.SyncPurchaseNoteLineCommand;
import com.digalco.erp.purchase.domain.model.PurchaseNote;
import com.digalco.erp.purchase.domain.model.PurchaseNoteLine;
import com.digalco.erp.purchase.domain.model.vo.Channel;
import com.digalco.erp.purchase.domain.model.vo.MonetaryAmount;
import com.digalco.erp.purchase.domain.model.vo.PaymentMethodCode;
import com.digalco.erp.purchase.domain.model.vo.PurchaseNoteId;
import com.digalco.erp.purchase.domain.model.vo.Quantity;
import com.digalco.erp.shared.domain.valueobjects.identity.Code;

// The translation of the purchase note commands into the aggregate. It is a static utility
// because it is shared by the synchronization and the audit use cases, and a bean would couple
// the two of them to the same conditional wiring.
public final class PurchaseNoteCommandMapper {

    private PurchaseNoteCommandMapper() {
    }

    // The synchronization builds the aggregate with the validated factory: a note whose taxable
    // base does not match the sum of its lines is a payload to reject.
    public static PurchaseNote toDomain(SyncPurchaseNoteCommand command) {
        return PurchaseNote.create(
                PurchaseNoteId.create(command.exercise(), command.noteNumber()),
                Channel.create(command.channel()),
                command.issueDate(),
                Code.create(command.providerCode()),
                PaymentMethodCode.create(command.paymentMethodCode()),
                MonetaryAmount.create(command.taxableBase()),
                MonetaryAmount.create(command.vatAmount()),
                MonetaryAmount.create(command.totalAmount()),
                command.lines().stream().map(PurchaseNoteCommandMapper::toDomain).toList());
    }

    // The audit builds the aggregate with the bypass constructor: a taxable base that does not
    // match the sum of the lines is a discrepancy to report, not a payload to reject (ADR-007).
    // The value objects are still built with their validated factories, so an absent amount or a
    // blank product code remains a malformed payload.
    public static PurchaseNote toDomain(AuditPurchaseNoteCommand command) {
        if (command.issueDate() == null) {
            throw new IllegalArgumentException("purchase note issueDate must not be null");
        }
        return new PurchaseNote(
                PurchaseNoteId.create(command.exercise(), command.noteNumber()),
                Channel.create(command.channel()),
                command.issueDate(),
                Code.create(command.providerCode()),
                PaymentMethodCode.create(command.paymentMethodCode()),
                MonetaryAmount.create(command.taxableBase()),
                MonetaryAmount.create(command.vatAmount()),
                MonetaryAmount.create(command.totalAmount()),
                command.lines().stream().map(PurchaseNoteCommandMapper::toDomain).toList());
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

    private static PurchaseNoteLine toDomain(AuditPurchaseNoteLineCommand line) {
        return PurchaseNoteLine.create(
                line.lineNumber(),
                line.productCode(),
                Quantity.create(line.quantity()),
                MonetaryAmount.create(line.unitPrice()),
                MonetaryAmount.create(line.subtotal()),
                line.description());
    }
}
