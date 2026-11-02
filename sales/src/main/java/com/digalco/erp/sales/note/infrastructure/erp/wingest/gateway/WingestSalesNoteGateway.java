package com.digalco.erp.sales.note.infrastructure.erp.wingest.gateway;

import com.digalco.erp.sales.note.application.ports.ErpSalesNoteGateway;
import com.digalco.erp.sales.note.application.usecase.ExternalSalesNoteStatus;
import com.digalco.erp.sales.note.application.usecase.SalesNoteAlreadyInvoicedException;
import com.digalco.erp.sales.note.domain.entities.SalesNote;
import com.digalco.erp.sales.note.domain.entities.SalesNoteLine;
import com.digalco.erp.sales.note.domain.valueobjects.BillingSeries;
import com.digalco.erp.sales.note.domain.valueobjects.NoteNumber;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.entity.SalesNoteEntity;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.entity.SalesNoteLineEntity;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.mapper.SalesNoteDefaults;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.mapper.SalesNoteEntityMapper;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.mapper.SalesNoteLineEntityMapper;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.repository.WingestSalesNoteJpaRepository;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.repository.WingestSalesNoteLineJpaRepository;
import com.digalco.erp.shared.application.ports.ErpPaymentMethodGateway;
import com.digalco.erp.shared.application.projection.PaymentMethodProjection;
import com.digalco.erp.shared.domain.valueobjects.fiscal.Exercise;
import com.digalco.erp.shared.domain.valueobjects.payment.PaymentMethod;
import com.digalco.erp.shared.infrastructure.erp.wingest.counter.service.WingestCounterService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

@Component
@ConditionalOnProperty(name = "erp.adapter", havingValue = "wingest")
public class WingestSalesNoteGateway implements ErpSalesNoteGateway {

    private static final Logger log = LoggerFactory.getLogger(WingestSalesNoteGateway.class);

    private final WingestSalesNoteJpaRepository headerRepository;

    private final WingestSalesNoteLineJpaRepository lineRepository;

    private final ErpPaymentMethodGateway paymentMethodGateway;

    private final WingestCounterService counterService;

    public WingestSalesNoteGateway(WingestSalesNoteJpaRepository headerRepository,
                                   WingestSalesNoteLineJpaRepository lineRepository,
                                   ErpPaymentMethodGateway paymentMethodGateway,
                                   WingestCounterService counterService) {
        this.headerRepository = headerRepository;
        this.lineRepository = lineRepository;
        this.paymentMethodGateway = paymentMethodGateway;
        this.counterService = counterService;
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<ExternalSalesNoteStatus> findNoteStatus(Exercise exercise, BillingSeries series,
                                                             NoteNumber number) {
        log.debug("findNoteStatus exercise={} series={} number={}", exercise.value(), series.code(), number.value());
        return headerRepository
                .findBillingStatusByIdCanAndIdEjealbAndIdNumalbAndIdentificationSerfac(
                        SalesNoteDefaults.CHANNEL, exercise.value(), number.value(), series.code())
                .map(status -> new ExternalSalesNoteStatus(true, status.invoiced(), status.total()));
    }

    @Override
    @Transactional
    public void create(SalesNote note) {
        log.debug("create exercise={} series={} number={}", note.exercise().value(), note.series().code(),
                note.number().value());
        // The counters are consumed before the header is built: the advance is a bulk UPDATE
        // that clears the persistence context, so nothing may be pending in it (ADR-026).
        long idVenta = counterService.nextSalesId(SalesNoteDefaults.USER_CODE);
        counterService.advanceSalesNote(note.exercise().value(), note.number().value(),
                SalesNoteDefaults.USER_CODE);
        PaymentMethodProjection projection = resolvePaymentMethod(note);
        SalesNoteEntity entity = SalesNoteEntityMapper.toEntity(note, projection, idVenta);
        // The line key is an IDENTITY column, so the header row must exist before the
        // line rows are inserted. The explicit flush fixes that order.
        headerRepository.saveAndFlush(entity);
        List<SalesNoteLineEntity> lines = lineEntities(note);
        if (!lines.isEmpty()) {
            lineRepository.saveAll(lines);
        }
        headerRepository.findByIdCanAndIdEjealbAndIdNumalb(SalesNoteDefaults.CHANNEL, note.exercise().value(),
                        note.number().value())
                .orElseThrow(() -> new IllegalStateException("Sales note " + note.exercise().value() + "/"
                        + note.number().value() + " missing after save (UPSERT should always leave a row)"));
    }

    @Override
    @Transactional
    public void update(SalesNote note) {
        log.debug("update exercise={} series={} number={}", note.exercise().value(), note.series().code(),
                note.number().value());
        Integer exercise = note.exercise().value();
        Integer number = note.number().value();
        SalesNoteEntity entity = headerRepository.findByIdCanAndIdEjealbAndIdNumalb(SalesNoteDefaults.CHANNEL,
                        exercise, number)
                .orElseThrow(() -> new IllegalStateException("Sales note " + exercise + "/" + number
                        + " does not exist in the external ERP"));
        Integer invoiceNumber = entity.getBilling() == null ? null : entity.getBilling().getNumfac();
        if (invoiceNumber != null && invoiceNumber > 0) {
            throw new SalesNoteAlreadyInvoicedException(exercise, note.series().code(), number);
        }
        PaymentMethodProjection projection = resolvePaymentMethod(note);
        // The loaded row is mutated, so its invoice state and internal identifiers survive.
        SalesNoteEntityMapper.updateEntity(entity, note, projection);
        headerRepository.save(entity);
        // The lines are rewritten as a whole: a bulk delete plus the insert of the new set.
        lineRepository.deleteByCanAndEjealbAndNumalb(SalesNoteDefaults.CHANNEL, exercise, number);
        lineRepository.saveAll(lineEntities(note));
        verifyRewrittenLines(note);
    }

    private List<SalesNoteLineEntity> lineEntities(SalesNote note) {
        return note.lines().stream()
                .map(line -> SalesNoteLineEntityMapper.toEntity(line, note))
                .toList();
    }

    // The catalogue owns the payment method code: an unresolved method is not an error,
    // it is an absent code, and the row keeps the code it already carries.
    private PaymentMethodProjection resolvePaymentMethod(SalesNote note) {
        PaymentMethod paymentMethod = note.paymentMethod();
        if (paymentMethod == null || paymentMethod.paymentMethod() == null) {
            return null;
        }
        String name = paymentMethod.paymentMethod().value();
        if (name == null || name.isBlank()) {
            return null;
        }
        return paymentMethodGateway.findByName(name).orElse(null);
    }

    // A rewrite that does not land exactly the expected lines is an incomplete rewrite,
    // so it is detected instead of being assumed.
    private void verifyRewrittenLines(SalesNote note) {
        List<SalesNoteLineEntity> persisted = lineRepository
                .findByIdentificationCanAndIdentificationEjealbAndIdentificationNumalbOrderByIdentificationNumlinAsc(
                        SalesNoteDefaults.CHANNEL, note.exercise().value(), note.number().value());
        List<Integer> expected = note.lines().stream()
                .map(SalesNoteLine::lineNumber)
                .map(lineNumber -> lineNumber.value())
                .sorted()
                .toList();
        List<Integer> actual = persisted.stream()
                .map(line -> line.getIdentification().getNumlin())
                .sorted()
                .toList();
        if (!actual.equals(expected)) {
            throw new IllegalStateException("Sales note " + note.exercise().value() + "/" + note.number().value()
                    + " holds the lines " + actual + " instead of the expected " + expected);
        }
    }
}
