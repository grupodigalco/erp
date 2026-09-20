package com.digalco.erp.customer.application.usecase;

import com.digalco.erp.customer.application.dto.CustomerDto;
import com.digalco.erp.customer.application.dto.CustomerIdentificationDto;
import com.digalco.erp.customer.application.ports.ExternalCustomerRepository;
import com.digalco.erp.customer.domain.entities.Customer;
import com.digalco.erp.shared.domain.valueobjects.BillingType;
import com.digalco.erp.shared.domain.valueobjects.IdentificationType;
import com.digalco.erp.shared.domain.valueobjects.PersonType;
import com.digalco.erp.shared.domain.valueobjects.ResidenceType;
import com.digalco.erp.shared.domain.valueobjects.TransportType;
import com.digalco.erp.shared.application.usecase.LocatePostalCodeUseCase;
import com.digalco.erp.shared.application.usecase.PostalCodeError;
import com.digalco.erp.shared.domain.exception.InvalidNameException;
import com.digalco.erp.shared.infrastructure.projection.PostalCodeProjection;
import com.digalco.erp.shared.result.Result;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataAccessResourceFailureException;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Unit tests for {@link SyncCustomerUseCaseImpl}.
 * <p>
 * Scenarios per the customer spec §"Use case validates, maps and persists"
 * plus the new ADR-006 §2 #5 postal-lookup step:
 * <ul>
 *   <li>Happy path: structurally valid DTO + locate returns Ok + repo returns
 *       {@code Ok}.</li>
 *   <li>{@code paymentDays.size() > 2} → {@code ValidationError}, repo
 *       is NEVER called (guard fires first).</li>
 *   <li>Any {@code DomainException} (e.g. {@code InvalidNameException})
 *       thrown by VO construction → caught and translated to
 *       {@code ValidationError} with the exception message. Repo is NEVER
 *       called.</li>
 *   <li>Repo error → propagated unchanged.</li>
 *   <li>Mandatory postal-code lookup (NEW per ADR-006):
 *       {@code Ok} → continue; {@code NotFound} → 422 ValidationError;
 *       {@code Validation} → verbatim 422; framework exception → propagate.</li>
 * </ul>
 */
@DisplayName("SyncCustomerUseCaseImpl")
class SyncCustomerUseCaseImplTest {

    private ExternalCustomerRepository repository;
    private LocatePostalCodeUseCase locatePostalCodeUseCase;
    private SyncCustomerUseCaseImpl useCase;

    @BeforeEach
    void setUp() {
        repository = mock(ExternalCustomerRepository.class);
        locatePostalCodeUseCase = mock(LocatePostalCodeUseCase.class);
        useCase = new SyncCustomerUseCaseImpl(repository, locatePostalCodeUseCase);
    }

    // --- DTO fixtures ------------------------------------------------------

    private static CustomerDto validDto() {
        // Realistic, structurally valid DTO that CustomerMapper.toDomain accepts.
        return new CustomerDto(
                new CustomerIdentificationDto(
                        1, "ES", ResidenceType.SPAIN, "12345678E",
                        IdentificationType.NIF_CIF_NIE, PersonType.LEGAL,
                        "R1", new BigDecimal("15.00"),
                        "Acme S.L.", "Acme", "Empresa"),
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
                null, null, true);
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
                null, null, true);
    }

    private static CustomerDto dtoWithMalformedVat() {
        // Post-ADR-006: VatNumber is a carrier; "123" does NOT throw.
        return new CustomerDto(
                new CustomerIdentificationDto(
                        1, "ES", ResidenceType.SPAIN, "123", // malformed but carrier-accepted
                        IdentificationType.NIF_CIF_NIE, PersonType.LEGAL,
                        null, null,
                        "Acme S.L.", "Acme", "Empresa"),
                validDto().commercial(),
                validDto().billingAddress(),
                validDto().contact(),
                null, null, true);
    }

    private static CustomerDto dtoWithBlankLegalName() {
        return new CustomerDto(
                new CustomerIdentificationDto(
                        1, "ES", ResidenceType.SPAIN, "12345678E",
                        IdentificationType.NIF_CIF_NIE, PersonType.LEGAL,
                        null, null,
                        "", // blank → InvalidNameException
                        "Acme", "Empresa"),
                validDto().commercial(),
                validDto().billingAddress(),
                validDto().contact(),
                null, null, true);
    }

    private static PostalCodeProjection anyProjection() {
        return new PostalCodeProjection("15165", "A Coruña", "A Coruña", "España", "ES");
    }

    // --- Scenarios ---------------------------------------------------------

    @Nested
    @DisplayName("happy path")
    class HappyPath {

        @Test
        @DisplayName("structurally valid DTO + locate Ok + repo Ok → Ok(dto)")
        void okPath_propagatesRepoResult() {
            CustomerDto dto = validDto();
            Result<PostalCodeProjection, PostalCodeError> locateResult =
                    new Result.Ok<>(anyProjection());
            when(locatePostalCodeUseCase.locate(any(), any())).thenReturn(locateResult);
            Result<CustomerDto, ErrorSincronizacion> repoResult =
                    new Result.Ok<>(dto);
            when(repository.save(any(Customer.class))).thenReturn(repoResult);

            Result<CustomerDto, ErrorSincronizacion> result = useCase.execute(dto);

            assertThat(result).isInstanceOf(Result.Ok.class);
            assertThat(((Result.Ok<CustomerDto, ErrorSincronizacion>) result).value())
                    .isEqualTo(dto);
            verify(locatePostalCodeUseCase).locate(any(), any());
            verify(repository).save(any(Customer.class));
        }
    }

    @Nested
    @DisplayName("paymentDays guard")
    class PaymentDaysGuard {

        @Test
        @DisplayName("paymentDays.size() > 2 → ValidationError; repo and locate never called")
        void tooManyDays_rejected() {
            CustomerDto dto = dtoWithTooManyPaymentDays();
            Result<CustomerDto, ErrorSincronizacion> result = useCase.execute(dto);

            assertThat(result).isInstanceOf(Result.Error.class);
            assertThat(((Result.Error<CustomerDto, ErrorSincronizacion>) result).cause())
                    .isInstanceOf(ErrorSincronizacion.ValidationError.class);
            assertThat(((ErrorSincronizacion.ValidationError)
                    ((Result.Error<CustomerDto, ErrorSincronizacion>) result).cause()).message())
                    .contains("paymentDays");
            verify(locatePostalCodeUseCase, never()).locate(any(), any());
            verify(repository, never()).save(any(Customer.class));
        }
    }

    @Nested
    @DisplayName("DomainException handling")
    class DomainExceptionHandling {

        @Test
        @DisplayName("malformed VAT does NOT throw at the bridge boundary (carrier contract — ADR-006 §3.2)")
        void validVatNumber_carriedSilently() {
            // Pre-ADR-006 this test asserted VatNumber.of(CountryCode.ES, "123") threw and the
            // use case caught it as ValidationError. Post-ADR-006 the carrier accepts malformed
            // values silently; the sync reaches the postal-lookup step and proceeds normally.
            CustomerDto dto = dtoWithMalformedVat();
            when(locatePostalCodeUseCase.locate(any(), any()))
                    .thenReturn(new Result.Ok<>(anyProjection()));
            when(repository.save(any(Customer.class)))
                    .thenAnswer(inv -> new Result.Ok<>(dto));

            Result<CustomerDto, ErrorSincronizacion> result = useCase.execute(dto);

            assertThat(result).isInstanceOf(Result.Ok.class);
            verify(locatePostalCodeUseCase).locate(any(), any());
            verify(repository).save(any(Customer.class));
        }

        @Test
        @DisplayName("InvalidNameException → ValidationError; repo and locate never called")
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
            verify(locatePostalCodeUseCase, never()).locate(any(), any());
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
            when(locatePostalCodeUseCase.locate(any(), any()))
                    .thenReturn(new Result.Ok<>(anyProjection()));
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
            when(locatePostalCodeUseCase.locate(any(), any()))
                    .thenReturn(new Result.Ok<>(anyProjection()));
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

    @Nested
    @DisplayName("postal-code lookup (ADR-006 §2 #5)")
    class PostalLookup {

        @Test
        @DisplayName("locate Ok → use case proceeds to persist (projection discarded)")
        void locate_ok_proceedsToPersist() {
            CustomerDto dto = validDto();
            when(locatePostalCodeUseCase.locate(any(), any()))
                    .thenReturn(new Result.Ok<>(anyProjection()));
            when(repository.save(any(Customer.class)))
                    .thenAnswer(inv -> new Result.Ok<>(dto));

            Result<CustomerDto, ErrorSincronizacion> result = useCase.execute(dto);

            assertThat(result).isInstanceOf(Result.Ok.class);
            verify(locatePostalCodeUseCase).locate(any(), any());
            verify(repository).save(any(Customer.class));
        }

        @Test
        @DisplayName("locate NotFound → ValidationError(\"ERP Externo no tiene códigos postales para el país '<X>'\"); repo never called")
        void locate_notFound_returnsValidationError() {
            CustomerDto dto = validDto();
            when(locatePostalCodeUseCase.locate(any(), any()))
                    .thenReturn(new Result.Error<>(new PostalCodeError.NotFound()));

            Result<CustomerDto, ErrorSincronizacion> result = useCase.execute(dto);

            assertThat(result).isInstanceOf(Result.Error.class);
            var cause = ((Result.Error<CustomerDto, ErrorSincronizacion>) result).cause();
            assertThat(cause).isInstanceOf(ErrorSincronizacion.ValidationError.class);
            String message = ((ErrorSincronizacion.ValidationError) cause).message();
            assertThat(message)
                    .startsWith("ERP Externo no tiene códigos postales para el país")
                    .contains("'ES'");
            verify(repository, never()).save(any(Customer.class));
        }

        @Test
        @DisplayName("locate Validation → ValidationError carries the inner message verbatim; repo never called")
        void locate_validation_returnsValidationError() {
            CustomerDto dto = validDto();
            when(locatePostalCodeUseCase.locate(any(), any()))
                    .thenReturn(new Result.Error<>(
                            new PostalCodeError.Validation("código postal no puede ser vacío")));

            Result<CustomerDto, ErrorSincronizacion> result = useCase.execute(dto);

            assertThat(result).isInstanceOf(Result.Error.class);
            var cause = ((Result.Error<CustomerDto, ErrorSincronizacion>) result).cause();
            assertThat(cause).isInstanceOf(ErrorSincronizacion.ValidationError.class);
            assertThat(((ErrorSincronizacion.ValidationError) cause).message())
                    .isEqualTo("código postal no puede ser vacío");
            verify(repository, never()).save(any(Customer.class));
        }

        @Test
        @DisplayName("locate framework exception → use case does NOT catch it (propagates to Spring)")
        void locate_frameworkException_propagates() {
            CustomerDto dto = validDto();
            when(locatePostalCodeUseCase.locate(any(), any()))
                    .thenThrow(new DataAccessResourceFailureException("connection refused"));

            assertThatThrownBy(() -> useCase.execute(dto))
                    .isInstanceOf(DataAccessResourceFailureException.class);
            verify(repository, never()).save(any(Customer.class));
        }
    }
}