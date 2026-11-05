package com.digalco.erp.sales.note.infrastructure.erp.wingest.gateway;

import com.digalco.erp.sales.note.application.ports.ErpSalesNoteAuditGateway;
import com.digalco.erp.sales.note.application.usecase.SalesNoteAuditSnapshot;
import com.digalco.erp.sales.note.domain.entities.SalesNote;
import com.digalco.erp.sales.note.domain.entities.SalesNoteLine;
import com.digalco.erp.sales.note.domain.valueobjects.NoteNumber;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.entity.SalesNoteEntity;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.entity.SalesNoteLineEntity;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.mapper.SalesNoteDefaults;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.mapper.SalesNoteEntityMapper;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.mapper.SalesNoteLineEntityMapper;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.mapper.identification.SalesNoteIdentificationMapper;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.mapper.snapshot.SalesNoteAuditSnapshotMapper;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.repository.WingestSalesNoteJpaRepository;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.repository.WingestSalesNoteLineJpaRepository;
import com.digalco.erp.shared.application.projection.PaymentMethodProjection;
import com.digalco.erp.shared.domain.valueobjects.fiscal.Exercise;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

// The Wingest adapter of the audit port. It is read only: it never writes a row, never advances a
// counter and never touches the invoice state of a note.
@Component
@ConditionalOnProperty(name = "erp.adapter", havingValue = "wingest")
public class WingestSalesNoteAuditGateway implements ErpSalesNoteAuditGateway {

    private static final Logger log = LoggerFactory.getLogger(WingestSalesNoteAuditGateway.class);

    // The technical sequences of the ERP are allocated by the counter service, but the audit
    // allocates nothing: the identifiers are write only and never compared, so a dummy is enough.
    private static final long ID_VENTA_DUMMY = 0L;
    private static final int ID_LINEA_DUMMY = 0;

    private final WingestSalesNoteJpaRepository headerRepository;

    private final WingestSalesNoteLineJpaRepository lineRepository;

    public WingestSalesNoteAuditGateway(WingestSalesNoteJpaRepository headerRepository,
                                        WingestSalesNoteLineJpaRepository lineRepository) {
        this.headerRepository = headerRepository;
        this.lineRepository = lineRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public SalesNoteAuditSnapshot expectedSnapshot(SalesNote note, PaymentMethodProjection paymentMethod) {
        log.debug("expectedSnapshot exercise={} number={}", note.exercise().value(), note.number().value());
        // The expected side is built with the writers of the ERP, so the rules of truncation,
        // scale and currency are the ones of the real write path.
        SalesNoteEntity entity = SalesNoteEntityMapper.toEntity(note, paymentMethod, ID_VENTA_DUMMY);
        List<SalesNoteLineEntity> lines = new ArrayList<>();
        for (SalesNoteLine line : note.lines()) {
            lines.add(SalesNoteLineEntityMapper.toEntity(line, note, ID_LINEA_DUMMY));
        }
        return SalesNoteAuditSnapshotMapper.toSnapshot(entity, lines);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<SalesNoteAuditSnapshot> findSnapshot(Exercise exercise, NoteNumber number) {
        log.debug("findSnapshot exercise={} number={}", exercise.value(), number.value());
        // The natural key of the row is the channel, the exercise and the number: the billing
        // series is an attribute of the row, never part of its identity. The ERP stores the
        // exercise with two digits, so the lookup uses the stored form (ADR-037).
        Integer storedExercise = SalesNoteIdentificationMapper.toStoredExercise(exercise);
        return headerRepository
                .findByIdCanAndIdEjealbAndIdNumalb(SalesNoteDefaults.CHANNEL, storedExercise, number.value())
                .map(entity -> snapshotOf(entity, storedExercise, number.value()));
    }

    @Override
    @Transactional(readOnly = true)
    public List<SalesNoteAuditSnapshot> findSnapshotsBetween(LocalDate from, LocalDate to) {
        log.debug("findSnapshotsBetween from={} to={}", from, to);
        // The window is inclusive by day and the issue date is a datetime, so the last day is
        // reached with the exclusive bound of the following day.
        List<SalesNoteEntity> notes = headerRepository.findByIssueDateRange(SalesNoteDefaults.CHANNEL,
                from.atStartOfDay(), to.plusDays(1).atStartOfDay());
        List<SalesNoteAuditSnapshot> snapshots = new ArrayList<>(notes.size());
        for (SalesNoteEntity note : notes) {
            snapshots.add(snapshotOf(note, note.getId().getEjealb(), note.getId().getNumalb()));
        }
        return snapshots;
    }

    // The snapshot of a row: the header and the lines of the note are read as they are stored.
    private SalesNoteAuditSnapshot snapshotOf(SalesNoteEntity entity, Integer storedExercise, Integer number) {
        List<SalesNoteLineEntity> lines = lineRepository
                .findByIdentificationCanAndIdentificationEjealbAndIdentificationNumalbOrderByIdentificationNumlinAsc(
                        SalesNoteDefaults.CHANNEL, storedExercise, number);
        return SalesNoteAuditSnapshotMapper.toSnapshot(entity, lines);
    }
}
