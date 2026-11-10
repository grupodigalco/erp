package com.digalco.erp.purchase.infrastructure.erp.wingest.gateway;

import com.digalco.erp.purchase.application.dto.PurchaseNoteHeader;
import com.digalco.erp.purchase.application.ports.ErpPurchaseNoteAuditGateway;
import com.digalco.erp.purchase.domain.model.PurchaseNote;
import com.digalco.erp.purchase.domain.model.PurchaseNoteLine;
import com.digalco.erp.purchase.domain.model.vo.PurchaseNoteNumber;
import com.digalco.erp.purchase.infrastructure.erp.wingest.entity.PurchaseNoteEntity;
import com.digalco.erp.purchase.infrastructure.erp.wingest.entity.PurchaseNoteLineEntity;
import com.digalco.erp.purchase.infrastructure.erp.wingest.mapper.PurchaseNoteDefaults;
import com.digalco.erp.purchase.infrastructure.erp.wingest.mapper.PurchaseNoteEntityMapper;
import com.digalco.erp.purchase.infrastructure.erp.wingest.mapper.PurchaseNoteLineEntityMapper;
import com.digalco.erp.purchase.infrastructure.erp.wingest.mapper.identification.PurchaseNoteDocumentKeyMapper;
import com.digalco.erp.purchase.infrastructure.erp.wingest.mapper.identification.PurchaseNoteIdentificationMapper;
import com.digalco.erp.purchase.infrastructure.erp.wingest.mapper.snapshot.PurchaseNoteAuditSnapshotMapper;
import com.digalco.erp.purchase.infrastructure.erp.wingest.repository.PurchaseNoteHeaderRow;
import com.digalco.erp.purchase.infrastructure.erp.wingest.repository.WingestPurchaseNoteJpaRepository;
import com.digalco.erp.purchase.infrastructure.erp.wingest.repository.WingestPurchaseNoteLineJpaRepository;
import com.digalco.erp.shared.application.audit.AuditSnapshot;
import com.digalco.erp.shared.domain.valueobjects.fiscal.Exercise;
import com.digalco.erp.shared.infrastructure.erp.wingest.error.WingestSqlExceptionTranslator;
import com.digalco.erp.shared.infrastructure.erp.wingest.mapping.WingestDateTranslator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.dao.DataAccessException;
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
public class WingestPurchaseNoteAuditGateway implements ErpPurchaseNoteAuditGateway {

    private static final Logger log = LoggerFactory.getLogger(WingestPurchaseNoteAuditGateway.class);

    // The technical sequences of the ERP are allocated by the counter service, but the audit
    // allocates nothing: the identifiers are write only and never compared, so a dummy is enough.
    private static final long ID_COMPRA_DUMMY = 0L;
    private static final int ID_LINEA_DUMMY = 0;

    private final WingestPurchaseNoteJpaRepository headerRepository;

    private final WingestPurchaseNoteLineJpaRepository lineRepository;

    public WingestPurchaseNoteAuditGateway(WingestPurchaseNoteJpaRepository headerRepository,
                                            WingestPurchaseNoteLineJpaRepository lineRepository) {
        this.headerRepository = headerRepository;
        this.lineRepository = lineRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public AuditSnapshot expectedSnapshot(PurchaseNote note) {
        log.debug("expectedSnapshot exercise={} number={}", note.id().exercise().value(), note.id().number().value());
        // The expected side is built with the writers of the ERP, so the rules of truncation,
        // scale and rounding are the ones of the real write path.
        PurchaseNoteEntity entity = PurchaseNoteEntityMapper.toEntity(note, ID_COMPRA_DUMMY);
        List<PurchaseNoteLineEntity> lines = new ArrayList<>();
        for (PurchaseNoteLine line : note.lines()) {
            lines.add(PurchaseNoteLineEntityMapper.toEntity(line, note, ID_LINEA_DUMMY));
        }
        return PurchaseNoteAuditSnapshotMapper.toSnapshot(entity, lines);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<AuditSnapshot> findSnapshot(Exercise exercise, PurchaseNoteNumber number) {
        log.debug("findSnapshot exercise={} number={}", exercise.value(), number.value());
        try {
            // The natural key of the row is the channel, the exercise and the number. The ERP stores
            // the exercise with two digits, so the lookup uses the stored form (ADR-037).
            Integer storedExercise = PurchaseNoteIdentificationMapper.toStoredExercise(exercise);
            return headerRepository
                    .findByIdCanAndIdEjealbAndIdNumalb(PurchaseNoteDefaults.CHANNEL, storedExercise, number.value())
                    .map(entity -> snapshotOf(entity, storedExercise, number.value()));
        } catch (DataAccessException ex) {
            throw WingestSqlExceptionTranslator.technicalFailure("purchase.audit.snapshot", ex);
        }
    }

    @Override
    @Transactional(readOnly = true)
    public List<PurchaseNoteHeader> findByDateRange(LocalDate startDate, LocalDate endDate) {
        log.debug("findByDateRange startDate={} endDate={}", startDate, endDate);
        try {
            // The window is inclusive by day and the issue date is a datetime, so the last day is
            // reached with the exclusive bound of the following day.
            List<PurchaseNoteHeaderRow> rows = headerRepository.findByIssueDateRange(PurchaseNoteDefaults.CHANNEL,
                    WingestDateTranslator.toColumn(startDate), WingestDateTranslator.exclusiveUpperBound(endDate));
            List<PurchaseNoteHeader> headers = new ArrayList<>(rows.size());
            for (PurchaseNoteHeaderRow row : rows) {
                headers.add(new PurchaseNoteHeader(
                        PurchaseNoteDocumentKeyMapper.toDocumentKey(row.ejealb(), row.numalb()),
                        row.can(),
                        row.ejealb() == null ? 0 : row.ejealb(),
                        row.numalb() == null ? 0 : row.numalb(),
                        WingestDateTranslator.toDomain(row.fecalb()),
                        row.codpro() == null ? 0 : row.codpro(),
                        row.totfac()));
            }
            return headers;
        } catch (DataAccessException ex) {
            throw WingestSqlExceptionTranslator.technicalFailure("purchase.audit.batch", ex);
        }
    }


    // The snapshot of a row: the header and the lines of the note are read as they are stored.
    private AuditSnapshot snapshotOf(PurchaseNoteEntity entity, Integer storedExercise, Integer number) {
        List<PurchaseNoteLineEntity> lines = lineRepository
                .findByIdentificationCanAndIdentificationEjealbAndIdentificationNumalbOrderByIdentificationNumlinAsc(
                        PurchaseNoteDefaults.CHANNEL, storedExercise, number);
        return PurchaseNoteAuditSnapshotMapper.toSnapshot(entity, lines);
    }
}
