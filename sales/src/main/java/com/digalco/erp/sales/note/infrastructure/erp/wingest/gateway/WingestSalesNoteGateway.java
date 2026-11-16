package com.digalco.erp.sales.note.infrastructure.erp.wingest.gateway;

import com.digalco.erp.sales.note.application.ports.ErpSalesNoteGateway;
import com.digalco.erp.sales.note.application.usecase.ExternalSalesNoteStatus;
import com.digalco.erp.sales.note.application.usecase.SalesNoteAlreadyInvoicedException;
import com.digalco.erp.sales.note.application.usecase.SalesNoteNotFoundException;
import com.digalco.erp.sales.note.domain.entities.SalesNote;
import com.digalco.erp.sales.note.domain.entities.SalesNoteLine;
import com.digalco.erp.sales.note.domain.valueobjects.SalesNoteId;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.entity.SalesNoteEntity;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.entity.SalesNoteLineEntity;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.mapper.SalesNoteDefaults;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.mapper.SalesNoteEntityMapper;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.mapper.SalesNoteLineEntityMapper;
import com.digalco.erp.shared.infrastructure.erp.wingest.billing.BillingSeriesColumnTranslator;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.mapper.identification.SalesNoteIdentificationMapper;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.mapper.line.SalesNoteLineIdentificationMapper;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.repository.WingestSalesNoteJpaRepository;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.repository.WingestSalesNoteLineJpaRepository;
import com.digalco.erp.shared.application.projection.PaymentMethodProjection;
import com.digalco.erp.shared.application.projection.PostalCodeProjection;
import com.digalco.erp.shared.domain.valueobjects.money.Currency;
import com.digalco.erp.shared.infrastructure.erp.wingest.counter.key.DomainCounterKey;
import com.digalco.erp.shared.infrastructure.erp.wingest.counter.key.TechnicalSequenceKey;
import com.digalco.erp.shared.infrastructure.erp.wingest.counter.service.WingestCounterService;
import com.digalco.erp.shared.infrastructure.erp.wingest.error.WingestSqlExceptionTranslator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

@Component
@ConditionalOnProperty(name = "erp.adapter", havingValue = "wingest")
public class WingestSalesNoteGateway implements ErpSalesNoteGateway {

    private static final Logger log = LoggerFactory.getLogger(WingestSalesNoteGateway.class);

    private final WingestSalesNoteJpaRepository headerRepository;

    private final WingestSalesNoteLineJpaRepository lineRepository;

    private final WingestCounterService counterService;

    public WingestSalesNoteGateway(WingestSalesNoteJpaRepository headerRepository,
                                   WingestSalesNoteLineJpaRepository lineRepository,
                                   WingestCounterService counterService) {
        this.headerRepository = headerRepository;
        this.lineRepository = lineRepository;
        this.counterService = counterService;
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<ExternalSalesNoteStatus> findNoteStatus(SalesNoteId id) {
        log.debug("findNoteStatus exercise={} number={}", id.exercise().value(), id.number().value());
        try {
            // The natural key of the row is the channel, the exercise and the number: the billing
            // series is an attribute of the row, never part of its identity, so it does not filter.
            return headerRepository
                    .findBillingStatusByIdCanAndIdEjealbAndIdNumalb(SalesNoteDefaults.CHANNEL,
                            SalesNoteIdentificationMapper.toStoredExercise(id.exercise()), id.number().value())
                    .map(status -> new ExternalSalesNoteStatus(true, status.invoiced(), status.total()));
        } catch (DataAccessException ex) {
            throw WingestSqlExceptionTranslator.technicalFailure("sales.status", ex);
        }
    }

    @Override
    @Transactional
    public SalesNote create(SalesNote note,
                            PaymentMethodProjection paymentMethod,
                            PostalCodeProjection postalCode) {
        log.debug("create exercise={} series={} number={}", note.id().exercise().value(),
                BillingSeriesColumnTranslator.toColumn(note.series()),
                note.id().number().value());
        try {
            // The counters are consumed before the header is built: the advance is a bulk UPDATE
            // that clears the persistence context, so nothing may be pending in it (ADR-026).
            long idVenta = counterService.nextValue(TechnicalSequenceKey.forSalesId(), SalesNoteDefaults.USER_CODE);
            counterService.ensureAndAdvance(
                    DomainCounterKey.forSalesNote(SalesNoteIdentificationMapper.toStoredExercise(note.id().exercise())),
                    note.id().number().value(), SalesNoteDefaults.USER_CODE);
            // The lines of the note take a single block of identifiers: one write for the whole note.
            // The aggregate guarantees at least one line, so the block is never empty.
            List<Integer> lineIds = reserveLineIds(note.lines().size());
            SalesNoteEntity entity = SalesNoteEntityMapper.toEntity(note, paymentMethod, postalCode, idVenta);
            // The line key is an IDENTITY column, so the header row must exist before the
            // line rows are inserted. The explicit flush fixes that order.
            headerRepository.saveAndFlush(entity);
            List<SalesNoteLineEntity> lines = lineEntities(note, lineIds);
            lineRepository.saveAll(lines);
            // The reload observes the persisted lines, so the line rows leave the persistence
            // context before the rows are read back.
            lineRepository.flush();
            return rehydrate(note.id(), paymentMethod, "sales.create");
        } catch (DataAccessException ex) {
            throw WingestSqlExceptionTranslator.technicalFailure("sales.create", ex);
        }
    }

    @Override
    @Transactional
    public SalesNote update(SalesNote note,
                            PaymentMethodProjection paymentMethod,
                            PostalCodeProjection postalCode) {
        log.debug("update exercise={} series={} number={}", note.id().exercise().value(),
                BillingSeriesColumnTranslator.toColumn(note.series()),
                note.id().number().value());
        try {
            Integer exercise = note.id().exercise().value();
            Integer number = note.id().number().value();
            Integer storedExercise = SalesNoteIdentificationMapper.toStoredExercise(note.id().exercise());
            SalesNoteEntity entity = headerRepository
                    .findByIdCanAndIdEjealbAndIdNumalb(SalesNoteDefaults.CHANNEL, storedExercise, number)
                    .orElseThrow(() -> new SalesNoteNotFoundException(exercise, number));
            Integer invoiceNumber = entity.getBilling() == null ? null : entity.getBilling().getNumfac();
            if (invoiceNumber != null && invoiceNumber > 0) {
                throw new SalesNoteAlreadyInvoicedException(note.id());
            }
            // The loaded row is mutated, so its invoice state and internal identifiers survive.
            SalesNoteEntityMapper.updateEntity(entity, note, paymentMethod, postalCode);
            headerRepository.save(entity);
            // The lines belong to the row that was loaded, and the ERP stores the exercise with two
            // digits, so they are looked up with the same exercise as the header.
            reconcileLines(note, storedExercise, number);
            verifyReconciledLines(note, storedExercise, number, "sales.update");
            // The reload observes the persisted state, so the rows leave the persistence context
            // before they are read back.
            headerRepository.flush();
            lineRepository.flush();
            return rehydrate(note.id(), paymentMethod, "sales.update");
        } catch (DataAccessException ex) {
            throw WingestSqlExceptionTranslator.technicalFailure("sales.update", ex);
        }
    }

    @Override
    @Transactional
    public void delete(SalesNoteId id) {
        log.debug("delete exercise={} number={}", id.exercise().value(), id.number().value());
        try {
            Integer storedExercise = SalesNoteIdentificationMapper.toStoredExercise(id.exercise());
            Integer number = id.number().value();
            Optional<SalesNoteEntity> header = headerRepository
                    .findByIdCanAndIdEjealbAndIdNumalb(SalesNoteDefaults.CHANNEL, storedExercise, number);
            if (header.isEmpty()) {
                return;
            }
            SalesNoteEntity entity = header.get();
            // The invoice state is read again inside this transaction: a note invoiced after the
            // validation of the use case must not be deleted.
            Integer invoiceNumber = entity.getBilling() == null ? null : entity.getBilling().getNumfac();
            if (invoiceNumber != null && invoiceNumber > 0) {
                throw new SalesNoteAlreadyInvoicedException(id);
            }
            // The lines go first: the line table holds a foreign key to the header table. They are
            // looked up with the same exercise as the header, because the ERP stores the exercise
            // with two digits.
            List<SalesNoteLineEntity> lines = lineRepository
                    .findByIdentificationCanAndIdentificationEjealbAndIdentificationNumalbOrderByIdentificationNumlinAsc(
                            SalesNoteDefaults.CHANNEL, storedExercise, number);
            if (!lines.isEmpty()) {
                lineRepository.deleteAll(lines);
                // The line rows must reach the database before the header row is removed.
                lineRepository.flush();
            }
            headerRepository.delete(entity);
        } catch (DataAccessException ex) {
            throw WingestSqlExceptionTranslator.technicalFailure("sales.delete", ex);
        }
    }

    // A SQL failure of the ERP is a technical failure: the classifier of the shared module owns
    // the category and the log, and the exception carries the classified message to the transport.
    // The note is read back from the rows the write path just persisted: the natural key of the
    // header is the channel, the exercise and the number, because the series is an attribute of
    // the row and not part of its identity.
    private SalesNote rehydrate(SalesNoteId id, PaymentMethodProjection paymentMethod, String operation) {
        Integer storedExercise = SalesNoteIdentificationMapper.toStoredExercise(id.exercise());
        Optional<SalesNoteEntity> found = headerRepository
                .findByIdCanAndIdEjealbAndIdNumalb(SalesNoteDefaults.CHANNEL, storedExercise, id.number().value());
        if (found.isEmpty()) {
            throw WingestSqlExceptionTranslator.technicalFailure(
                    operation,
                    "Sales note " + id.exercise().value() + "/" + id.number().value()
                            + " missing after save (UPSERT should always leave a row)");
        }
        SalesNoteEntity entity = found.get();
        // The projection the application layer already resolved is reused: the catalogue is not
        // consulted a second time.
        SalesNote header = SalesNoteEntityMapper.toDomain(entity, paymentMethod);
        // The lines belong to the row that was loaded, and the ERP stores the exercise with two
        // digits, so they are read with the same exercise as the header.
        List<SalesNoteLineEntity> storedLines = lineRepository
                .findByIdentificationCanAndIdentificationEjealbAndIdentificationNumalbOrderByIdentificationNumlinAsc(
                        SalesNoteDefaults.CHANNEL, storedExercise, id.number().value());
        // The line table stores neither the currency, nor the exchange rate, nor the VAT rate:
        // the header is the only source of that context, so the lines are rehydrated with it.
        Currency currency = header.currency().currency();
        BigDecimal exchangeRate = header.currency().exchangeRate().rate();
        List<SalesNoteLine> lines = SalesNoteLineEntityMapper.toDomain(storedLines, currency, exchangeRate,
                header.taxConfiguration());
        return SalesNoteEntityMapper.withLines(header, lines);
    }

    // The lines of the note are reconciled by their line number: the lines that the note no
    // longer carries are dropped, the lines that survive keep their row identity and their
    // line identifier, and the lines that the note adds take a single block of identifiers
    // reserved by the counter.
    private void reconcileLines(SalesNote note, Integer exercise, Integer number) {
        List<SalesNoteLineEntity> stored = lineRepository
                .findByIdentificationCanAndIdentificationEjealbAndIdentificationNumalbOrderByIdentificationNumlinAsc(
                        SalesNoteDefaults.CHANNEL, exercise, number);
        Map<Integer, SalesNoteLineEntity> storedByLineNumber = indexByLineNumber(stored);
        List<SalesNoteLine> incoming = note.lines();
        List<SalesNoteLineEntity> removed = removedLines(stored, incoming);
        if (!removed.isEmpty()) {
            lineRepository.deleteAll(removed);
        }
        List<SalesNoteLine> added = addedLines(incoming, storedByLineNumber);
        // The added lines take a single block of identifiers, reserved before they are built.
        List<Integer> reservedIds = added.isEmpty() ? List.of() : reserveLineIds(added.size());
        lineRepository.saveAll(reconciledLines(note, incoming, storedByLineNumber, reservedIds));
    }

    private Map<Integer, SalesNoteLineEntity> indexByLineNumber(List<SalesNoteLineEntity> stored) {
        Map<Integer, SalesNoteLineEntity> byLineNumber = new LinkedHashMap<>();
        for (SalesNoteLineEntity line : stored) {
            byLineNumber.put(line.getIdentification().getNumlin(), line);
        }
        return byLineNumber;
    }

    // The stored lines whose line number the note no longer carries.
    private List<SalesNoteLineEntity> removedLines(List<SalesNoteLineEntity> stored, List<SalesNoteLine> incoming) {
        Set<Integer> incomingLineNumbers = new LinkedHashSet<>();
        for (SalesNoteLine line : incoming) {
            incomingLineNumbers.add(lineNumber(line));
        }
        return stored.stream()
                .filter(line -> !incomingLineNumbers.contains(line.getIdentification().getNumlin()))
                .toList();
    }

    // The lines of the note whose line number is not stored yet.
    private List<SalesNoteLine> addedLines(List<SalesNoteLine> incoming,
                                            Map<Integer, SalesNoteLineEntity> storedByLineNumber) {
        return incoming.stream()
                .filter(line -> !storedByLineNumber.containsKey(lineNumber(line)))
                .toList();
    }

    // The lines the note carries: the stored ones are rewritten keeping the identity of their
    // row and the line identifier they already had, the added ones take the reserved identifiers.
    private List<SalesNoteLineEntity> reconciledLines(SalesNote note,
                                                      List<SalesNoteLine> incoming,
                                                      Map<Integer, SalesNoteLineEntity> storedByLineNumber,
                                                      List<Integer> reservedIds) {
        List<SalesNoteLineEntity> reconciled = new ArrayList<>(incoming.size());
        int nextReserved = 0;
        for (SalesNoteLine line : incoming) {
            SalesNoteLineEntity current = storedByLineNumber.get(lineNumber(line));
            if (current == null) {
                reconciled.add(SalesNoteLineEntityMapper.toEntity(line, note, reservedIds.get(nextReserved++)));
                continue;
            }
            SalesNoteLineEntity rewritten = SalesNoteLineEntityMapper.toEntity(line, note,
                    current.getIdentification().getIdlinea());
            rewritten.setIdrecno(current.getIdrecno());
            reconciled.add(rewritten);
        }
        return reconciled;
    }

    // The counter reserves the block in a single atomic write and hands back the consecutive
    // identifiers it took. The column of the line holds an int, so the reserved values are
    // narrowed here.
    private List<Integer> reserveLineIds(int count) {
        return counterService.nextLineIds(TechnicalSequenceKey.forLineId(), count, SalesNoteDefaults.USER_CODE).stream()
                .map(Math::toIntExact)
                .toList();
    }

    private List<SalesNoteLineEntity> lineEntities(SalesNote note, List<Integer> lineIds) {
        List<SalesNoteLineEntity> entities = new ArrayList<>(note.lines().size());
        for (int index = 0; index < note.lines().size(); index++) {
            entities.add(SalesNoteLineEntityMapper.toEntity(note.lines().get(index), note, lineIds.get(index)));
        }
        return entities;
    }

    // The reconciliation pairs the lines by the number of line, which is the key the mapper
    // writes into NUMLIN.
    private Integer lineNumber(SalesNoteLine line) {
        return SalesNoteLineIdentificationMapper.toColumnNumber(line);
    }

    // A reconciliation that does not land exactly the expected lines is an incomplete
    // reconciliation, so it is detected instead of being assumed.
    private void verifyReconciledLines(SalesNote note, Integer exercise, Integer number, String operation) {
        List<SalesNoteLineEntity> persisted = lineRepository
                .findByIdentificationCanAndIdentificationEjealbAndIdentificationNumalbOrderByIdentificationNumlinAsc(
                        SalesNoteDefaults.CHANNEL, exercise, number);
        List<Integer> expected = note.lines().stream()
                .map(this::lineNumber)
                .sorted()
                .toList();
        List<Integer> actual = persisted.stream()
                .map(line -> line.getIdentification().getNumlin())
                .sorted()
                .toList();
        if (!actual.equals(expected)) {
            throw WingestSqlExceptionTranslator.technicalFailure(
                    operation,
                    "Sales note " + exercise + "/" + number
                            + " holds the lines " + actual + " instead of the expected " + expected);
        }
    }
}
