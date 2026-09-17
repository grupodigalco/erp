package com.digalco.erp.customer.application.usecase;

import com.digalco.erp.customer.application.dto.CustomerDto;
import com.digalco.erp.customer.application.dto.CustomerIdentificationDto;
import com.digalco.erp.customer.application.ports.ExternalCustomerRepository;
import com.digalco.erp.customer.domain.entities.Customer;
import com.digalco.erp.customer.domain.valueobjects.BillingType;
import com.digalco.erp.customer.domain.valueobjects.IdentificationType;
import com.digalco.erp.customer.domain.valueobjects.PersonType;
import com.digalco.erp.customer.domain.valueobjects.ResidenceType;
import com.digalco.erp.customer.domain.valueobjects.TransportType;
import com.digalco.erp.shared.domain.exception.InvalidNameException;
import com.digalco.erp.shared.result.Result;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Unit tests for {@link SyncCustomerUseCaseImpl}.
 * <p>
 * Scenarios per the customer spec §"Use case validates, maps and persists":
 * <ul>
 *   <li>Happy path: structurally valid DTO + repo returns {@code Ok}.</li>
 *   <li>{@code paymentDays.size() > 2} → {@code ValidationError}, repo
 *       is NEVER called (guard fires first).</li>
 *   <li>Any {@code DomainException} (e.g. {@code InvalidVatNumberException},
 *       {@code InvalidNameException}) thrown by VO construction → caught
 *       and translated to {@code ValidationError} with the exception
 *       message. Repo is NEVER called.</li>
 *   <li>Repo error → propagated unchanged.</li>
 * </ul>
 */
@DisplayName("SyncCustomerUseCaseImpl")
class SyncCustomerUseCaseImplTest {

    private ExternalCustomerRepository repository;
    private SyncCustomerUseCaseImpl useCase;

    @BeforeEach
    void setUp() {
        repository = mock(ExternalCustomerRepository.class);
        useCase = new SyncCustomerUseCaseImpl(repository);
    }

    // --- DTO fixtures ------------------------------------------------------

    private static CustomerDto validDto() {
        // Realistic, structurally valid DTO that CustomerMapper.toDomain accepts.
        return new CustomerDto(
                new CustomerIdentificationDto(
                        1, "ES", ResidenceType.SPAIN, "12345678E",
                        IdentificationType.NIF_CIF_NIE, PersonType.LEGAL,
                        "R1", new BigDecimal("15.00"),
                        "Acme S.L.", "Acme"),
                new com.digalco.erp.customer.application.dto.CustomerCommercialDto(
                        BillingType.MONTHLY, "Recibo 30 días", List.of(15, 30),
                        new BigDecimal("1500.00"), "Cliente Final",
                        "Zoca", TransportType.PAID, "Servicio Normal"),
                new com.digalco.erp.customer.application.dto.CustomerAddressDto(
                        "CL", "Río", "6", null, null,
                        "A Coruña", "15010", "ES"),
                new com.digalco.erp.customer.application.dto.CustomerContactDto(
                        "981123456", "u" + "@" + "example.com",
                        "Juan", "Pérez"),
                null, null);
    }

    private static CustomerDto dtoWithTooManyPaymentDays() {
        return new CustomerDto(
                validDto().identification(),
                new com.digalco.erp.customer.application.dto.CustomerCommercialDto(
                        BillingType.MONTHLY, "Recibo 30 días", List.of(10, 20, 30),
                        new BigDecimal("1500.00"), "Cliente Final",
                        "Zoca", TransportType.PAID, "Servicio Normal"),
                validDto().billingAddress(),
                validDto().contact(),
                null, null);
    }

    private static CustomerDto dtoWithBadVat() {
        return new CustomerDto(
                new CustomerIdentificationDto(
                        1, "ES", ResidenceType.SPAIN, "123", // malformed VAT
                        IdentificationType.NIF_CIF_NIE, PersonType.LEGAL,
                        null, null,
                        "Acme S.L.", "Acme"),
                validDto().commercial(),
                validDto().billingAddress(),
                validDto().contact(),
                null, null);
    }

    private static CustomerDto dtoWithBlankLegalName() {
        return new CustomerDto(
                new CustomerIdentificationDto(
                        1, "ES", ResidenceType.SPAIN, "12345678E",
                        IdentificationType.NIF_CIF_NIE, PersonType.LEGAL,
                        null, null,
                        "", // blank → InvalidNameException
                        "Acme"),
                validDto().commercial(),
                validDto().billingAddress(),
                validDto().contact(),
                null, null);
    }

    // --- Scenarios ---------------------------------------------------------

    @Nested
    @DisplayName("happy path")
    class HappyPath {

        @Test
        @DisplayName("structurally valid DTO + repo returns Ok → Ok(dto)")
        void okPath_propagatesRepoResult() {
            CustomerDto dto = validDto();
            Result<CustomerDto, ErrorSincronizacion> repoResult =
                    new Result.Ok<>(dto);
            when(repository.save(any(Customer.class))).thenReturn(repoResult);

            Result<CustomerDto, ErrorSincronizacion> result = useCase.execute(dto);

            assertThat(result).isInstanceOf(Result.Ok.class);
            assertThat(((Result.Ok<CustomerDto, ErrorSincronizacion>) result).value())
                    .isEqualTo(dto);
            verify(repository).save(any(Customer.class));
        }
    }

    @Nested
    @DisplayName("paymentDays guard")
    class PaymentDaysGuard {

        @Test
        @DisplayName("paymentDays.size() > 2 → ValidationError; repo never called")
        void tooManyDays_rejected() {
            CustomerDto dto = dtoWithTooManyPaymentDays();
            Result<CustomerDto, ErrorSincronizacion> result = useCase.execute(dto);

            assertThat(result).isInstanceOf(Result.Error.class);
            assertThat(((Result.Error<CustomerDto, ErrorSincronizacion>) result).cause())
                    .isInstanceOf(ErrorSincronizacion.ValidationError.class);
            assertThat(((ErrorSincronizacion.ValidationError)
                    ((Result.Error<CustomerDto, ErrorSincronizacion>) result).cause()).message())
                    .contains("paymentDays");
            verify(repository, never()).save(any(Customer.class));
        }
    }

    @Nested
    @DisplayName("DomainException handling")
    class DomainExceptionHandling {

        @Test
        @DisplayName("InvalidVatNumberException → ValidationError; repo never called")
        void invalidVatNumber_becomesValidationError() {
            CustomerDto dto = dtoWithBadVat();
            Result<CustomerDto, ErrorSincronizacion> result = useCase.execute(dto);

            assertThat(result).isInstanceOf(Result.Error.class);
            var cause = ((Result.Error<CustomerDto, ErrorSincronizacion>) result).cause();
            assertThat(cause).isInstanceOf(ErrorSincronizacion.ValidationError.class);
            assertThat(((ErrorSincronizacion.ValidationError) cause).message())
                    .contains("VAT");
            verify(repository, never()).save(any(Customer.class));
        }

        @Test
        @DisplayName("InvalidNameException → ValidationError; repo never called")
        void invalidName_becomesValidationError() {
            CustomerDto dto = dtoWithBlankLegalName();
            Result<CustomerDto, ErrorSincronizacion> result = useCase.execute(dto);

            assertThat(result).isInstanceOf(Result.Error.class);
            var cause = ((Result.Error<CustomerDto, ErrorSincronizacion>) result).cause();
            assertThat(cause).isInstanceOf(ErrorSincronizacion.ValidationError.class);
            // Verify the captured exception was InvalidNameException by re-creating the same exception.
            String msg = ((ErrorSincronizacion.ValidationError) cause).message();
            assertThat(new InvalidNameException("legalName").getMessage()).isEqualTo(msg);
            // Also confirm we don't leak an InvalidVatNumberException.
            assertThat(msg).doesNotContain("VAT");
            verify(repository, never()).save(any(Customer.class));
        }
    }

    @Nested
    @DisplayName("repository error propagation")
    class RepoErrorPropagation {

        @Test
        @DisplayName("repo returns Error(NotFound) → propagated unchanged")
        void notFound_propagated() {
            CustomerDto dto = validDto();
            Result<CustomerDto, ErrorSincronizacion> repoResult =
                    new Result.Error<>(new ErrorSincronizacion.NotFound());
            when(repository.save(any(Customer.class))).thenReturn(repoResult);

            Result<CustomerDto, ErrorSincronizacion> result = useCase.execute(dto);

            assertThat(result).isInstanceOf(Result.Error.class);
            assertThat(((Result.Error<CustomerDto, ErrorSincronizacion>) result).cause())
                    .isInstanceOf(ErrorSincronizacion.NotFound.class);
        }

        @Test
        @DisplayName("repo returns Error(TechnicalError) → propagated unchanged")
        void technicalError_propagated() {
            CustomerDto dto = validDto();
            Result<CustomerDto, ErrorSincronizacion> repoResult =
                    new Result.Error<>(new ErrorSincronizacion.TechnicalError("ERP down"));
            when(repository.save(any(Customer.class))).thenReturn(repoResult);

            Result<CustomerDto, ErrorSincronizacion> result = useCase.execute(dto);

            assertThat(result).isInstanceOf(Result.Error.class);
            var cause = ((Result.Error<CustomerDto, ErrorSincronizacion>) result).cause();
            assertThat(cause).isInstanceOf(ErrorSincronizacion.TechnicalError.class);
            assertThat(((ErrorSincronizacion.TechnicalError) cause).message())
                    .isEqualTo("ERP down");
        }
    }
}