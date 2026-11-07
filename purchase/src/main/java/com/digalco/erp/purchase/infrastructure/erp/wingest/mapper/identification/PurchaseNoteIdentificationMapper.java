package com.digalco.erp.purchase.infrastructure.erp.wingest.mapper.identification;

import com.digalco.erp.purchase.domain.model.PurchaseNote;
import com.digalco.erp.purchase.domain.model.vo.PurchaseNoteNumber;
import com.digalco.erp.purchase.infrastructure.erp.wingest.entity.PurchaseNoteEntity;
import com.digalco.erp.purchase.infrastructure.erp.wingest.entity.PurchaseNoteEntityId;
import com.digalco.erp.purchase.infrastructure.erp.wingest.mapper.PurchaseNoteDefaults;
import com.digalco.erp.shared.domain.valueobjects.fiscal.Exercise;
import com.digalco.erp.shared.domain.valueobjects.identity.Code;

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

        entity.getIdentification().setCodpro(note.providerCode().value());
        entity.getIdentification().setSerfac(PurchaseNoteDefaults.SERFAC_MAIN);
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

    public static PurchaseNoteNumber toDomainNumber(PurchaseNoteEntity entity) {
        return new PurchaseNoteNumber(entity.getId().getNumalb());
    }

    public static Code toDomainProvider(PurchaseNoteEntity entity) {
        return new Code(entity.getIdentification().getCodpro());
    }
}
