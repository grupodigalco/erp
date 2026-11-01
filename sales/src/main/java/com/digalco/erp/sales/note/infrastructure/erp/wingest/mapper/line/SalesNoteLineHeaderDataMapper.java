package com.digalco.erp.sales.note.infrastructure.erp.wingest.mapper.line;

import com.digalco.erp.sales.note.domain.entities.SalesNote;
import com.digalco.erp.sales.note.domain.entities.SalesNoteLine;
import com.digalco.erp.sales.note.domain.valueobjects.NoteReference;
import com.digalco.erp.sales.note.domain.valueobjects.References;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.entity.SalesNoteLineEntity;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.entity.SalesNoteLineEntityHeaderData;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.mapper.SalesNoteDefaults;
import com.digalco.erp.shared.domain.valueobjects.name.AgentName;
import com.digalco.erp.shared.infrastructure.erp.mapping.MappingUtils;
import com.digalco.erp.shared.infrastructure.erp.wingest.commercial.AgentColumnTranslator;

import java.util.Optional;

public final class SalesNoteLineHeaderDataMapper {

    private SalesNoteLineHeaderDataMapper() {
    }

    public static void toEntity(SalesNoteLineEntity entity, SalesNoteLine line, SalesNote note) {
        SalesNoteLineEntityHeaderData target = entity.getHeaderData();
        target.setCodcli(note.customer().code().value());
        target.setCodusu(SalesNoteDefaults.USER_CODE);
        target.setNumpedcli(MappingUtils.truncate(customerOrderReference(note), SalesNoteDefaults.NUMPEDCLI_MAX));
        // The line keeps a denormalized copy of the commercial agent of its header.
        target.setCodrep(AgentColumnTranslator.toColumn(note.commercialAgent().orElse(null)));
    }

    public static Optional<AgentName> toDomainCommercialAgent(SalesNoteLineEntity entity) {
        return AgentColumnTranslator.toDomain(entity.getHeaderData().getCodrep());
    }

    // The customer order reference belongs to the header but the line table keeps its own copy of
    // it, so the read path can rebuild the reference of the note from any of its lines.
    public static NoteReference toDomainCustomerOrderReference(SalesNoteLineEntity entity) {
        String reference = MappingUtils.nullIfBlank(entity.getHeaderData().getNumpedcli());
        return reference == null ? null : new NoteReference(reference);
    }

    private static String customerOrderReference(SalesNote note) {
        References references = note.references();
        if (references == null || references.customerOrderReference() == null) {
            return "";
        }
        String value = references.customerOrderReference().value();
        return value == null ? "" : value;
    }
}
