package com.digalco.erp.customer.infrastructure.erp.wingest.mapper;

import com.digalco.erp.customer.domain.entities.Customer;
import com.digalco.erp.customer.domain.valueobjects.Activity;
import com.digalco.erp.shared.application.projection.PaymentMethodProjection;
import com.digalco.erp.shared.application.projection.PostalCodeProjection;
import com.digalco.erp.shared.domain.valueobjects.money.Currency;
import com.digalco.erp.customer.domain.valueobjects.CustomerIdentification;
import com.digalco.erp.shared.domain.valueobjects.tax.VatRegime;
import com.digalco.erp.customer.infrastructure.erp.wingest.entity.CustomerEntity;
import com.digalco.erp.customer.infrastructure.erp.wingest.entity.CustomerEntityMother;
import com.digalco.erp.customer.infrastructure.erp.wingest.testutil.CustomerMother;
import com.digalco.erp.shared.domain.valueobjects.identity.Code;
import com.digalco.erp.shared.domain.valueobjects.geography.Country;
import com.digalco.erp.shared.domain.valueobjects.identity.IdentificationType;
import com.digalco.erp.shared.domain.valueobjects.name.LegalName;
import com.digalco.erp.shared.domain.valueobjects.person.PersonType;
import com.digalco.erp.shared.domain.valueobjects.address.ResidenceType;
import com.digalco.erp.shared.domain.valueobjects.name.TradeName;
import com.digalco.erp.shared.domain.valueobjects.identity.VatNumber;
import com.digalco.erp.shared.domain.valueobjects.tax.WithholdingRate;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

// Smoke coverage of the FACADE wiring of CustomerEntityMapper.
//
// Behaviour-specific coverage (per-column projections, truncation rules,
// null/blank collapse, "absent" sentinels, etc.) lives in the dedicated
// test classes under mapper.identification/, mapper.commercial/,
// mapper.address/, mapper.contact/, mapper.payment/, mapper.others/, and
// the top-level MappingUtils/CustomerAddressFormatter/CustomerObsintSerializer
// tests. This file asserts only that:
//   - the seams (toEntity, toDomain, toEntity*) wire through to their per-column
//     collaborators without throwing and write SOMETHING observable, and
//   - the public APIs the gateway consumes from ColumnResolvers (resolveCif)
//     still delegate correctly; resolveCoddiv is also exercised here because
//     no production caller owns it.
class CustomerEntityMapperTest {

    private static final String FORPAG_CODE = "30";

    @Nested
    @DisplayName("round-trip toEntity → toDomain preserves the FACADE wiring")
    class FacadeFacade {

        @Test
        @DisplayName("default customer → toEntity → toDomain preserves key domain invariants")
        void roundTripPreservesKeyDomainInvariants() {
            Customer original = CustomerMother.aValidCustomer().build();

            CustomerEntity entity = CustomerEntityMapper.toEntity(original, "30", postalProjection());
            Customer domain = CustomerEntityMapper.toDomain(entity, null, postalProjection());

            assertThat(domain.identification().code().value())
                    .as("codcli (identification.code) must round-trip via entity.codcli")
                    .isEqualTo(original.identification().code().value());
            assertThat(domain.identification().legalName().value())
                    .as("legalName must round-trip via identification.nom")
                    .isEqualTo(original.identification().legalName().value());
            assertThat(domain.identification().tradeName().value())
                    .as("tradeName must round-trip via identification.nomcom")
                    .isEqualTo(original.identification().tradeName().value());
            assertThat(domain.commercial().billingType())
                    .as("billingType must round-trip via commercial.tipfac")
                    .isEqualTo(original.commercial().billingType());
            assertThat(domain.contact().contactPersonFirstName().value())
                    .as("percon is one-way concatenated — the whole string lands on firstName on the read path")
                    .isEqualTo("Juan Pérez");
            assertThat(domain.contact().email().value())
                    .as("email must round-trip verbatim")
                    .isEqualTo("user@example.com");
            assertThat(domain.registrationDate().dateTime().value())
                    .as("registrationDate must round-trip via othersFields.fecalt")
                    .isEqualTo(LocalDateTime.of(2024, 1, 15, 9, 30));
            assertThat(domain.notes())
                    .as("null notes on the input collapse to '' on write, then back to null on read")
                    .isNull();
            // BLOQUEAR carries the negated active flag: toEntity writes !active,
            // toDomain reads !isBloquear() — the two negations cancel, so the
            // round-trip must preserve active verbatim.
            assertThat(domain.active())
                    .as("active must round-trip: BLOQUEAR stores !active on write, toDomain applies ! on read")
                    .isEqualTo(original.active());
        }
    }

    @Nested
    @DisplayName("read path: coddiv → commercial.currency (orchestrator wires CurrencyColumnCodes)")
    class ReadPathCoddivRoundTrip {

        @Test
        @DisplayName("coddiv '002' in paymentMethod → domain.commercial().currency() == USD (round-trip closed by the orchestrator)")
        void toDomain_passes_coddiv_002_through_to_commercial_currency_as_USD() {
            CustomerEntity entity = CustomerEntityMother.aValidCustomer()
                    .withCodcli(1700201)
                    .withCoddiv("002")
                    .build();

            Customer domain = CustomerEntityMapper.toDomain(entity, null, postalProjection());

            assertThat(domain.commercial().currency())
                    .as("coddiv '002' on paymentMethod must surface as Currency.USD on commercial.currency() — the orchestrator (CustomerEntityMapper.toDomain) is the ONLY place that crosses the embeddable boundary and calls CurrencyColumnCodes.toDomain")
                    .isEqualTo(Currency.USD);
        }

        @Test
        @DisplayName("coddiv '003' in paymentMethod → domain.commercial().currency() == GBP (round-trip closed by the orchestrator)")
        void toDomain_passes_coddiv_003_through_to_commercial_currency_as_GBP() {
            CustomerEntity entity = CustomerEntityMother.aValidCustomer()
                    .withCodcli(1700202)
                    .withCoddiv("003")
                    .build();

            Customer domain = CustomerEntityMapper.toDomain(entity, null, postalProjection());

            assertThat(domain.commercial().currency())
                    .as("coddiv '003' on paymentMethod must surface as Currency.GBP on commercial.currency()")
                    .isEqualTo(Currency.GBP);
        }

        @Test
        @DisplayName("coddiv '   ' (3 spaces — empty-sentinel) → domain.commercial().currency() == EUR (the DDL default collapses)")
        void toDomain_passes_coddiv_three_spaces_through_to_commercial_currency_as_EUR() {
            CustomerEntity entity = CustomerEntityMother.aValidCustomer()
                    .withCodcli(1700203)
                    .withCoddiv("   ")
                    .build();

            Customer domain = CustomerEntityMapper.toDomain(entity, null, postalProjection());

            assertThat(domain.commercial().currency())
                    .as("Three spaces are the EUR empty-sentinel — CurrencyColumnCodes.toDomain collapses it to Currency.EUR")
                    .isEqualTo(Currency.EUR);
        }
    }

    @Nested
    @DisplayName("toEntityIdentification: writes nom, nomcom, cif, tipivacl2, tipivacli, codter, esvies, regiva, tanirpf")
    class toEntityIdentification {

        @Test
        @DisplayName("seam writes all identification columns from the input VO without throwing")
        void seamWritesAllIdentificationColumns() {
            CustomerEntity entity = new CustomerEntity();
            Customer input = CustomerMother.aValidCustomer().build();

            CustomerEntityMapper.toEntityIdentification(entity, input.identification());

            assertThat(entity.getIdentification().getNom()).isEqualTo("EMPRESA TEST S.L.");
            assertThat(entity.getIdentification().getNomcom()).isEqualTo("EMPRESA TEST");
            assertThat(entity.getIdentification().getCif()).isEqualTo("B12345678");
            assertThat(entity.getIdentification().getTipivacl2()).isEqualTo(1);
            assertThat(entity.getIdentification().getTipivacli()).isEqualTo("M");
            assertThat(entity.getIdentification().getCodter()).isEqualTo("");
            assertThat(entity.getIdentification().getEsvies()).isFalse();
            assertThat(entity.getIdentification().getRegiva()).isEqualTo("R1");
            assertThat(entity.getIdentification().getTanirpf())
                    .isEqualByComparingTo(new BigDecimal("15.00"));
        }
    }

    @Nested
    @DisplayName("toEntityCommercial: writes tipfac, codrep, tipcli, tippor")
    class toEntityCommercial {

        @Test
        @DisplayName("seam writes all commercial columns from the input VO without throwing")
        void seamWritesAllCommercialColumns() {
            CustomerEntity entity = new CustomerEntity();
            Customer input = CustomerMother.aValidCustomer().build();

            CustomerEntityMapper.toEntityCommercial(
                    entity, input.commercial(), input.identification());

            assertThat(entity.getCommercial().getTipfac()).isEqualTo("ME");
            assertThat(entity.getCommercial().getCodrep()).isEqualTo(111);
            assertThat(entity.getCommercial().getTipcli()).isEqualTo("EMPP");
            assertThat(entity.getCommercial().getTippor()).isEqualTo("Portes Pagados");
        }
    }

    @Nested
    @DisplayName("toEntityPaymentMethod: writes forpag, diapag1/2, pripag, numpag")
    class toEntityPaymentMethod {

        @Test
        @DisplayName("seam writes forpag from the input parameter and diapag1/2 + pripag/numpag from the VOs")
        void seamWritesAllPaymentMethodColumns() {
            CustomerEntity entity = new CustomerEntity();
            Customer input = CustomerMother.aValidCustomer().build();

            CustomerEntityMapper.toEntityPaymentMethod(entity, input, "30");

            assertThat(entity.getPaymentMethod().getForpag()).isEqualTo("30");
            assertThat(entity.getPaymentMethod().getDiapag1()).isEqualTo(15);
            assertThat(entity.getPaymentMethod().getDiapag2()).isEqualTo(30);
            assertThat(entity.getPaymentMethod().getPripag()).isEqualTo(0);
            assertThat(entity.getPaymentMethod().getNumpag()).isEqualTo(0);
        }
    }

    @Nested
    @DisplayName("toEntityContact: writes tel1, email, percon (or no-op when contact is null)")
    class toEntityContact {

        @Test
        @DisplayName("seam writes tel1, email, percon from the input VO")
        void seamWritesAllContactColumns() {
            CustomerEntity entity = new CustomerEntity();
            Customer input = CustomerMother.aValidCustomer().build();

            CustomerEntityMapper.toEntityContact(entity, input.contact());

            assertThat(entity.getContact().getTel1()).isEqualTo("981123456");
            assertThat(entity.getContact().getEmail()).isEqualTo("user@example.com");
            assertThat(entity.getContact().getPercon()).isEqualTo("Juan Pérez");
        }
    }

    @Nested
    @DisplayName("toEntityAddress: writes cal1, cal2, codpos, pob, estado, pais, usuprop from address + projection")
    class toEntityAddress {

        @Test
        @DisplayName("seam writes all address columns from the input VO + projection")
        void seamWritesAllAddressColumns() {
            CustomerEntity entity = new CustomerEntity();
            Customer input = CustomerMother.aValidCustomer().build();

            CustomerEntityMapper.toEntityAddress(
                    entity, input.billingAddress(), postalProjection(), input.identification());

            assertThat(entity.getAddress().getCal1()).isEqualTo("CL Calle Real, 6");
            assertThat(entity.getAddress().getCal2()).isEqualTo("A Coruña");
            assertThat(entity.getAddress().getCodpos()).isEqualTo("15010");
            assertThat(entity.getAddress().getPob()).isEqualTo("A Coruña");
            assertThat(entity.getAddress().getEstado()).isEqualTo("A Coruña");
            assertThat(entity.getAddress().getPais()).isEqualTo("España");
            assertThat(entity.getAddress().getUsuprop())
                    .isEqualTo("EMPRESA TEST S.L.\nCL Calle Real, 6\n15010 A Coruña\nA Coruña (España)");
        }
    }

    @Nested
    @DisplayName("toEntityOthersFields: stamps ts to roughly now() and writes bloquear, obs, libre1, coddiv, fecalt, obsint")
    class toEntityOthersFields {

        @Test
        @DisplayName("seam stamps ts and writes all others columns from the input aggregate")
        void seamStampsTsAndWritesAllOthersColumns() {
            LocalDateTime before = LocalDateTime.now().minusSeconds(1);
            CustomerEntity entity = new CustomerEntity();
            Customer input = CustomerMother.aValidCustomer().build();

            CustomerEntityMapper.toEntityPaymentMethod(entity, input, FORPAG_CODE);
            CustomerEntityMapper.toEntityOthersFields(entity, input);
            LocalDateTime after = LocalDateTime.now().plusSeconds(1);

            assertThat(entity.getOthersFields().getTs())
                    .as("ts must be stamped to roughly now() on every save")
                    .isAfterOrEqualTo(before)
                    .isBeforeOrEqualTo(after);
            assertThat(entity.getOthersFields().isBloquear())
                    .as("BLOQUEAR is the negated active flag — input was active=true → BLOQUEAR=false")
                    .isFalse();
            assertThat(entity.getOthersFields().getObs())
                    .as("obs receives customer.notes() verbatim (null → '')")
                    .isEqualTo("");
            assertThat(entity.getOthersFields().getLibre1())
                    .as("libre1 mirrors the (truncated) tradeName — legacy duplicate of nomcom")
                    .isEqualTo("EMPRESA TEST");
            assertThat(entity.getPaymentMethod().getCoddiv())
                    .as("coddiv = EUR empty-sentinel (three spaces) — lives on paymentMethod after the SRP refactor")
                    .isEqualTo("   ");
            assertThat(entity.getOthersFields().getFecalt())
                    .as("fecalt = customer.registrationDate()")
                    .isEqualTo(LocalDateTime.of(2024, 1, 15, 9, 30));
            assertThat(entity.getOthersFields().getObsint())
                    .as("obsint is a JSON document of customer-side contact data")
                    .isNotEmpty()
                    .contains("\"fullname\"")
                    .contains("\"company\"")
                    .contains("\"nif\"");
        }
    }

    @Nested
    @DisplayName("NullNoOpBranches: seams tolerate null inputs without throwing")
    class NullNoOpBranches {

        @Test
        @DisplayName("toEntityContact(null) → no-op: tel1/email/percon stay at embeddable defaults")
        void toEntityContactNull_noOp() {
            CustomerEntity entity = new CustomerEntity();

            CustomerEntityMapper.toEntityContact(entity, null);

            assertThat(entity.getContact().getTel1()).isEqualTo("");
            assertThat(entity.getContact().getEmail()).isEqualTo("");
            assertThat(entity.getContact().getPercon()).isEqualTo("");
        }

        @Test
        @DisplayName("toEntityAddress(null, projection, identification) → no-op: address columns stay at embeddable defaults")
        void toEntityAddressNull_noOp() {
            CustomerEntity entity = new CustomerEntity();
            Customer input = CustomerMother.aValidCustomer().build();

            CustomerEntityMapper.toEntityAddress(
                    entity, null, postalProjection(), input.identification());

            assertThat(entity.getAddress().getCal1()).isEqualTo("");
            assertThat(entity.getAddress().getCal2()).isEqualTo("");
            assertThat(entity.getAddress().getCodpos()).isEqualTo("");
            assertThat(entity.getAddress().getPob()).isEqualTo("");
            assertThat(entity.getAddress().getEstado()).isEqualTo("");
            assertThat(entity.getAddress().getPais()).isEqualTo("");
            assertThat(entity.getAddress().getUsuprop()).isEqualTo("");
        }

        @Test
        @DisplayName("toDomain(null) → null (early-return guard)")
        void toDomainNull_returnsNull() {
            assertThat(CustomerEntityMapper.toDomain(null, null, null)).isNull();
        }
    }

    @Nested
    @DisplayName("resolveCif and CIF_MAX (vatNumber → cif, DDL cap) — public API consumed by WingestCustomerGateway")
    class CifComposition {

        @Test
        @DisplayName("CIF_MAX = 20 — pins the DDL cap on CustomerEntityIdentification.cif")
        void cifMaxIs20() {
            assertThat(ColumnResolvers.CIF_MAX).isEqualTo(20);
        }

        @Test
        @DisplayName("ES → cif = vatNumber.value() without a country prefix")
        void es_storesVatVerbatim() {
            String cif = ColumnResolvers.resolveCif(
                    identificationWithCountry(Country.create("ES", "España"), ResidenceType.SPAIN, "B12345678"));
            assertThat(cif).isEqualTo("B12345678");
        }

        @Test
        @DisplayName("PT → cif = 'PT' + vatNumber.value() (alpha-2 prefix)")
        void pt_prefixesCountryCode() {
            String cif = ColumnResolvers.resolveCif(
                    identificationWithCountry(Country.create("PT", "Portugal"), ResidenceType.EU, "123456789"));
            assertThat(cif).isEqualTo("PT123456789");
        }

        @Test
        @DisplayName("IT → cif = 'IT' + vatNumber.value() (alpha-2 prefix)")
        void it_prefixesCountryCode() {
            String cif = ColumnResolvers.resolveCif(
                    identificationWithCountry(Country.create("IT", "Italia"), ResidenceType.EU, "12345678901"));
            assertThat(cif).isEqualTo("IT12345678901");
        }

        @Test
        @DisplayName("ES vat of exactly 20 chars → cif of 20 chars = CIF_MAX (does not exceed)")
        void esVatAtLimitFitsExactly() {
            String vat = "X".repeat(ColumnResolvers.CIF_MAX);
            String cif = ColumnResolvers.resolveCif(
                    identificationWithCountry(Country.create("ES", "España"), ResidenceType.SPAIN, vat));
            assertThat(cif).hasSize(ColumnResolvers.CIF_MAX).isEqualTo(vat);
            assertThat(cif.length()).isLessThanOrEqualTo(ColumnResolvers.CIF_MAX);
        }

        @Test
        @DisplayName("ES vat of 21 chars → cif of 21 chars exceeds CIF_MAX (reported case)")
        void esVatOverLimitExceedsCap() {
            String vat = "X".repeat(ColumnResolvers.CIF_MAX + 1);
            String cif = ColumnResolvers.resolveCif(
                    identificationWithCountry(Country.create("ES", "España"), ResidenceType.SPAIN, vat));
            assertThat(cif).hasSize(ColumnResolvers.CIF_MAX + 1);
            assertThat(cif.length()).isGreaterThan(ColumnResolvers.CIF_MAX);
        }

        @Test
        @DisplayName("PT vat of 19 chars → composed cif of 21 chars exceeds CIF_MAX (the prefix adds 2)")
        void ptComposedVatExceedsCapEvenWhenVatFits() {
            String vat = "Y".repeat(19);
            String cif = ColumnResolvers.resolveCif(
                    identificationWithCountry(Country.create("PT", "Portugal"), ResidenceType.EU, vat));
            assertThat(cif).hasSize(21).isEqualTo("PT" + vat);
            assertThat(cif.length()).isGreaterThan(ColumnResolvers.CIF_MAX);
        }

        @Test
        @DisplayName("PT vat of 18 chars → composed cif of 20 chars = CIF_MAX (does not exceed)")
        void ptComposedVatAtLimitFits() {
            String vat = "Y".repeat(18);
            String cif = ColumnResolvers.resolveCif(
                    identificationWithCountry(Country.create("PT", "Portugal"), ResidenceType.EU, vat));
            assertThat(cif).hasSize(ColumnResolvers.CIF_MAX).isEqualTo("PT" + vat);
            assertThat(cif.length()).isLessThanOrEqualTo(ColumnResolvers.CIF_MAX);
        }
    }

    @Nested
    @DisplayName("resolveCoddiv: Currency → 3-char Wingest code (smoke of delegation)")
    class ResolveCoddivPublicApi {

        @Test
        @DisplayName("every Currency value delegates to a non-null 3-char Wingest code")
        void resolveCoddivCoversAllCurrencyValues() {
            for (Currency c : Currency.values()) {
                String wingestCode = ColumnResolvers.resolveCoddiv(c);

                assertThat(wingestCode)
                        .as("resolveCoddiv(%s) must return a non-null, 3-char Wingest code", c)
                        .isNotNull()
                        .hasSize(3);
            }
        }
    }

    @Nested
    @DisplayName("read path: payment-method name is rehydrated from the already-resolved ERP projection")
    class ReadPathPaymentMethodName {

        @Test
        @DisplayName("projection.description() → domain.paymentMethod().paymentMethod().value() carries the ERP name")
        void toDomain_with_projection_carries_the_erp_payment_method_name() {
            CustomerEntity entity = CustomerEntityMother.aValidCustomer()
                    .withForpag("30")
                    .build();

            Customer domain = CustomerEntityMapper.toDomain(
                    entity,
                    new PaymentMethodProjection("30", "Recibo 30 días", false),
                    postalProjection());

            assertThat(domain.paymentMethod().paymentMethod())
                    .as("the ERP 'des' resolved before the save must rehydrate the domain name")
                    .isNotNull();
            assertThat(domain.paymentMethod().paymentMethod().value())
                    .isEqualTo("Recibo 30 días");
        }

        @Test
        @DisplayName("no projection → domain.paymentMethod().paymentMethod() is null (absence)")
        void toDomain_without_projection_keeps_the_name_absent() {
            CustomerEntity entity = CustomerEntityMother.aValidCustomer()
                    .withForpag("30")
                    .build();

            Customer domain = CustomerEntityMapper.toDomain(entity, null, postalProjection());

            assertThat(domain.paymentMethod().paymentMethod())
                    .as("without a resolved reference there is no ERP source for the name — absence is null")
                    .isNull();
        }
    }

    // --------------------------------------------------------------------
    // Helpers (preserved from the pre-reduction file).
    // --------------------------------------------------------------------

    private static PostalCodeProjection postalProjection() {
        return new PostalCodeProjection("15010", "A Coruña", "A Coruña", "España", "ES");
    }

    private static CustomerIdentification identificationWithCountry(Country country,
                                                                  ResidenceType residenceType,
                                                                  String vatValue) {
        return CustomerIdentification.create(
                Code.create(1001),
                country,
                residenceType,
                VatNumber.create(country.code(), vatValue),
                IdentificationType.NIF_CIF_NIE,
                PersonType.LEGAL,
                VatRegime.of("R1"),
                WithholdingRate.of(new BigDecimal("15.00")),
                false,
                LegalName.create("EMPRESA TEST S.L."),
                TradeName.create("EMPRESA TEST"),
                Activity.of(List.of("EMPP")),
                null);
    }
}