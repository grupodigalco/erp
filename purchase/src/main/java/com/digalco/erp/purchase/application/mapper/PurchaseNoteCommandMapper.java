package com.digalco.erp.purchase.application.mapper;

import com.digalco.erp.purchase.application.dto.PurchaseNoteCommand;
import com.digalco.erp.purchase.application.dto.PurchaseNoteLineCommand;
import com.digalco.erp.purchase.domain.exception.InvalidPurchaseNoteValueException;
import com.digalco.erp.purchase.domain.model.PurchaseNote;
import com.digalco.erp.purchase.domain.model.PurchaseNoteLine;
import com.digalco.erp.purchase.domain.model.vo.MonetaryAmount;
import com.digalco.erp.purchase.domain.model.vo.PaymentMethodCode;
import com.digalco.erp.purchase.domain.model.vo.PurchaseNoteId;
import com.digalco.erp.purchase.domain.model.vo.Quantity;
import com.digalco.erp.shared.domain.valueobjects.identity.Code;

import java.util.List;

// The translation of the purchase note commands into the aggregate. It is a static utility
// because it is shared by the synchronization and the audit use cases, and a bean would couple
// the two of them to the same conditional wiring.
public final class PurchaseNoteCommandMapper {

    // How the aggregate is built. The synchronization rejects a note whose taxable base does not
    // match the sum of its lines; the audit reports that same discrepancy instead of rejecting
    // the payload (ADR-007).
    public enum Construction {
        VALIDATED,
        BYPASS
    }

    private PurchaseNoteCommandMapper() {
    }

    public static PurchaseNote toDomain(PurchaseNoteCommand command, Construction construction) {
        if (command.issueDate() == null) {
            throw new InvalidPurchaseNoteValueException("purchase note issueDate must not be null");
        }
        // The values are built once, in the same order the arguments used to be evaluated, so the
        // exception that surfaces for a malformed payload does not change with the construction.
        PurchaseNoteId id = PurchaseNoteId.create(command.exercise(), command.noteNumber());
        Code providerCode = Code.create(command.providerCode());
        PaymentMethodCode paymentMethodCode = PaymentMethodCode.create(command.paymentMethodCode());
        MonetaryAmount taxableBase = MonetaryAmount.create(command.taxableBase());
        MonetaryAmount vatAmount = MonetaryAmount.create(command.vatAmount());
        MonetaryAmount totalAmount = MonetaryAmount.create(command.totalAmount());
        List<PurchaseNoteLine> lines = command.lines().stream().map(PurchaseNoteCommandMapper::toDomain).toList();
        return switch (construction) {
            case VALIDATED -> PurchaseNote.create(id, command.issueDate(), providerCode, paymentMethodCode,
                    taxableBase, vatAmount, totalAmount, lines);
            case BYPASS -> new PurchaseNote(id, command.issueDate(), providerCode, paymentMethodCode,
                    taxableBase, vatAmount, totalAmount, lines);
        };
    }

    // The value objects are always built with their validated factories, so an absent amount or a
    // blank product code remains a malformed payload in both flows.
    private static PurchaseNoteLine toDomain(PurchaseNoteLineCommand line) {
        return PurchaseNoteLine.create(
                line.lineNumber(),
                line.productCode(),
                Quantity.create(line.quantity()),
                MonetaryAmount.create(line.unitPrice()),
                MonetaryAmount.create(line.subtotal()),
                line.description());
    }
}
