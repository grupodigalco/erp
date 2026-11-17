package com.digalco.erp.purchase.note.infrastructure.erp.wingest.mapper.references;

import com.digalco.erp.purchase.note.domain.model.PurchaseNote;
import com.digalco.erp.purchase.note.domain.model.vo.DocumentObservations;
import com.digalco.erp.purchase.note.domain.model.vo.NoteReference;
import com.digalco.erp.purchase.note.domain.model.vo.ObservationText;
import com.digalco.erp.purchase.note.domain.model.vo.References;
import com.digalco.erp.purchase.note.infrastructure.erp.wingest.entity.PurchaseNoteEntity;
import com.digalco.erp.purchase.note.infrastructure.erp.wingest.entity.PurchaseNoteEntityReferences;
import com.digalco.erp.purchase.note.infrastructure.erp.wingest.mapper.PurchaseNoteDefaults;
import com.digalco.erp.shared.infrastructure.erp.mapping.MappingUtils;

public final class PurchaseNoteReferencesMapper {

    private PurchaseNoteReferencesMapper() {
    }

    public static void toEntity(PurchaseNoteEntity entity, PurchaseNote note) {
        writeReferences(entity, note);
    }

    // The references are pure content of the document, so an update writes them exactly like a
    // creation does.
    public static void updateEntity(PurchaseNoteEntity entity, PurchaseNote note) {
        writeReferences(entity, note);
    }

    private static void writeReferences(PurchaseNoteEntity entity, PurchaseNote note) {
        PurchaseNoteEntityReferences target = entity.getReferences();
        References references = note.references();
        target.setSuped(MappingUtils.truncate(referenceValue(references == null ? null
                : references.orderReference()), PurchaseNoteDefaults.SUPED_MAX));

        DocumentObservations observations = note.observations();
        target.setObsped(observationValue(observations == null ? null : observations.publicObservations()));
        target.setObsint(observationValue(observations == null ? null : observations.internalObservations()));

        target.setUltlin(note.lines() == null ? 0 : note.lines().size());
    }

    public static References toDomain(PurchaseNoteEntity entity) {
        PurchaseNoteEntityReferences references = entity.getReferences();
        return new References(
                toDomainNoteReference(references.getSuped()),
                // The customer order reference has no column in the purchase header.
                null,
                // The web order reference has no column in the purchase header.
                null);
    }

    public static DocumentObservations toDomainObservations(PurchaseNoteEntity entity) {
        PurchaseNoteEntityReferences references = entity.getReferences();
        return new DocumentObservations(
                toDomainObservation(references.getObsped()),
                toDomainObservation(references.getObsint()));
    }

    private static String referenceValue(NoteReference reference) {
        if (reference == null || reference.value() == null) {
            return "";
        }
        return reference.value();
    }

    private static String observationValue(ObservationText observation) {
        if (observation == null || observation.value() == null) {
            return "";
        }
        return observation.value();
    }

    private static NoteReference toDomainNoteReference(String value) {
        String reference = MappingUtils.nullIfBlank(value);
        return reference == null ? null : new NoteReference(reference);
    }

    private static ObservationText toDomainObservation(String value) {
        String observation = MappingUtils.nullIfBlank(value);
        return observation == null ? null : new ObservationText(observation);
    }
}
