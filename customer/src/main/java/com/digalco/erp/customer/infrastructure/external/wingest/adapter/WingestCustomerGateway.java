package com.digalco.erp.customer.infrastructure.external.wingest.adapter;

import com.digalco.erp.customer.application.dto.CustomerDto;
import com.digalco.erp.customer.application.ports.ErpCustomerGateway;
import com.digalco.erp.customer.application.mapper.CustomerDtoMapper;
import com.digalco.erp.customer.application.usecase.ErrorSincronizacion;
import com.digalco.erp.customer.domain.entities.Customer;
import com.digalco.erp.customer.infrastructure.external.wingest.entity.CustomerEntity;
import com.digalco.erp.customer.infrastructure.external.wingest.mapper.CustomerEntityMapper;
import com.digalco.erp.customer.infrastructure.external.wingest.repository.WingestCustomerJpaRepository;
import com.digalco.erp.customer.infrastructure.external.wingest.entity.CustomerEntityAddress;
import com.digalco.erp.shared.application.ports.ErpPostalCodeGateway;
import com.digalco.erp.shared.application.usecase.LocatePaymentMethodUseCase;
import com.digalco.erp.shared.application.usecase.LocatePostalCodeUseCase;
import com.digalco.erp.shared.application.usecase.PaymentMethodError;
import com.digalco.erp.shared.application.usecase.PostalCodeError;
import com.digalco.erp.shared.domain.valueobjects.Code;
import com.digalco.erp.shared.domain.valueobjects.Country;
import com.digalco.erp.shared.infrastructure.external.projection.PaymentMethodProjection;
import com.digalco.erp.shared.infrastructure.external.projection.PostalCodeProjection;
import com.digalco.erp.shared.result.Result;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

@Component
@ConditionalOnProperty(name = "erp.customer.adapter", havingValue = "wingest")
public class WingestCustomerGateway implements ErpCustomerGateway {

    private static final Logger log = LoggerFactory.getLogger(WingestCustomerGateway.class);

    private static final int MAX_DIAPAG_WINGEST = 2;

    // Wingest caps CIF at varchar(20) (verifactu carries it verbatim).
    // Domain is intentionally unbounded per ADR-006 — adapter is the
    // layer that turns a too-long cif into a 422, NOT a truncation.
    // Per ADR-009 (round-trip field policy): future IBAN/BIC follow
    // the same shape here; derived fields are silently truncated by
    // the mapper and never reach this gate. Message omits the raw cif
    // (PII concern).
    private static final String CIF_TOO_LONG_MESSAGE =
            "El cif del cliente excede los %d caracteres del ERP Externo (tiene %d). "
          + "No se puede truncar el identificador fiscal.";

    private final LocatePostalCodeUseCase locatePostalCodeUseCase;
    private final LocatePaymentMethodUseCase locatePaymentMethodUseCase;
    private final ErpPostalCodeGateway erpPostalCodeGateway;
    private final WingestCustomerJpaRepository jpaRepository;

    public WingestCustomerGateway(
            LocatePostalCodeUseCase locatePostalCodeUseCase,
            LocatePaymentMethodUseCase locatePaymentMethodUseCase,
            ErpPostalCodeGateway erpPostalCodeGateway,
            WingestCustomerJpaRepository jpaRepository) {
        this.locatePostalCodeUseCase = locatePostalCodeUseCase;
        this.locatePaymentMethodUseCase = locatePaymentMethodUseCase;
        this.erpPostalCodeGateway = erpPostalCodeGateway;
        this.jpaRepository = jpaRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Customer> findByCode(Code code) {
        log.debug("findByCode code={}", code.value());
        return jpaRepository.findById(code.value())
                .map(this::toDomainWithProjections);
    }

    // Read-path projection: only resolve postal when billingAddress has a
    // non-blank codpos (write path stores "" for absent address). On empty
    // lookup (legacy postal removed from Wingest's reference table) we
    // pass null — the read path never fails on stale reference data.
    private Customer toDomainWithProjections(CustomerEntity entity) {
        PostalCodeProjection postalProjection = resolvePostalProjection(entity);
        return CustomerEntityMapper.toDomain(entity, postalProjection);
    }

    private PostalCodeProjection resolvePostalProjection(CustomerEntity entity) {
        CustomerEntityAddress address = entity.getAddress();
        String codpos = address != null ? nz(address.getCodpos()) : "";
        if (codpos.isEmpty()) {
            return null;
        }
        Country country = new Country(CustomerEntityMapper.resolveCountryCode(entity), null);
        return erpPostalCodeGateway.findByFullCode(country, codpos).orElse(null);
    }

    private static String nz(String value) {
        return value == null ? "" : value;
    }

    @Override
    @Transactional
    public Result<CustomerDto, ErrorSincronizacion> save(Customer customer) {
        // CIF cap fires BEFORE the lookup pipeline and the JPA flush so
        // an over-long cif short-circuits with a clean 422 — never a flush
        // error, never a truncated identifier.
        String cif = CustomerEntityMapper.resolveCif(customer.identification());
        if (cif.length() > CustomerEntityMapper.CIF_MAX) {
            return new Result.Error<>(new ErrorSincronizacion.ValidationError(
                    String.format(CIF_TOO_LONG_MESSAGE,
                            CustomerEntityMapper.CIF_MAX, cif.length())));
        }

        // ERP-specific payment-days cap. Domain allows any size; Wingest
        // caps at 2. Guard lives here so the use case stays free of
        // ERP-specific concerns.
        int paymentDaysSize = customer.paymentMethod().paymentDays() == null
                ? 0
                : customer.paymentMethod().paymentDays().values().size();
        if (paymentDaysSize > MAX_DIAPAG_WINGEST) {
            return new Result.Error<>(new ErrorSincronizacion.ValidationError(
                    "Wingest sólo soporta hasta " + MAX_DIAPAG_WINGEST
                            + " días de pago (cliente tiene " + paymentDaysSize + ")"));
        }

        // Payment-method lookup is ALWAYS required: every customer carries
        // a payment method, and without a Wingest-resolved code we cannot
        // populate FORPAG.
        Result<PaymentMethodProjection, PaymentMethodError> pmResult =
                locatePaymentMethodUseCase.locate(customer.paymentMethod().paymentMethod().value());
        if (pmResult instanceof Result.Error<PaymentMethodProjection, PaymentMethodError> e) {
            return switch (e.cause()) {
                case PaymentMethodError.NotFound n -> new Result.Error<>(
                        new ErrorSincronizacion.ValidationError(
                                "ERP Externo no tiene forma de pago '" + n.name() + "'"));
                case PaymentMethodError.Validation v -> new Result.Error<>(
                        new ErrorSincronizacion.ValidationError(v.message()));
                case PaymentMethodError.Technical t -> new Result.Error<>(
                        new ErrorSincronizacion.TechnicalError(t.message()));
            };
        }
        String forpagCode = ((Result.Ok<PaymentMethodProjection, PaymentMethodError>) pmResult)
                .value().forpag();

        // Postal-code lookup is CONDITIONAL on billingAddress. A customer
        // without billingAddress skips the lookup entirely.
        PostalCodeProjection postalProjection = null;
        if (customer.billingAddress() != null) {
            Result<PostalCodeProjection, PostalCodeError> pcResult = locatePostalCodeUseCase.locate(
                    customer.billingAddress().country(),
                    customer.billingAddress().postalCode().value());
            if (pcResult instanceof Result.Error<PostalCodeProjection, PostalCodeError> e) {
                return switch (e.cause()) {
                    case PostalCodeError.NotFound n -> new Result.Error<>(
                            new ErrorSincronizacion.ValidationError(
                                    "ERP Externo no tiene códigos postales para el país '"
                                            + customer.billingAddress().country().code().value() + "'"));
                    case PostalCodeError.Validation v -> new Result.Error<>(
                            new ErrorSincronizacion.ValidationError(v.message()));
                    case PostalCodeError.Technical t -> new Result.Error<>(
                            new ErrorSincronizacion.TechnicalError(t.message()));
                };
            }
            postalProjection =
                    ((Result.Ok<PostalCodeProjection, PostalCodeError>) pcResult).value();
        }

        CustomerEntity entity = CustomerEntityMapper.toEntity(
                customer, forpagCode, postalProjection);

        // Spring Data's JpaRepository.save delegates to EntityManager.merge
        // when @Id is non-null — UPSERT semantics. Natural-PK design makes
        // this race-free for single-writer flows (Datom).
        log.info("save code={} forpag={} paymentDays={} billingAddress={}",
                customer.identification().code().value(),
                forpagCode,
                paymentDaysSize,
                customer.billingAddress() == null ? "absent" : "present");
        log.debug("mapped entity: {}", entity);
        jpaRepository.save(entity);

        // Reload + project to DTO: echo what actually landed in the DB
        // (audit timestamps, defaults, server-side adjustments) rather than
        // the input. The reload reuses the same PostalCodeProjection the
        // write path already resolved — no need to re-issue the lookup.
        // CustomerEntityMapper.toDomain uses bypass canonical constructors
        // (ADR-007) so legacy / sentinel column values (empty strings,
        // 1900-01-01 dates, etc.) survive the round-trip even when the
        // validated factories would reject them.
        Integer code = customer.identification().code().value();
        CustomerEntity reloaded = jpaRepository.findById(code)
                .orElseThrow(() -> new IllegalStateException(
                        "Customer " + code + " missing after save (UPSERT should always leave a row)"));
        Customer domain = CustomerEntityMapper.toDomain(reloaded, postalProjection);
        return new Result.Ok<>(CustomerDtoMapper.toDto(domain));
    }
}
