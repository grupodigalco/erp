package com.digalco.erp.purchase.note.infrastructure.erp.wingest.mapper.identification;

import com.digalco.erp.purchase.note.domain.model.PurchaseNote;
import com.digalco.erp.purchase.note.domain.model.vo.PurchaseProvider;
import com.digalco.erp.purchase.note.infrastructure.erp.wingest.entity.PurchaseNoteEntity;
import com.digalco.erp.purchase.note.infrastructure.erp.wingest.entity.PurchaseNoteEntityId;
import com.digalco.erp.purchase.note.infrastructure.erp.wingest.mapper.PurchaseNoteDefaults;
import com.digalco.erp.shared.domain.valueobjects.billing.BillingSeries;
import com.digalco.erp.shared.domain.valueobjects.fiscal.Exercise;
import com.digalco.erp.shared.domain.valueobjects.fiscal.NoteNumber;
import com.digalco.erp.shared.domain.valueobjects.identity.Code;
import com.digalco.erp.shared.domain.valueobjects.name.TradeName;
import com.digalco.erp.shared.infrastructure.erp.wingest.billing.BillingSeriesColumnTranslator;

public final class PurchaseNoteIdentificationMapper {

    private PurchaseNoteIdentificationMapper() {
    }

    public static void toEntity(PurchaseNoteEntity entity, PurchaseNote note) {
        PurchaseNoteEntityId id = new PurchaseNoteEntityId();
        // The channel is the fixed Wingest document-type discriminator of a purchase note: it is
        // a rule of the integration, not a parameter. The write and the lookup must agree, and
        // the channel is part of the foreign key to the series catalogue, so the adapter writes
        // the rule and not a free value.
        id.setCan(PurchaseNoteDefaults.CHANNEL);
        id.setEjealb(toStoredExercise(note.id().exercise()));
        id.setNumalb(note.id().number().value());
        entity.setId(id);

        entity.getIdentification().setCodpro(note.provider().code().value());
        // The billing series travels in the SERFAC column, and the physical code of the series
        // belongs to the shared translator (ADR-042).
        entity.getIdentification().setSerfac(BillingSeriesColumnTranslator.toColumn(note.series()));
    }

    // The exercise as Wingest stores it: the fiscal year of the ERP lives in a two digit column,
    // so every read and every write of a purchase note uses the two digit form of the exercise.
    // This is the only place in the purchase module that knows how Wingest writes a fiscal year
    // (ADR-037).
    public static int toStoredExercise(Exercise exercise) {
        return exercise.value() % 100;
    }

    public static Exercise toDomainExercise(PurchaseNoteEntity entity) {
        // The read path uses the bypass constructor: a legacy row may carry an exercise outside
        // the validated range and the rehydration must not fail (ADR-007).
        return new Exercise(entity.getId().getEjealb());
    }

    public static NoteNumber toDomainNumber(PurchaseNoteEntity entity) {
        return new NoteNumber(entity.getId().getNumalb());
    }

    public static BillingSeries toDomainSeries(PurchaseNoteEntity entity) {
        return BillingSeriesColumnTranslator.toDomain(entity.getIdentification().getSerfac())
                .orElse(BillingSeries.MAIN);
    }

    public static Code toDomainProvider(PurchaseNoteEntity entity) {
        return new Code(entity.getIdentification().getCodpro());
    }

    // The header stores the provider code only: the trade name is not part of the header, so the
    // bypass constructor keeps it absent instead of an empty value object (ADR-007). The name
    // lives in the provider master, and it is resolved by the module that owns it.
    public static PurchaseProvider toDomainPurchaseProvider(PurchaseNoteEntity entity) {
        return new PurchaseProvider(new Code(entity.getIdentification().getCodpro()), new TradeName(null));
    }
}
