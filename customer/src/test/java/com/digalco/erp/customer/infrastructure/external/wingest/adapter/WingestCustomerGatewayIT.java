package com.digalco.erp.customer.infrastructure.external.wingest.adapter;

import com.digalco.erp.customer.application.dto.CustomerDto;
import com.digalco.erp.customer.application.ports.ErpCustomerGateway;
import com.digalco.erp.customer.application.usecase.ErrorSincronizacion;
import com.digalco.erp.customer.domain.entities.Customer;
import com.digalco.erp.customer.infrastructure.external.wingest.entity.CustomerEntity;
import com.digalco.erp.customer.infrastructure.external.wingest.entity.CustomerEntityMother;
import com.digalco.erp.customer.infrastructure.external.wingest.testutil.CustomerMother;
import com.digalco.erp.shared.application.ports.ErpPostalCodeGateway;
import com.digalco.erp.shared.application.usecase.LocatePaymentMethodUseCase;
import com.digalco.erp.shared.application.usecase.LocatePostalCodeUseCase;
import com.digalco.erp.shared.application.usecase.PaymentMethodError;
import com.digalco.erp.shared.application.usecase.PostalCodeError;
import com.digalco.erp.shared.domain.valueobjects.Code;
import com.digalco.erp.shared.domain.valueobjects.Country;
import com.digalco.erp.shared.infrastructure.external.projection.PaymentMethodProjection;
import com.digalco.erp.shared.infrastructure.config.SharedConfiguration;
import com.digalco.erp.shared.infrastructure.external.wingest.paymentmethods.entity.PaymentMethodsEntity;
import com.digalco.erp.shared.infrastructure.external.wingest.paymentmethods.repository.PaymentMethodsJpaRepository;
import com.digalco.erp.shared.infrastructure.external.wingest.paymentmethods.repository.WingestPaymentMethodGateway;
import com.digalco.erp.shared.infrastructure.external.wingest.postalcodes.entity.PostalCodesEntity;
import com.digalco.erp.shared.infrastructure.external.wingest.postalcodes.repository.PostalCodesJpaRepository;
import com.digalco.erp.shared.infrastructure.external.wingest.postalcodes.repository.WingestPostalCodeGateway;
import com.digalco.erp.customer.infrastructure.external.wingest.repository.WingestCustomerJpaRepository;
import com.digalco.erp.shared.result.Result;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.boot.persistence.autoconfigure.EntityScan;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ActiveProfiles("test")
@EntityScan(basePackages = {
        "com.digalco.erp.customer.infrastructure.external.wingest.entity",
        "com.digalco.erp.shared.infrastructure.external.wingest.postalcodes.entity",
        "com.digalco.erp.shared.infrastructure.external.wingest.paymentmethods.entity"
})
@Import({
        SharedConfiguration.class,
        WingestPostalCodeGateway.class,
        WingestPaymentMethodGateway.class
})
@EnableJpaRepositories(basePackages = {
        "com.digalco.erp.customer.infrastructure.external.wingest.repository",
        "com.digalco.erp.shared.infrastructure.external.wingest.postalcodes.repository",
        "com.digalco.erp.shared.infrastructure.external.wingest.paymentmethods.repository"
})
@DisplayName("WingestCustomerGateway (port impl)")
class WingestCustomerGatewayIT {

    @SpringBootConfiguration
    @EnableAutoConfiguration
    static class TestConfig {
        
        @Bean
        WingestCustomerGateway wingestCustomerGateway(
                LocatePostalCodeUseCase locatePostalCodeUseCase,
                LocatePaymentMethodUseCase locatePaymentMethodUseCase,
                ErpPostalCodeGateway erpPostalCodeGateway,
                WingestCustomerJpaRepository jpaRepository) {
            return new WingestCustomerGateway(locatePostalCodeUseCase, locatePaymentMethodUseCase,
                    erpPostalCodeGateway, jpaRepository);
        }
    }

    @Autowired
    private ErpCustomerGateway gateway;

    @Autowired
    private TestEntityManager em;

    @BeforeEach
    void seedReferenceTables() {
        // Seed poblacio — one ES row (15010, A Coruña) for happy-path lookups.
        // The shared module's PostalCodesEntityMother lives in shared/src/test
        // (not visible across modules without a test-jar) so we inline the
        // entity construction here — five columns only.
        PostalCodesEntity postalRow = new PostalCodesEntity();
        postalRow.setCodpos("15010");
        postalRow.setCodpais("ES");
        postalRow.setPob("A Coruña");
        postalRow.setProv("A Coruña");
        postalRow.setCountry("España");
        em.persistAndFlush(postalRow);

        // Seed forpag — one payment-method row keyed "Recibo 30 días".
        // Same rationale as above: inlined instead of cross-module Mother.
        PaymentMethodsEntity paymentRow = new PaymentMethodsEntity();
        paymentRow.setForpag("00");
        paymentRow.setDes("Recibo 30 días");
        paymentRow.setRecimp(false);
        em.persistAndFlush(paymentRow);

        em.clear();
    }

    // =========================================================================
    // Persistence scenarios (1–4). Scenarios 1–3 are RED with the current
    // stub; scenario 4 is a regression pin.
    // =========================================================================

    @Nested
    @DisplayName("persistence (insert / update / findByCode)")
    class Persistence {

        @Test
        @DisplayName("save inserts a new customer → Ok(dto) and exactly 1 row in DB")
        void saveInsertsNewCustomer() {
            Customer input = CustomerMother.aValidCustomer()
                    .withCode(1234567)
                    .withLegalName("ACME S.L.")
                    .build();

            Result<CustomerDto, ErrorSincronizacion> result = gateway.save(input);

            assertThat(result).isInstanceOf(Result.Ok.class);
            assertThat(countCustomerRows()).isEqualTo(1L);
            CustomerEntity found = em.find(CustomerEntity.class, 1234567);
            assertThat(found).isNotNull();
            assertThat(found.getIdentification().getNom()).isEqualTo("ACME S.L.");
        }

        @Test
        @DisplayName("save updates an existing customer (same code) → Ok(dto), still exactly 1 row, content updated")
        void saveUpdatesExistingCustomer() {
            // Pre-seed: one row with the original legal name.
            em.persistAndFlush(CustomerEntityMother.aValidCustomer()
                    .withCodcli(1234567)
                    .withNom("ORIGINAL NOM")
                    .withCif("B00000000")
                    .build());
            em.clear();

            Customer input = CustomerMother.aValidCustomer()
                    .withCode(1234567)
                    .withLegalName("UPDATED NOM")
                    .build();

            Result<CustomerDto, ErrorSincronizacion> result = gateway.save(input);

            assertThat(result).isInstanceOf(Result.Ok.class);
            // The key assertion: still exactly ONE row — no INSERT of a duplicate.
            assertThat(countCustomerRows()).isEqualTo(1L);
            CustomerEntity found = em.find(CustomerEntity.class, 1234567);
            assertThat(found).isNotNull();
            // And the content actually changed (UPDATE, not just no-op).
            assertThat(found.getIdentification().getNom()).isEqualTo("UPDATED NOM");
        }

        @Test
        @DisplayName("findByCode returns Optional.of(Customer) when the row exists")
        void findByCodeReturnsCustomerWhenExists() {
            em.persistAndFlush(CustomerEntityMother.aValidCustomer()
                    .withCodcli(1234567)
                    .withNom("EXISTING NOM")
                    .withCif("B12345678")
                    .build());
            em.clear();

            Optional<Customer> result = gateway.findByCode(Code.create(1234567));

            assertThat(result).isPresent();
            assertThat(result.get().identification().code().value()).isEqualTo(1234567);
            assertThat(result.get().identification().legalName().value()).isEqualTo("EXISTING NOM");
        }

        @Test
        @DisplayName("findByCode returns Optional.empty() when the row does not exist")
        void findByCodeReturnsEmptyWhenNotExists() {
            Optional<Customer> result = gateway.findByCode(Code.create(9999999));

            assertThat(result).isEmpty();
        }
    }

    // =========================================================================
    // Error-handling scenarios (5–9). All GREEN today — regression net that
    // pins every error translation the adapter implements before reaching
    // the (currently absent) persistence call.
    // =========================================================================

    @Nested
    @DisplayName("error handling")
    class ErrorHandling {

        @Test
        @DisplayName("save rejects >2 payment days with ValidationError 'Wingest sólo soporta hasta 2...'")
        void rejectsMoreThanTwoPaymentDays() {
            Customer input = CustomerMother.aValidCustomer()
                    .withPaymentDays(java.util.List.of(5, 15, 30))
                    .build();

            Result<CustomerDto, ErrorSincronizacion> result = gateway.save(input);

            assertThat(result).isInstanceOf(Result.Error.class);
            ErrorSincronizacion cause =
                    ((Result.Error<CustomerDto, ErrorSincronizacion>) result).cause();
            assertThat(cause).isInstanceOf(ErrorSincronizacion.ValidationError.class);
            assertThat(((ErrorSincronizacion.ValidationError) cause).message())
                    .contains("Wingest sólo soporta hasta 2")
                    .contains("cliente tiene 3");
            // No INSERT — the size cap short-circuits before the lookup pipeline.
            assertThat(countCustomerRows()).isEqualTo(0L);
        }

        @Test
        @DisplayName("save rejects unknown payment-method name with ValidationError carrying the name")
        void rejectsUnknownPaymentMethod() {
            Customer input = CustomerMother.aValidCustomer()
                    .withPaymentMethodName("METODO INEXISTENTE")
                    .build();

            Result<CustomerDto, ErrorSincronizacion> result = gateway.save(input);

            assertThat(result).isInstanceOf(Result.Error.class);
            ErrorSincronizacion cause =
                    ((Result.Error<CustomerDto, ErrorSincronizacion>) result).cause();
            assertThat(cause).isInstanceOf(ErrorSincronizacion.ValidationError.class);
            assertThat(((ErrorSincronizacion.ValidationError) cause).message())
                    .contains("ERP Externo no tiene forma de pago 'METODO INEXISTENTE'");
            assertThat(countCustomerRows()).isEqualTo(0L);
        }

        @Test
        @DisplayName("save rejects unknown postal code with ValidationError carrying the country code")
        void rejectsUnknownPostalCode() {
            // Country "FR" has no rows in the seeded poblacio — every step of the
            // LocatePostalCodeUseCase cascade misses, so the use case returns
            // PostalCodeError.NotFound, which the adapter maps to ValidationError.
            Customer input = CustomerMother.aValidCustomer()
                    .withBillingCountryCode("FR")
                    .withPostalCode("99999")
                    .build();

            Result<CustomerDto, ErrorSincronizacion> result = gateway.save(input);

            assertThat(result).isInstanceOf(Result.Error.class);
            ErrorSincronizacion cause =
                    ((Result.Error<CustomerDto, ErrorSincronizacion>) result).cause();
            assertThat(cause).isInstanceOf(ErrorSincronizacion.ValidationError.class);
            assertThat(((ErrorSincronizacion.ValidationError) cause).message())
                    .contains("ERP Externo no tiene códigos postales para el país 'FR'");
            assertThat(countCustomerRows()).isEqualTo(0L);
        }

        @Test
        @DisplayName("save rejects blank payment-method name with ValidationError from use-case guard")
        void rejectsBlankPaymentMethodName() {
            Customer input = CustomerMother.aValidCustomer().buildWithBlankPaymentMethodName();

            Result<CustomerDto, ErrorSincronizacion> result = gateway.save(input);

            assertThat(result).isInstanceOf(Result.Error.class);
            ErrorSincronizacion cause =
                    ((Result.Error<CustomerDto, ErrorSincronizacion>) result).cause();
            assertThat(cause).isInstanceOf(ErrorSincronizacion.ValidationError.class);
            // LocatePaymentMethodUseCase guard (REQ-PML-10) — never touches the port.
            assertThat(((ErrorSincronizacion.ValidationError) cause).message())
                    .contains("paymentMethod name is required");
            assertThat(countCustomerRows()).isEqualTo(0L);
        }

        @Test
        @DisplayName("save rejects null postal code with ValidationError from use-case guard")
        void rejectsNullPostalCode() {
            Customer input = CustomerMother.aValidCustomer().buildWithNullPostalCode();

            Result<CustomerDto, ErrorSincronizacion> result = gateway.save(input);

            assertThat(result).isInstanceOf(Result.Error.class);
            ErrorSincronizacion cause =
                    ((Result.Error<CustomerDto, ErrorSincronizacion>) result).cause();
            assertThat(cause).isInstanceOf(ErrorSincronizacion.ValidationError.class);
            // LocatePostalCodeUseCase guard — defensive null-check at the use-case boundary.
            assertThat(((ErrorSincronizacion.ValidationError) cause).message())
                    .contains("postalCode es obligatorio");
            assertThat(countCustomerRows()).isEqualTo(0L);
        }
    }

    // =========================================================================
    // Cif length validation (DDL varchar(20) on CustomerEntityIdentification.cif)
    //
    // The check lives in the adapter (NOT the mapper): the domain carries the
    // VAT verbatim (ADR-006) and Wingest is the destination gatekeeper for
    // the 20-char cap. resolveCif + CIF_MAX live in CustomerEntityMapper; the
    // adapter consults them before any lookup or persist so a too-long cif
    // short-circuits with a 422 and never reaches the JPA flush.
    // =========================================================================

    @Nested
    @DisplayName("Cif length (varchar(20) en Wingest)")
    class CifLength {

        @Test
        @DisplayName("vat ES de 21 chars → ValidationError didáctico + 0 INSERT")
        void rejects21CharEsCif() {
            String vat = "X".repeat(21);
            Customer input = CustomerMother.aValidCustomer()
                    .withVatNumber(vat)
                    .build();

            Result<CustomerDto, ErrorSincronizacion> result = gateway.save(input);

            assertThat(result).isInstanceOf(Result.Error.class);
            ErrorSincronizacion cause =
                    ((Result.Error<CustomerDto, ErrorSincronizacion>) result).cause();
            assertThat(cause).isInstanceOf(ErrorSincronizacion.ValidationError.class);
            assertThat(((ErrorSincronizacion.ValidationError) cause).message())
                    .contains("20 caracteres")
                    .contains("tiene 21")
                    .contains("No se puede truncar");
            // La guarda corta ANTES del save → 0 filas.
            assertThat(countCustomerRows()).isEqualTo(0L);
        }

        @Test
        @DisplayName("vat PT de 19 chars → cif compuesto de 21 chars también excede el cap")
        void rejects21CharComposedCif() {
            String vat = "Y".repeat(19);
            Customer input = CustomerMother.aValidCustomer()
                    .withFiscalCountryCode("PT")
                    .withVatNumber(vat)
                    .build();

            Result<CustomerDto, ErrorSincronizacion> result = gateway.save(input);

            assertThat(result).isInstanceOf(Result.Error.class);
            ErrorSincronizacion cause =
                    ((Result.Error<CustomerDto, ErrorSincronizacion>) result).cause();
            assertThat(cause).isInstanceOf(ErrorSincronizacion.ValidationError.class);
            assertThat(((ErrorSincronizacion.ValidationError) cause).message())
                    .contains("tiene 21");
            assertThat(countCustomerRows()).isEqualTo(0L);
        }

        @Test
        @DisplayName("vat ES de exactamente 20 chars → cif = 20 chars = cap, NO excede (regression pin)")
        void accepts20CharEsCif() {
            String vat = "Z".repeat(20);
            Customer input = CustomerMother.aValidCustomer()
                    .withVatNumber(vat)
                    .build();

            Result<CustomerDto, ErrorSincronizacion> result = gateway.save(input);

            assertThat(result).isInstanceOf(Result.Ok.class);
            assertThat(countCustomerRows()).isEqualTo(1L);
        }

        @Test
        @DisplayName("el mensaje del ValidationError NO contiene el cif crudo (PII / verifactu)")
        void errorMessageDoesNotEchoRawVat() {
            String vat = "ABCD" + "X".repeat(17);  // 21 chars en total
            Customer input = CustomerMother.aValidCustomer()
                    .withVatNumber(vat)
                    .build();

            Result<CustomerDto, ErrorSincronizacion> result = gateway.save(input);

            ErrorSincronizacion cause =
                    ((Result.Error<CustomerDto, ErrorSincronizacion>) result).cause();
            assertThat(cause).isInstanceOf(ErrorSincronizacion.ValidationError.class);
            assertThat(((ErrorSincronizacion.ValidationError) cause).message())
                    .doesNotContain(vat)
                    .doesNotContain("ABCD");
        }
    }

    // =========================================================================
    // Lookup error translation (H4 — the four uncovered switch branches).
    //
    // The production use-case implementations (LocatePaymentMethodUseCaseImpl,
    // LocatePostalCodeUseCaseImpl) never emit PaymentMethodError.Technical /
    // PostalCodeError.Technical — framework failures propagate as unchecked
    // exceptions instead. They emit PaymentMethodError.Validation /
    // PostalCodeError.Validation only via the defensive null/blank guard.
    // The remaining switch branches in WingestCustomerGateway.save() (4 of 6)
    // are therefore dead code in production today but kept for sealed-type
    // exhaustiveness and for future ports that opt back into Result-wrapped
    // semantics (mirrors ADR-005 / T-C9).
    //
    // To exercise those branches we replace the Locate*UseCase beans with
    // Mockito stubs in this nested class only. @MockitoBean is applied at the
    // @Nested level so a separate Spring context is created for this class —
    // the outer tests keep using the real use-case implementations seeded
    // against the H2 reference tables.
    // =========================================================================

    @Nested
    @DisplayName("lookup error translation (H4 — branches 4/6 covered)")
    class LookupErrorTranslation {

        @MockitoBean
        private LocatePaymentMethodUseCase locatePaymentMethodUseCase;

        @MockitoBean
        private LocatePostalCodeUseCase locatePostalCodeUseCase;

        @Test
        @DisplayName("payment-method Technical → ErrorSincronizacion.TechnicalError (verbatim)")
        void paymentMethod_lookupTechnical_returnsTechnicalError() {
            // The production use case never emits Technical, so stub it directly.
            when(locatePaymentMethodUseCase.locate(anyString()))
                    .thenReturn(new Result.Error<>(
                            new PaymentMethodError.Technical("JDBC pool exhausted")));

            Customer input = CustomerMother.aValidCustomer().build();

            Result<CustomerDto, ErrorSincronizacion> result = gateway.save(input);

            assertThat(result).isInstanceOf(Result.Error.class);
            ErrorSincronizacion cause =
                    ((Result.Error<CustomerDto, ErrorSincronizacion>) result).cause();
            assertThat(cause).isInstanceOf(ErrorSincronizacion.TechnicalError.class);
            // The adapter must propagate the message VERBATIM — Technical bubbles
            // up unchanged so the HTTP layer can surface it to ops/dashboards.
            assertThat(((ErrorSincronizacion.TechnicalError) cause).message())
                    .isEqualTo("JDBC pool exhausted");
            // The lookup error short-circuits BEFORE the JPA flush — no row.
            assertThat(countCustomerRows()).isEqualTo(0L);
        }

        @Test
        @DisplayName("payment-method Validation → ErrorSincronizacion.ValidationError (verbatim)")
        void paymentMethod_lookupValidation_returnsValidationError() {
            // Stub a Validation the defensive guard would NOT produce (the guard
            // emits a fixed "paymentMethod name is required" message; we want to
            // verify the adapter forwards any Validation message verbatim).
            when(locatePaymentMethodUseCase.locate(anyString()))
                    .thenReturn(new Result.Error<>(
                            new PaymentMethodError.Validation("paymentMethod mal formado")));

            Customer input = CustomerMother.aValidCustomer().build();

            Result<CustomerDto, ErrorSincronizacion> result = gateway.save(input);

            assertThat(result).isInstanceOf(Result.Error.class);
            ErrorSincronizacion cause =
                    ((Result.Error<CustomerDto, ErrorSincronizacion>) result).cause();
            assertThat(cause).isInstanceOf(ErrorSincronizacion.ValidationError.class);
            assertThat(((ErrorSincronizacion.ValidationError) cause).message())
                    .isEqualTo("paymentMethod mal formado");
            assertThat(countCustomerRows()).isEqualTo(0L);
        }

        @Test
        @DisplayName("postal-code Validation → ErrorSincronizacion.ValidationError (verbatim)")
        void postalCode_lookupValidation_returnsValidationError() {
            // Payment-method lookup OK so the adapter enters the postal-code branch
            // (CustomerMother.build() sets hasBillingAddress=true by default).
            when(locatePaymentMethodUseCase.locate(anyString()))
                    .thenReturn(new Result.Ok<>(
                            new PaymentMethodProjection("00", "Recibo 30 días", false)));
            when(locatePostalCodeUseCase.locate(any(Country.class), anyString()))
                    .thenReturn(new Result.Error<>(
                            new PostalCodeError.Validation("postalCode con formato inválido")));

            Customer input = CustomerMother.aValidCustomer().build();

            Result<CustomerDto, ErrorSincronizacion> result = gateway.save(input);

            assertThat(result).isInstanceOf(Result.Error.class);
            ErrorSincronizacion cause =
                    ((Result.Error<CustomerDto, ErrorSincronizacion>) result).cause();
            assertThat(cause).isInstanceOf(ErrorSincronizacion.ValidationError.class);
            assertThat(((ErrorSincronizacion.ValidationError) cause).message())
                    .isEqualTo("postalCode con formato inválido");
            assertThat(countCustomerRows()).isEqualTo(0L);
        }

        @Test
        @DisplayName("postal-code Technical → ErrorSincronizacion.TechnicalError (verbatim)")
        void postalCode_lookupTechnical_returnsTechnicalError() {
            when(locatePaymentMethodUseCase.locate(anyString()))
                    .thenReturn(new Result.Ok<>(
                            new PaymentMethodProjection("00", "Recibo 30 días", false)));
            when(locatePostalCodeUseCase.locate(any(Country.class), anyString()))
                    .thenReturn(new Result.Error<>(
                            new PostalCodeError.Technical("JDBC connection timeout")));

            Customer input = CustomerMother.aValidCustomer().build();

            Result<CustomerDto, ErrorSincronizacion> result = gateway.save(input);

            assertThat(result).isInstanceOf(Result.Error.class);
            ErrorSincronizacion cause =
                    ((Result.Error<CustomerDto, ErrorSincronizacion>) result).cause();
            assertThat(cause).isInstanceOf(ErrorSincronizacion.TechnicalError.class);
            assertThat(((ErrorSincronizacion.TechnicalError) cause).message())
                    .isEqualTo("JDBC connection timeout");
            assertThat(countCustomerRows()).isEqualTo(0L);
        }
    }

    // =========================================================================
    // Helpers
    // =========================================================================

    
    private long countCustomerRows() {
        return em.getEntityManager()
                .createQuery("SELECT COUNT(c) FROM CustomerEntity c", Long.class)
                .getSingleResult();
    }
}
