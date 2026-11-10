package com.digalco.erp.purchase.infrastructure.erp.wingest.mapper;

import com.digalco.erp.purchase.application.error.PaymentMethodCodeTooLongException;
import com.digalco.erp.purchase.domain.model.PurchaseNote;
import com.digalco.erp.purchase.domain.model.vo.PaymentMethodCode;
import com.digalco.erp.purchase.infrastructure.erp.wingest.entity.PurchaseNoteEntity;
import com.digalco.erp.purchase.infrastructure.erp.wingest.mapper.identification.PurchaseNoteIdentificationMapper;
import com.digalco.erp.shared.infrastructure.erp.wingest.mapping.WingestDateTranslator;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import com.digalco.erp.shared.domain.valueobjects.money.DecimalScales;

public final class PurchaseNoteEntityMapper {

    // The bridge never invoices: a note is born uninvoiced.
    private static final int NOT_INVOICED = 0;

    // The capacity of the FORPAG column, which mirrors @Column(length = 2) of the commercial
    // conditions of the purchase note.
    public static final int FORPAG_MAX = 2;

    private PurchaseNoteEntityMapper() {
    }

    // The payment method is a round-trip field: it travels printed on the invoice the external
    // ERP produces, so a code that exceeds the column capacity cannot be truncated. The guard is
    // explicit and not part of the projection because the audit builds its expected side with the
    // real writers: a throwing projection would break the audit instead of reporting the
    // discrepancy. The adapter invokes it before it writes anything.
    public static void requireForpagCapacity(PaymentMethodCode paymentMethodCode) {
        int actual = paymentMethodCode.value().length();
        if (actual > FORPAG_MAX) {
            throw new PaymentMethodCodeTooLongException(FORPAG_MAX, actual);
        }
    }

    public static PurchaseNoteEntity toEntity(PurchaseNote note, long idCompra) {
        PurchaseNoteEntity entity = new PurchaseNoteEntity();
        PurchaseNoteIdentificationMapper.toEntity(entity, note);
        entity.getBilling().setEjefac(NOT_INVOICED);
        entity.getBilling().setNumfac(NOT_INVOICED);
        entity.getAudit().setCodusu(PurchaseNoteDefaults.USER_CODE);
        entity.getAudit().setComunica(PurchaseNoteDefaults.COMMUNICATION_FLAG);
        entity.getAudit().setSemana(NOT_INVOICED);
        entity.getAudit().setIdcompra(idCompra);
        writeIssueDate(entity, note);
        entity.getCommercialConditions().setForpag(note.paymentMethodCode().value());
        entity.getTotals().setTotfac(amount(note.totalAmount().value()));
        entity.getTotals().setImpbas1(amount(note.taxableBase().value()));
        entity.getTotals().setImpiva1(amount(note.vatAmount().value()));
        return entity;
    }

    // The update mutates the header that already exists in the database: the natural key, the
    // invoice state and the internal purchase identifier belong to the persisted row, so they are
    // never written here (ADR-025, ADR-026).
    public static void updateEntity(PurchaseNoteEntity target, PurchaseNote note) {
        writeIssueDate(target, note);
        target.getCommercialConditions().setForpag(note.paymentMethodCode().value());
        target.getTotals().setTotfac(amount(note.totalAmount().value()));
        target.getTotals().setImpbas1(amount(note.taxableBase().value()));
        target.getTotals().setImpiva1(amount(note.vatAmount().value()));
    }

    private static BigDecimal amount(BigDecimal value) {
        return DecimalScales.scale(value, DecimalScales.COLUMN_SCALE);
    }

    // A missing issue date is skipped instead of written: the columns are not nullable, so
    // writing null would fail, and the entity keeps the default it was constructed with.
    private static void writeIssueDate(PurchaseNoteEntity entity, PurchaseNote note) {
        LocalDateTime issueDate = WingestDateTranslator.toColumn(note.issueDate());
        if (issueDate == null) {
            return;
        }
        entity.getDates().setFecalb(issueDate);
        entity.getDates().setFecped(issueDate);
    }
}
