package com.digalco.erp.sales.note.infrastructure.erp.wingest.mapper.identification;

import com.digalco.erp.sales.note.domain.entities.SalesNote;
import com.digalco.erp.sales.note.domain.valueobjects.BillingSeries;
import com.digalco.erp.sales.note.domain.valueobjects.NoteNumber;
import com.digalco.erp.sales.note.domain.valueobjects.SalesCustomer;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.entity.SalesNoteEntity;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.entity.SalesNoteEntityId;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.entity.SalesNoteEntityIdentification;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.mapper.SalesNoteDefaults;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.mapper.billing.BillingSeriesColumnTranslator;
import com.digalco.erp.shared.domain.valueobjects.fiscal.Exercise;
import com.digalco.erp.shared.domain.valueobjects.identity.Code;
import com.digalco.erp.shared.domain.valueobjects.name.TradeName;

public final class SalesNoteIdentificationMapper {

    private SalesNoteIdentificationMapper() {
    }

    public static void toEntity(SalesNoteEntity entity, SalesNote note) {
        SalesNoteEntityId id = new SalesNoteEntityId();
        id.setCan(SalesNoteDefaults.CHANNEL);
        id.setEjealb(toStoredExercise(note.id().exercise()));
        id.setNumalb(note.id().number().value());
        entity.setId(id);

        SalesNoteEntityIdentification identification = entity.getIdentification();
        identification.setCodcli(note.customer().code().value());
        identification.setSerfac(BillingSeriesColumnTranslator.toColumn(note.series()));
    }

    // The exercise as Wingest stores it: the fiscal year of the ERP lives in a two digit column,
    // so every read and every write of a sales note uses the two digit form of the exercise.
    // This is the only place in the bridge that knows how Wingest writes a fiscal year (ADR-037).
    public static int toStoredExercise(Exercise exercise) {
        return exercise.value() % 100;
    }

    public static Exercise toDomainExercise(SalesNoteEntity entity) {
        // The read path uses the bypass constructor: a legacy row may carry an exercise outside
        // the validated range and the rehydration must not fail (ADR-007).
        return new Exercise(entity.getId().getEjealb());
    }

    public static BillingSeries toDomainSeries(SalesNoteEntity entity) {
        return BillingSeriesColumnTranslator.toDomain(entity.getIdentification().getSerfac())
                .orElse(BillingSeries.MAIN);
    }

    public static NoteNumber toDomainNumber(SalesNoteEntity entity) {
        return new NoteNumber(entity.getId().getNumalb());
    }

    public static SalesCustomer toDomainCustomer(SalesNoteEntity entity) {
        // The header stores the customer code only: the trade name is not part of the header, so
        // the bypass constructor keeps it absent instead of an empty value object (ADR-007).
        return new SalesCustomer(new Code(entity.getIdentification().getCodcli()), new TradeName(null));
    }
}
