package com.digalco.erp.sales.note.infrastructure.erp.wingest.mapper.references;

import com.digalco.erp.sales.note.domain.entities.SalesNote;
import com.digalco.erp.sales.note.domain.valueobjects.DocumentObservations;
import com.digalco.erp.sales.note.domain.valueobjects.NoteReference;
import com.digalco.erp.sales.note.domain.valueobjects.References;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.entity.SalesNoteEntity;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.entity.SalesNoteEntityReferences;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.mapper.SalesNoteDefaults;
import com.digalco.erp.shared.domain.valueobjects.text.ObservationText;
import com.digalco.erp.shared.infrastructure.erp.mapping.MappingUtils;

public final class SalesNoteReferencesMapper {

    private SalesNoteReferencesMapper() {
    }

    public static void toEntity(SalesNoteEntity entity, SalesNote note) {
        writeReferences(entity, note);
    }

    // The references are pure content of the document, so an update writes them exactly like a
    // creation does.
    public static void updateEntity(SalesNoteEntity entity, SalesNote note) {
        writeReferences(entity, note);
    }

    private static void writeReferences(SalesNoteEntity entity, SalesNote note) {
        SalesNoteEntityReferences target = entity.getReferences();
        References references = note.references();
        target.setSuped(MappingUtils.truncate(referenceValue(references == null ? null
                : references.orderReference()), SalesNoteDefaults.SUPED_MAX));

        DocumentObservations observations = note.observations();
        target.setObserva(observationValue(observations == null ? null : observations.publicObservations()));
        target.setObsint(observationValue(observations == null ? null : observations.internalObservations()));

        target.setUltlin((long) note.lines().size());
    }

    public static References toDomain(SalesNoteEntity entity) {
        SalesNoteEntityReferences references = entity.getReferences();
        return new References(
                toDomainNoteReference(references.getSuped()),
                // The customer order reference belongs to the line header, not to the note header.
                null,
                // The web order reference is stored as a number, so the original text is lost.
                null);
    }

    public static DocumentObservations toDomainObservations(SalesNoteEntity entity) {
        SalesNoteEntityReferences references = entity.getReferences();
        return new DocumentObservations(
                toDomainObservation(references.getObserva()),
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
