package com.digalco.erp.purchase.note.infrastructure.erp.wingest.gateway;

import com.digalco.erp.purchase.note.application.ports.ErpPurchaseNoteGateway;
import com.digalco.erp.purchase.note.application.usecase.PurchaseNoteAlreadyInvoicedException;
import com.digalco.erp.purchase.note.domain.model.PurchaseNote;
import com.digalco.erp.purchase.note.domain.model.PurchaseNoteLine;
import com.digalco.erp.purchase.note.domain.model.vo.PurchaseNoteId;
import com.digalco.erp.purchase.note.infrastructure.erp.wingest.entity.PurchaseNoteEntity;
import com.digalco.erp.purchase.note.infrastructure.erp.wingest.entity.PurchaseNoteLineEntity;
import com.digalco.erp.purchase.note.infrastructure.erp.wingest.mapper.PurchaseNoteDefaults;
import com.digalco.erp.purchase.note.infrastructure.erp.wingest.mapper.PurchaseNoteEntityMapper;
import com.digalco.erp.purchase.note.infrastructure.erp.wingest.mapper.PurchaseNoteLineEntityMapper;
import com.digalco.erp.purchase.note.infrastructure.erp.wingest.mapper.identification.PurchaseNoteIdentificationMapper;
import com.digalco.erp.purchase.note.infrastructure.erp.wingest.mapper.line.PurchaseNoteLineIdentificationMapper;
import com.digalco.erp.purchase.note.infrastructure.erp.wingest.repository.PurchaseNoteBillingStatus;
import com.digalco.erp.purchase.note.infrastructure.erp.wingest.repository.WingestPurchaseNoteJpaRepository;
import com.digalco.erp.purchase.note.infrastructure.erp.wingest.repository.WingestPurchaseNoteLineJpaRepository;
import com.digalco.erp.shared.application.projection.PaymentMethodProjection;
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
public class WingestPurchaseNoteGateway implements ErpPurchaseNoteGateway {

    private static final Logger log = LoggerFactory.getLogger(WingestPurchaseNoteGateway.class);

    private final WingestPurchaseNoteJpaRepository headerRepository;

    private final WingestPurchaseNoteLineJpaRepository lineRepository;

    private final WingestCounterService counterService;

    public WingestPurchaseNoteGateway(WingestPurchaseNoteJpaRepository headerRepository,
                                      WingestPurchaseNoteLineJpaRepository lineRepository,
                                      WingestCounterService counterService) {
        this.headerRepository = headerRepository;
        this.lineRepository = lineRepository;
        this.counterService = counterService;
    }

    @Override
    @Transactional(readOnly = true)
    public boolean isAlreadyInvoiced(PurchaseNoteId id) {
        log.debug("isAlreadyInvoiced exercise={} number={}", id.exercise().value(), id.number().value());
        try {
            // The natural key of the row is the channel, the exercise and the number. An absent row is
            // not an invoiced note.
            return billingStatus(id)
                    .map(PurchaseNoteBillingStatus::invoiced)
                    .orElse(false);
        } catch (DataAccessException ex) {
            throw WingestSqlExceptionTranslator.technicalFailure("purchase.status", ex);
        }
    }

    @Override
    @Transactional(readOnly = true)
    public boolean exists(PurchaseNoteId id) {
        log.debug("exists exercise={} number={}", id.exercise().value(), id.number().value());
        try {
            return headerRepository
                    .findByIdCanAndIdEjealbAndIdNumalb(PurchaseNoteDefaults.CHANNEL,
                            PurchaseNoteIdentificationMapper.toStoredExercise(id.exercise()), id.number().value())
                    .isPresent();
        } catch (DataAccessException ex) {
            throw WingestSqlExceptionTranslator.technicalFailure("purchase.exists", ex);
        }
    }

    @Override
    @Transactional
    public void delete(PurchaseNoteId id) {
        log.debug("delete exercise={} number={}", id.exercise().value(), id.number().value());
        try {
            Integer storedExercise = PurchaseNoteIdentificationMapper.toStoredExercise(id.exercise());
            Integer number = id.number().value();
            Optional<PurchaseNoteEntity> header = headerRepository
                    .findByIdCanAndIdEjealbAndIdNumalb(PurchaseNoteDefaults.CHANNEL, storedExercise, number);
            if (header.isEmpty()) {
                // The adapter stays idempotent: the policy of the "not found" answer belongs to the
                // use case, which owns the error contract of the capability.
                return;
            }
            // The billing state is read again inside this transaction: a note invoiced after the
            // validation of the use case must not be deleted.
            if (billingStatus(id).map(PurchaseNoteBillingStatus::invoiced).orElse(false)) {
                throw new PurchaseNoteAlreadyInvoicedException(id);
            }
            // The lines go first: the line table holds a foreign key to the header table. They are
            // looked up with the same exercise as the header, because the ERP stores the exercise
            // with two digits.
            List<PurchaseNoteLineEntity> lines = lineRepository
                    .findByIdentificationCanAndIdentificationEjealbAndIdentificationNumalbOrderByIdentificationNumlinAsc(
                            PurchaseNoteDefaults.CHANNEL, storedExercise, number);
            if (!lines.isEmpty()) {
                lineRepository.deleteAll(lines);
                // The line rows must reach the database before the header row is removed: the schema
                // cascade is a safety net, the ordered delete is the mechanism.
                lineRepository.flush();
            }
            headerRepository.delete(header.get());
        } catch (DataAccessException ex) {
            throw WingestSqlExceptionTranslator.technicalFailure("purchase.delete", ex);
        }
    }

    // The billing state of a note, read by its natural key. The rule "NUMFAC > 0 means invoiced"
    // lives in the projection, so it is applied in one place only.
    private Optional<PurchaseNoteBillingStatus> billingStatus(PurchaseNoteId id) {
        return headerRepository
                .findBillingStatusByIdCanAndIdEjealbAndIdNumalb(PurchaseNoteDefaults.CHANNEL,
                        PurchaseNoteIdentificationMapper.toStoredExercise(id.exercise()), id.number().value());
    }

    @Override
    @Transactional
    public PurchaseNote save(PurchaseNote note, PaymentMethodProjection paymentMethod) {
        log.debug("save exercise={} number={}", note.id().exercise().value(), note.id().number().value());
        try {
            // The capacity of the payment method column is checked before anything else: the note is
            // rejected before the lookup, before the counters are consumed and before a row is written.
            String forpagCode = forpagCodeOf(paymentMethod);
            PurchaseNoteEntityMapper.requireForpagCapacity(forpagCode);
            Integer storedExercise = PurchaseNoteIdentificationMapper.toStoredExercise(note.id().exercise());
            Integer number = note.id().number().value();
            Optional<PurchaseNoteEntity> stored = headerRepository
                    .findByIdCanAndIdEjealbAndIdNumalb(PurchaseNoteDefaults.CHANNEL, storedExercise, number);
            if (stored.isEmpty()) {
                return create(note, storedExercise, number, forpagCode, paymentMethod);
            }
            return update(note, stored.get(), storedExercise, number, forpagCode, paymentMethod);
        } catch (DataAccessException ex) {
            throw WingestSqlExceptionTranslator.technicalFailure("purchase.save", ex);
        }
    }

    // The FORPAG column holds the CODE of the catalogue row that carries the name of the payment
    // method, so the code of the resolved projection is what the write path stores.
    private static String forpagCodeOf(PaymentMethodProjection paymentMethod) {
        if (paymentMethod == null) {
            return null;
        }
        return paymentMethod.paymentMethodCode();
    }

    private PurchaseNote create(PurchaseNote note, Integer storedExercise, Integer number, String forpagCode,
                                PaymentMethodProjection paymentMethod) {
        // The counters are consumed before the header is built: the advance is a bulk UPDATE
        // that clears the persistence context, so nothing may be pending in it (ADR-026).
        long idCompra = counterService.nextValue(TechnicalSequenceKey.forPurchaseId(), PurchaseNoteDefaults.USER_CODE);
        counterService.ensureAndAdvance(DomainCounterKey.forPurchaseNote(storedExercise), number,
                PurchaseNoteDefaults.USER_CODE);
        // The lines of the note take a single block of identifiers: one write for the whole note.
        List<Integer> lineIds = note.lines().isEmpty() ? List.of() : reserveLineIds(note.lines().size());
        PurchaseNoteEntity entity = PurchaseNoteEntityMapper.toEntity(note, idCompra, forpagCode);
        // The line key is an IDENTITY column and the line table holds a foreign key to the header
        // table, so the header row must exist before the line rows are inserted. The explicit
        // flush fixes that order.
        headerRepository.saveAndFlush(entity);
        List<PurchaseNoteLineEntity> lines = lineEntities(note, lineIds);
        if (!lines.isEmpty()) {
            lineRepository.saveAll(lines);
        }
        lineRepository.flush();
        return rehydrate(note.id(), paymentMethod);
    }

    private PurchaseNote update(PurchaseNote note, PurchaseNoteEntity entity, Integer storedExercise, Integer number,
                                String forpagCode, PaymentMethodProjection paymentMethod) {
        Integer invoiceNumber = entity.getBilling() == null ? null : entity.getBilling().getNumfac();
        if (PurchaseNoteBillingStatus.isInvoicedNumber(invoiceNumber)) {
            throw new PurchaseNoteAlreadyInvoicedException(note.id());
        }
        // The loaded row is mutated, so its invoice state and internal identifiers survive.
        PurchaseNoteEntityMapper.updateEntity(entity, note, forpagCode);
        headerRepository.save(entity);
        // The lines belong to the row that was loaded, and the ERP stores the exercise with two
        // digits, so they are looked up with the same exercise as the header.
        reconcileLines(note, storedExercise, number);
        verifyReconciledLines(note, storedExercise, number);
        // The reload observes the persisted state, so the rows leave the persistence context
        // before they are read back.
        headerRepository.flush();
        lineRepository.flush();
        return rehydrate(note.id(), paymentMethod);
    }

    // The note is read back from the rows the write path just persisted: the natural key of the
    // header is the channel, the exercise and the number, because the series is an attribute of
    // the row and not part of its identity.
    private PurchaseNote rehydrate(PurchaseNoteId id, PaymentMethodProjection paymentMethod) {
        Integer storedExercise = PurchaseNoteIdentificationMapper.toStoredExercise(id.exercise());
        Optional<PurchaseNoteEntity> found = headerRepository
                .findByIdCanAndIdEjealbAndIdNumalb(PurchaseNoteDefaults.CHANNEL, storedExercise, id.number().value());
        if (found.isEmpty()) {
            throw WingestSqlExceptionTranslator.technicalFailure(
                    "purchase.save",
                    "Purchase note " + id.exercise().value() + "/" + id.number().value()
                            + " missing after save (UPSERT should always leave a row)");
        }
        PurchaseNoteEntity entity = found.get();
        // The projection the application layer already resolved is reused: the catalogue is not
        // consulted a second time.
        PurchaseNote header = PurchaseNoteEntityMapper.toDomain(entity, paymentMethod);
        // The lines belong to the row that was loaded, and the ERP stores the exercise with two
        // digits, so they are read with the same exercise as the header.
        List<PurchaseNoteLineEntity> storedLines = lineRepository
                .findByIdentificationCanAndIdentificationEjealbAndIdentificationNumalbOrderByIdentificationNumlinAsc(
                        PurchaseNoteDefaults.CHANNEL, storedExercise, id.number().value());
        // The line table stores neither the currency, nor the exchange rate, nor the VAT rate:
        // the header is the only source of that context, so the lines are rehydrated with it.
        Currency currency = header.currency().currency();
        BigDecimal exchangeRate = header.currency().exchangeRate().rate();
        List<PurchaseNoteLine> lines = PurchaseNoteLineEntityMapper.toDomain(storedLines, currency, exchangeRate,
                header.taxConfiguration());
        return PurchaseNoteEntityMapper.withLines(header, lines);
    }

    // The lines of the note are reconciled by their line number: the lines that the note no
    // longer carries are dropped, the lines that survive keep their row identity and their
    // line identifier, and the lines that the note adds take a single block of identifiers
    // reserved by the counter.
    private void reconcileLines(PurchaseNote note, Integer exercise, Integer number) {
        List<PurchaseNoteLineEntity> stored = lineRepository
                .findByIdentificationCanAndIdentificationEjealbAndIdentificationNumalbOrderByIdentificationNumlinAsc(
                        PurchaseNoteDefaults.CHANNEL, exercise, number);
        Map<Integer, PurchaseNoteLineEntity> storedByLineNumber = indexByLineNumber(stored);
        List<PurchaseNoteLine> incoming = note.lines();
        List<PurchaseNoteLineEntity> removed = removedLines(stored, incoming);
        if (!removed.isEmpty()) {
            lineRepository.deleteAll(removed);
        }
        List<PurchaseNoteLine> added = addedLines(incoming, storedByLineNumber);
        // The added lines take a single block of identifiers, reserved before they are built.
        List<Integer> reservedIds = added.isEmpty() ? List.of() : reserveLineIds(added.size());
        lineRepository.saveAll(reconciledLines(note, incoming, storedByLineNumber, reservedIds));
    }

    private Map<Integer, PurchaseNoteLineEntity> indexByLineNumber(List<PurchaseNoteLineEntity> stored) {
        Map<Integer, PurchaseNoteLineEntity> byLineNumber = new LinkedHashMap<>();
        for (PurchaseNoteLineEntity line : stored) {
            byLineNumber.put(line.getIdentification().getNumlin(), line);
        }
        return byLineNumber;
    }

    // The stored lines whose line number the note no longer carries.
    private List<PurchaseNoteLineEntity> removedLines(List<PurchaseNoteLineEntity> stored, List<PurchaseNoteLine> incoming) {
        Set<Integer> incomingLineNumbers = new LinkedHashSet<>();
        for (PurchaseNoteLine line : incoming) {
            incomingLineNumbers.add(lineNumber(line));
        }
        return stored.stream()
                .filter(line -> !incomingLineNumbers.contains(line.getIdentification().getNumlin()))
                .toList();
    }

    // The lines of the note whose line number is not stored yet.
    private List<PurchaseNoteLine> addedLines(List<PurchaseNoteLine> incoming,
                                               Map<Integer, PurchaseNoteLineEntity> storedByLineNumber) {
        return incoming.stream()
                .filter(line -> !storedByLineNumber.containsKey(lineNumber(line)))
                .toList();
    }

    // The lines the note carries: the stored ones are rewritten keeping the identity of their
    // row and the line identifier they already had, the added ones take the reserved identifiers.
    private List<PurchaseNoteLineEntity> reconciledLines(PurchaseNote note,
                                                         List<PurchaseNoteLine> incoming,
                                                         Map<Integer, PurchaseNoteLineEntity> storedByLineNumber,
                                                         List<Integer> reservedIds) {
        List<PurchaseNoteLineEntity> reconciled = new ArrayList<>(incoming.size());
        int nextReserved = 0;
        for (PurchaseNoteLine line : incoming) {
            PurchaseNoteLineEntity current = storedByLineNumber.get(lineNumber(line));
            if (current == null) {
                reconciled.add(PurchaseNoteLineEntityMapper.toEntity(line, note, reservedIds.get(nextReserved++)));
                continue;
            }
            PurchaseNoteLineEntity rewritten = PurchaseNoteLineEntityMapper.toEntity(line, note,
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
        return counterService.nextLineIds(TechnicalSequenceKey.forLineId(), count, PurchaseNoteDefaults.USER_CODE).stream()
                .map(Math::toIntExact)
                .toList();
    }

    private List<PurchaseNoteLineEntity> lineEntities(PurchaseNote note, List<Integer> lineIds) {
        List<PurchaseNoteLineEntity> entities = new ArrayList<>(note.lines().size());
        for (int index = 0; index < note.lines().size(); index++) {
            entities.add(PurchaseNoteLineEntityMapper.toEntity(note.lines().get(index), note, lineIds.get(index)));
        }
        return entities;
    }

    // The reconciliation pairs the lines by the number of line, which is the key the mapper
    // writes into NUMLIN.
    private Integer lineNumber(PurchaseNoteLine line) {
        return PurchaseNoteLineIdentificationMapper.toColumnNumber(line);
    }

    // A reconciliation that does not land exactly the expected lines is an incomplete
    // reconciliation, so it is detected instead of being assumed.
    private void verifyReconciledLines(PurchaseNote note, Integer exercise, Integer number) {
        List<PurchaseNoteLineEntity> persisted = lineRepository
                .findByIdentificationCanAndIdentificationEjealbAndIdentificationNumalbOrderByIdentificationNumlinAsc(
                        PurchaseNoteDefaults.CHANNEL, exercise, number);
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
                    "purchase.save",
                    "Purchase note " + exercise + "/" + number
                            + " holds the lines " + actual + " instead of the expected " + expected);
        }
    }

}
