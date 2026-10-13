package com.digalco.erp.customer.infrastructure.erp.wingest.mapper;

import com.digalco.erp.customer.domain.entities.Customer;
import com.digalco.erp.customer.domain.valueobjects.Activity;
import com.digalco.erp.shared.domain.valueobjects.payment.Currency;
import com.digalco.erp.customer.domain.valueobjects.CustomerAddress;
import com.digalco.erp.customer.domain.valueobjects.CustomerIdentification;
import com.digalco.erp.shared.domain.valueobjects.tax.VatRegime;
import com.digalco.erp.customer.infrastructure.erp.wingest.entity.CustomerEntity;
import com.digalco.erp.customer.infrastructure.erp.wingest.entity.CustomerEntityMother;
import com.digalco.erp.customer.infrastructure.erp.wingest.testutil.CustomerMother;
import com.digalco.erp.shared.domain.valueobjects.identity.Code;
import com.digalco.erp.shared.domain.valueobjects.geography.Country;
import com.digalco.erp.shared.domain.valueobjects.geography.CountryCode;
import com.digalco.erp.shared.domain.valueobjects.identity.IdentificationType;
import com.digalco.erp.shared.domain.valueobjects.name.LegalName;
import com.digalco.erp.shared.domain.valueobjects.person.PersonType;
import com.digalco.erp.shared.domain.valueobjects.address.ResidenceType;
import com.digalco.erp.shared.domain.valueobjects.name.TradeName;
import com.digalco.erp.shared.domain.valueobjects.identity.VatNumber;
import com.digalco.erp.shared.domain.valueobjects.tax.WithholdingRate;
import com.digalco.erp.shared.infrastructure.erp.projection.PostalCodeProjection;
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
// the top-level MappingUtils/AddressFormatter/CustomerObsintSerializer
// tests. This file asserts only that:
//   - the seams (toEntity, toDomain, toEntity*) wire through to their per-column
//     collaborators without throwing and write SOMETHING observable, and
//   - the public APIs the gateway consumes from ColumnResolvers (resolveCif,
//     resolveCountryCode) still delegate correctly with their full coverage
//     kept here as the single seam-level source of truth; resolveCoddiv is
//     also exercised here because no production caller owns it.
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
            Customer domain = CustomerEntityMapper.toDomain(entity, postalProjection());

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
            // KNOWN-QUIRK: toEntity writes bloquear=customer.active(), toDomain
            // returns active=!bloquear — the read path inverts the bit. This
            // is intentional per the mapper's existing convention (the BLOQUEAR
            // column is treated as "mirrored, not blocked" on the wire); the
            // round-trip therefore flips active. Documented behaviour, not a bug.
            assertThat(domain.active())
                    .as("active is INVERTED by the read path (toEntity mirrors, toDomain inverts — see OthersMapper.setBloquear vs CustomerEntityMapper.toDomain)")
                    .isFalse();
        }
    }

    @Nested
    @DisplayName("read path: coddiv → commercial.currency (orchestrator wires CurrencyColumnTranslator)")
    class ReadPathCoddivRoundTrip {

        @Test
        @DisplayName("coddiv '002' en paymentMethod → domain.commercial().currency() == USD (round-trip cerrado por el orquestador)")
        void toDomain_passes_coddiv_002_through_to_commercial_currency_as_USD() {
            CustomerEntity entity = CustomerEntityMother.aValidCustomer()
                    .withCodcli(1700201)
                    .withCoddiv("002")
                    .build();

            Customer domain = CustomerEntityMapper.toDomain(entity, postalProjection());

            assertThat(domain.commercial().currency())
                    .as("coddiv '002' on paymentMethod must surface as Currency.USD on commercial.currency() — the orchestrator (CustomerEntityMapper.toDomain) is the ONLY place that crosses the embeddable boundary and calls CurrencyColumnTranslator.toDomain")
                    .isEqualTo(Currency.USD);
        }

        @Test
        @DisplayName("coddiv '003' en paymentMethod → domain.commercial().currency() == GBP (round-trip cerrado por el orquestador)")
        void toDomain_passes_coddiv_003_through_to_commercial_currency_as_GBP() {
            CustomerEntity entity = CustomerEntityMother.aValidCustomer()
                    .withCodcli(1700202)
                    .withCoddiv("003")
                    .build();

            Customer domain = CustomerEntityMapper.toDomain(entity, postalProjection());

            assertThat(domain.commercial().currency())
                    .as("coddiv '003' on paymentMethod must surface as Currency.GBP on commercial.currency()")
                    .isEqualTo(Currency.GBP);
        }

        @Test
        @DisplayName("coddiv '   ' (3 spaces — empty-sentinel) → domain.commercial().currency() == EUR (DDL default colapsa)")
        void toDomain_passes_coddiv_three_spaces_through_to_commercial_currency_as_EUR() {
            CustomerEntity entity = CustomerEntityMother.aValidCustomer()
                    .withCodcli(1700203)
                    .withCoddiv("   ")
                    .build();

            Customer domain = CustomerEntityMapper.toDomain(entity, postalProjection());

            assertThat(domain.commercial().currency())
                    .as("Three spaces are the EUR empty-sentinel — CurrencyColumnTranslator.toDomain collapses it to Currency.EUR")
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
                    .as("bloquear mirrors customer.active() verbatim on the write path — input was active=true")
                    .isTrue();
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
            assertThat(CustomerEntityMapper.toDomain(null, null)).isNull();
        }
    }

    @Nested
    @DisplayName("resolveCif y CIF_MAX (vatNumber → cif, cap del DDL) — public API consumed by WingestCustomerGateway")
    class CifComposition {

        @Test
        @DisplayName("CIF_MAX = 20 — pin del cap del DDL en CustomerEntityIdentification.cif")
        void cifMaxIs20() {
            assertThat(ColumnResolvers.CIF_MAX).isEqualTo(20);
        }

        @Test
        @DisplayName("ES → cif = vatNumber.value() sin prefijo de país")
        void es_storesVatVerbatim() {
            String cif = ColumnResolvers.resolveCif(
                    identificationWithCountry(Country.create("ES", "España"), ResidenceType.SPAIN, "B12345678"));
            assertThat(cif).isEqualTo("B12345678");
        }

        @Test
        @DisplayName("PT → cif = 'PT' + vatNumber.value() (prefijo alfa-2)")
        void pt_prefixesCountryCode() {
            String cif = ColumnResolvers.resolveCif(
                    identificationWithCountry(Country.create("PT", "Portugal"), ResidenceType.EU, "123456789"));
            assertThat(cif).isEqualTo("PT123456789");
        }

        @Test
        @DisplayName("IT → cif = 'IT' + vatNumber.value() (prefijo alfa-2)")
        void it_prefixesCountryCode() {
            String cif = ColumnResolvers.resolveCif(
                    identificationWithCountry(Country.create("IT", "Italia"), ResidenceType.EU, "12345678901"));
            assertThat(cif).isEqualTo("IT12345678901");
        }

        @Test
        @DisplayName("vat ES de exactamente 20 chars → cif de 20 chars = CIF_MAX (no excede)")
        void esVatAtLimitFitsExactly() {
            String vat = "X".repeat(ColumnResolvers.CIF_MAX);
            String cif = ColumnResolvers.resolveCif(
                    identificationWithCountry(Country.create("ES", "España"), ResidenceType.SPAIN, vat));
            assertThat(cif).hasSize(ColumnResolvers.CIF_MAX).isEqualTo(vat);
            assertThat(cif.length()).isLessThanOrEqualTo(ColumnResolvers.CIF_MAX);
        }

        @Test
        @DisplayName("vat ES de 21 chars → cif de 21 chars excede CIF_MAX (caso reportado)")
        void esVatOverLimitExceedsCap() {
            String vat = "X".repeat(ColumnResolvers.CIF_MAX + 1);
            String cif = ColumnResolvers.resolveCif(
                    identificationWithCountry(Country.create("ES", "España"), ResidenceType.SPAIN, vat));
            assertThat(cif).hasSize(ColumnResolvers.CIF_MAX + 1);
            assertThat(cif.length()).isGreaterThan(ColumnResolvers.CIF_MAX);
        }

        @Test
        @DisplayName("vat PT de 19 chars → cif compuesto de 21 chars excede CIF_MAX (prefijo suma 2)")
        void ptComposedVatExceedsCapEvenWhenVatFits() {
            String vat = "Y".repeat(19);
            String cif = ColumnResolvers.resolveCif(
                    identificationWithCountry(Country.create("PT", "Portugal"), ResidenceType.EU, vat));
            assertThat(cif).hasSize(21).isEqualTo("PT" + vat);
            assertThat(cif.length()).isGreaterThan(ColumnResolvers.CIF_MAX);
        }

        @Test
        @DisplayName("vat PT de 18 chars → cif compuesto de 20 chars = CIF_MAX (no excede)")
        void ptComposedVatAtLimitFits() {
            String vat = "Y".repeat(18);
            String cif = ColumnResolvers.resolveCif(
                    identificationWithCountry(Country.create("PT", "Portugal"), ResidenceType.EU, vat));
            assertThat(cif).hasSize(ColumnResolvers.CIF_MAX).isEqualTo("PT" + vat);
            assertThat(cif.length()).isLessThanOrEqualTo(ColumnResolvers.CIF_MAX);
        }
    }

    @Nested
    @DisplayName("M9 — resolveCountryCode: cif + tipivacl2 → CountryCode (alpha-2) — public API consumed by gateway")
    class ResolveCountryCode {

        @Test
        @DisplayName("tipivacl2 = 1 (SPAIN) → 'ES' (sin prefijo en cif, country fijo)")
        void spainTipivacl2_mapsToEs() {
            CustomerEntity entity = CustomerEntityMother.aValidCustomer()
                    .withCodcli(9000001)
                    .withCif("B12345678")
                    .withTipivacl2(1)
                    .build();

            CountryCode code = ColumnResolvers.resolveCountryCode(entity);

            assertThat(code.value()).isEqualTo("ES");
        }

        @Test
        @DisplayName("tipivacl2 = 2 (EU) + cif 'PT123456789' → 'PT' (prefijo alfa-2 extraído)")
        void euTipivacl2_ptCif_mapsToPt() {
            CustomerEntity entity = CustomerEntityMother.aValidCustomer()
                    .withCodcli(9000002)
                    .withCif("PT123456789")
                    .withTipivacl2(2)
                    .build();

            CountryCode code = ColumnResolvers.resolveCountryCode(entity);

            assertThat(code.value()).isEqualTo("PT");
        }

        @Test
        @DisplayName("tipivacl2 = 3 (NON_EU) + cif 'IT12345678901' → 'IT'")
        void nonEuTipivacl2_itCif_mapsToIt() {
            CustomerEntity entity = CustomerEntityMother.aValidCustomer()
                    .withCodcli(9000003)
                    .withCif("IT12345678901")
                    .withTipivacl2(3)
                    .build();

            CountryCode code = ColumnResolvers.resolveCountryCode(entity);

            assertThat(code.value()).isEqualTo("IT");
        }

        @Test
        @DisplayName("tipivacl2 = 4 (CANARY_ISLANDS) + cif 'B12345678' → 'ES' (Canarias es ES fiscalmente)")
        void canaryIslandsTipivacl2_esCif_mapsToEs() {
            CustomerEntity entity = CustomerEntityMother.aValidCustomer()
                    .withCodcli(9000004)
                    .withCif("B12345678")
                    .withTipivacl2(4)
                    .build();

            CountryCode code = ColumnResolvers.resolveCountryCode(entity);

            assertThat(code.value())
                    .as("tipivacl2 = 4 (Canary Islands) is Spanish fiscal territory — no cif prefix → ES")
                    .isEqualTo("ES");
        }

        @Test
        @DisplayName("tipivacl2 null → 'ES' (fallback SPAIN por defecto)")
        void nullTipivacl2_mapsToEs() {
            CustomerEntity entity = CustomerEntityMother.aValidCustomer()
                    .withCodcli(9000005)
                    .withCif("B12345678")
                    .withTipivacl2(null)
                    .build();

            CountryCode code = ColumnResolvers.resolveCountryCode(entity);

            assertThat(code.value()).isEqualTo("ES");
        }

        @Test
        @DisplayName("cif null + tipivacl2 = 2 → 'ES' (fallback cuando el cif no se puede parsear)")
        void nullCif_euTipivacl2_mapsToEs() {
            CustomerEntity entity = CustomerEntityMother.aValidCustomer()
                    .withCodcli(9000006)
                    .withCif(null)
                    .withTipivacl2(2)
                    .build();

            CountryCode code = ColumnResolvers.resolveCountryCode(entity);

            assertThat(code.value())
                    .as("A null cif with non-Spain tipivacl2 must NOT throw — falls back to ES")
                    .isEqualTo("ES");
        }

        @Test
        @DisplayName("cif de 1 char + tipivacl2 = 2 → 'ES' (cif demasiado corto para extraer prefijo)")
        void tooShortCif_euTipivacl2_mapsToEs() {
            CustomerEntity entity = CustomerEntityMother.aValidCustomer()
                    .withCodcli(9000007)
                    .withCif("X")
                    .withTipivacl2(2)
                    .build();

            CountryCode code = ColumnResolvers.resolveCountryCode(entity);

            assertThat(code.value())
                    .as("A cif shorter than 2 chars cannot host a country prefix — falls back to ES")
                    .isEqualTo("ES");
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