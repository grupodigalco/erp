package com.digalco.erp.customer.application.usecase;

import com.digalco.erp.customer.application.dto.CustomerDto;
import com.digalco.erp.customer.application.ports.ExternalCustomerRepository;
import com.digalco.erp.customer.domain.entities.Customer;
import com.digalco.erp.shared.domain.valueobjects.Code;
import com.digalco.erp.shared.domain.valueobjects.CountryCode;
import com.digalco.erp.shared.domain.valueobjects.LegalName;
import com.digalco.erp.shared.domain.valueobjects.TradeName;
import com.digalco.erp.shared.domain.valueobjects.VatNumber;
import com.digalco.erp.shared.result.Result;

/**
 * Temporary, minimal implementation that just keeps the module compiling
 * after the {@code Customer} aggregate signature change. The full
 * mapper-based implementation lands in Phase 4
 * (task {@code customer_dto_to_domain/4.3}).
 */
public class SyncCustomerUseCaseImpl implements SyncCustomerUseCase {
    private final ExternalCustomerRepository repository;

    public SyncCustomerUseCaseImpl(ExternalCustomerRepository repository) {
        this.repository = repository;
    }

    @Override
    public Result<CustomerDto, ErrorSincronizacion> execute(CustomerDto dto) {
        Code code = Code.of(dto.identification().code());
        CountryCode countryCode = CountryCode.valueOf(dto.identification().countryCode().toUpperCase());
        VatNumber vatNumber = VatNumber.of(countryCode, dto.identification().vatNumber());
        LegalName legalName = new LegalName(dto.identification().legalName());
        TradeName tradeName = new TradeName(dto.identification().tradeName());

        // TODO Phase 4: replace with CustomerMapper.toDomain(dto) and
        // add paymentDays.size() guard + DomainException handling.
        Customer customer = Customer.create(
                null, // identification placeholder
                null, // commercial placeholder
                null, // billingAddress placeholder
                null, // contact placeholder
                dto.registrationDate(),
                dto.notes());
        return repository.save(customer);
    }
}