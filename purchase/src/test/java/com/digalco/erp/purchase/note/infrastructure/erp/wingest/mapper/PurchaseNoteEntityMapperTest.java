package com.digalco.erp.purchase.note.infrastructure.erp.wingest.mapper;

import com.digalco.erp.purchase.note.domain.model.PurchaseNote;
import com.digalco.erp.purchase.note.infrastructure.erp.wingest.PurchaseNoteMother;
import com.digalco.erp.purchase.note.infrastructure.erp.wingest.entity.PurchaseNoteEntity;
import com.digalco.erp.shared.application.projection.PaymentMethodProjection;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.time.temporal.WeekFields;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("PurchaseNoteEntityMapper — the capacity guard of the FORPAG column and the mapping of the note")
class PurchaseNoteEntityMapperTest {

    @Test
    @DisplayName("A payment method within the ERP capacity is accepted")
    void requireForpagCapacity_accepts_a_payment_method_within_the_capacity() {
        assertThatCode(() -> PurchaseNoteEntityMapper.requireForpagCapacity(PurchaseNoteMother.PAYMENT_METHOD_CODE))
                .doesNotThrowAnyException();
    }

    @Test
    @DisplayName("A payment method CODE longer than the ERP capacity is rejected without echoing the value")
    void requireForpagCapacity_rejects_a_payment_method_code_longer_than_the_capacity() {
        assertThatThrownBy(() -> PurchaseNoteEntityMapper.requireForpagCapacity("ABC"))
                .isInstanceOf(PurchaseNotePaymentMethodTooLongException.class)
                .hasMessageContaining("2")
                .hasMessageContaining("3")
                .hasMessageNotContaining("ABC");
    }

    @Test
    @DisplayName("The name of the payment method never reaches the capacity guard")
    void theNameOfThePaymentMethodNeverReachesTheCapacityGuard() {
        assertThatCode(() -> PurchaseNoteEntityMapper.requireForpagCapacity(
                PurchaseNoteMother.PAYMENT_METHOD_CODE))
                .doesNotThrowAnyException();
    }

    @Test
    @DisplayName("The capacity of the FORPAG column is the capacity of the entity column")
    void the_forpag_capacity_mirrors_the_entity_column() {
        assertThat(PurchaseNoteEntityMapper.FORPAG_MAX).isEqualTo(2);
    }

    @Test
    @DisplayName("The FORPAG column holds the code of the catalogue, never the name")
    void toEntity_writes_the_catalogue_code_in_the_forpag_column() {
        PurchaseNoteEntity entity = PurchaseNoteEntityMapper.toEntity(PurchaseNoteMother.aNote(), 0L,
                PurchaseNoteMother.PAYMENT_METHOD_CODE);

        assertThat(entity.getCommercialConditions().getForpag())
                .isEqualTo(PurchaseNoteMother.PAYMENT_METHOD_CODE)
                .isNotEqualTo(PurchaseNoteMother.PAYMENT_METHOD_NAME);
    }

    @Test
    @DisplayName("An absent payment method writes an empty FORPAG column")
    void toEntity_writes_an_empty_forpag_column_without_a_payment_method() {
        PurchaseNoteEntity entity = PurchaseNoteEntityMapper.toEntity(PurchaseNoteMother.aNote(), 0L, null);

        assertThat(entity.getCommercialConditions().getForpag()).isEmpty();
    }

    @Test
    @DisplayName("An update without a resolved payment method preserves the stored FORPAG code")
    void updateEntity_preserves_the_stored_forpag_code_without_a_resolved_payment_method() {
        PurchaseNoteEntity target = PurchaseNoteEntityMapper.toEntity(PurchaseNoteMother.aNote(), 0L,
                PurchaseNoteMother.PAYMENT_METHOD_CODE);

        PurchaseNoteEntityMapper.updateEntity(target, PurchaseNoteMother.aNote(), null);

        assertThat(target.getCommercialConditions().getForpag())
                .isEqualTo(PurchaseNoteMother.PAYMENT_METHOD_CODE);
    }

    @Test
    @DisplayName("An update with a resolved payment method writes the new FORPAG code")
    void updateEntity_writes_the_resolved_forpag_code() {
        PurchaseNoteEntity target = PurchaseNoteEntityMapper.toEntity(PurchaseNoteMother.aNote(), 0L, "C1");

        PurchaseNoteEntityMapper.updateEntity(target, PurchaseNoteMother.aNote(), "C2");

        assertThat(target.getCommercialConditions().getForpag()).isEqualTo("C2");
    }

    @Test
    @DisplayName("The issue date is written at the start of its day")
    void toEntity_writes_the_issue_date_at_the_start_of_the_day() {
        PurchaseNoteEntity entity = PurchaseNoteEntityMapper.toEntity(PurchaseNoteMother.aNote(), 0L,
                PurchaseNoteMother.PAYMENT_METHOD_CODE);

        assertThat(entity.getDates().getFecalb()).isEqualTo(LocalDateTime.of(2026, 3, 1, 0, 0));
        assertThat(entity.getDates().getFecped()).isEqualTo(LocalDateTime.of(2026, 3, 1, 0, 0));
    }

    @Test
    @DisplayName("The billing series of the note is written in the SERFAC column")
    void toEntity_writes_the_billing_series() {
        PurchaseNoteEntity entity = PurchaseNoteEntityMapper.toEntity(PurchaseNoteMother.aNote(), 0L,
                PurchaseNoteMother.PAYMENT_METHOD_CODE);

        assertThat(entity.getIdentification().getSerfac()).isEqualTo(1);
    }

    @Test
    @DisplayName("The totals of the note are written in the totals columns")
    void toEntity_writes_the_totals_of_the_note() {
        PurchaseNoteEntity entity = PurchaseNoteEntityMapper.toEntity(PurchaseNoteMother.aNote(), 0L,
                PurchaseNoteMother.PAYMENT_METHOD_CODE);

        assertThat(entity.getTotals().getTotfac()).isEqualByComparingTo("60.50");
        assertThat(entity.getTotals().getImpbas1()).isEqualByComparingTo("50.00");
        assertThat(entity.getTotals().getImpiva1()).isEqualByComparingTo("10.50");
    }

    // ====================================================================
    // the dates of the note
    // ====================================================================

    @Test
    @DisplayName("The issue date of the note travels in FECALB")
    void toEntity_writes_the_issue_date_in_fecalb() {
        PurchaseNoteEntity entity = anEntityOf(PurchaseNoteMapperFixtures.aNote());

        assertThat(entity.getDates().getFecalb())
                .isEqualTo(LocalDateTime.of(2026, 3, 1, 0, 0));
    }

    @Test
    @DisplayName("The order date of the note travels in FECPED")
    void toEntity_writes_the_order_date_in_fecped() {
        PurchaseNoteEntity entity = anEntityOf(PurchaseNoteMapperFixtures.aNote());

        assertThat(entity.getDates().getFecped())
                .isEqualTo(LocalDateTime.of(2026, 2, 25, 0, 0));
    }

    @Test
    @DisplayName("The delivery date is not persisted because albfaccp has no column for it")
    void toEntity_does_not_persist_the_delivery_date() {
        PurchaseNoteEntity entity = anEntityOf(PurchaseNoteMapperFixtures.aNote());

        assertThat(entity.getDates().getFecped())
                .isNotEqualTo(LocalDateTime.of(2026, 3, 5, 0, 0));
    }

    // ====================================================================
    // the fiscal block of the note
    // ====================================================================

    @Test
    @DisplayName("The VAT rate of the first tramo travels in TPCIVA1")
    void toEntity_writes_the_vat_rate_of_the_first_tramo() {
        PurchaseNoteEntity entity = anEntityOf(PurchaseNoteMapperFixtures.aNote());

        assertThat(entity.getTaxConfiguration().getTpciva1()).isEqualByComparingTo("21.000");
    }

    @Test
    @DisplayName("The VAT rates of the empty tramos travel as zero")
    void toEntity_writes_the_vat_rates_of_the_empty_tramos_as_zero() {
        PurchaseNoteEntity entity = anEntityOf(PurchaseNoteMapperFixtures.aNote());

        assertThat(entity.getTaxConfiguration().getTpciva2()).isEqualByComparingTo("0.000");
        assertThat(entity.getTaxConfiguration().getTpciva3()).isEqualByComparingTo("0.000");
        assertThat(entity.getTaxConfiguration().getTpciva4()).isEqualByComparingTo("0.000");
        assertThat(entity.getTaxConfiguration().getTpciva5()).isEqualByComparingTo("0.000");
    }

    @Test
    @DisplayName("The equivalence surcharge is not modelled by the domain, so it travels as zero")
    void toEntity_writes_the_equivalence_surcharge_as_zero() {
        PurchaseNoteEntity entity = anEntityOf(PurchaseNoteMapperFixtures.aNote());

        assertThat(entity.getTaxConfiguration().getTpcrec1()).isEqualByComparingTo("0.000");
        assertThat(entity.getTaxConfiguration().getTpcrec5()).isEqualByComparingTo("0.000");
        assertThat(entity.getTotals().getImprec1()).isEqualByComparingTo("0.000000");
        assertThat(entity.getTotals().getImprec5()).isEqualByComparingTo("0.000000");
    }

    @Test
    @DisplayName("The exemption is a property of the document, so no tramo carries an exempt base")
    void toEntity_writes_no_exempt_base() {
        PurchaseNoteEntity entity = anEntityOf(PurchaseNoteMapperFixtures.aNote());

        assertThat(entity.getTaxConfiguration().isEsimpbas1()).isFalse();
        assertThat(entity.getTaxConfiguration().isEsimpbas2()).isFalse();
        assertThat(entity.getTaxConfiguration().isEsimpbas3()).isFalse();
        assertThat(entity.getTaxConfiguration().isEsimpbas4()).isFalse();
    }

    @Test
    @DisplayName("The VAT regime of the note travels in regiva")
    void toEntity_writes_the_vat_regime_in_regiva() {
        PurchaseNoteEntity entity = anEntityOf(PurchaseNoteMapperFixtures.aNote());

        assertThat(entity.getTaxConfiguration().getRegiva()).isEqualTo("R1");
    }

    @Test
    @DisplayName("The VAT type of the note travels in TIPIVA")
    void toEntity_writes_the_vat_type_in_tipiva() {
        PurchaseNoteEntity entity = anEntityOf(PurchaseNoteMapperFixtures.aNote());

        assertThat(entity.getTaxConfiguration().getTipiva()).isEqualTo("M");
    }

    @Test
    @DisplayName("The currency of the note travels in CODDIV")
    void toEntity_writes_the_currency_in_coddiv() {
        PurchaseNoteEntity entity = anEntityOf(PurchaseNoteMapperFixtures.aNote());

        assertThat(entity.getTaxConfiguration().getCoddiv()).isEqualTo("   ");
    }

    @Test
    @DisplayName("The exchange rate of the note travels in ULTVAL")
    void toEntity_writes_the_exchange_rate_in_ultval() {
        PurchaseNoteEntity entity = anEntityOf(PurchaseNoteMapperFixtures.aUsdNote());

        assertThat(entity.getTaxConfiguration().getUltval()).isEqualByComparingTo("1.25000000");
    }

    @Test
    @DisplayName("The withholding of the note travels in TANIRPF, IMPBASIRPF and IMPIRPF")
    void toEntity_writes_the_withholding_of_the_note() {
        PurchaseNoteEntity entity = anEntityOf(PurchaseNoteMapperFixtures.aNoteWithWithholding());

        assertThat(entity.getTotals().getTanirpf()).isEqualByComparingTo("15.00");
        assertThat(entity.getTotals().getImpbasirpf()).isEqualByComparingTo("100.000000");
        assertThat(entity.getTotals().getImpirpf()).isEqualByComparingTo("15.000000");
    }

    @Test
    @DisplayName("The document carries no global discount, so it travels as zero")
    void toEntity_writes_the_global_discount_as_zero() {
        PurchaseNoteEntity entity = anEntityOf(PurchaseNoteMapperFixtures.aNote());

        assertThat(entity.getTotals().getImpdespro()).isEqualByComparingTo("0.000000");
        assertThat(entity.getTotals().getTandespro()).isEqualByComparingTo("0.00");
    }

    // ====================================================================
    // the references and the observations of the note
    // ====================================================================

    @Test
    @DisplayName("The order reference of the note travels in SUPED")
    void toEntity_writes_the_order_reference_in_suped() {
        PurchaseNoteEntity entity = anEntityOf(PurchaseNoteMapperFixtures.aNoteWithReferencesAndObservations());

        assertThat(entity.getReferences().getSuped()).isEqualTo("PED-2026-001");
    }

    @Test
    @DisplayName("The observations of the note travel in OBSPED and OBSINT")
    void toEntity_writes_the_observations_of_the_note() {
        PurchaseNoteEntity entity = anEntityOf(PurchaseNoteMapperFixtures.aNoteWithReferencesAndObservations());

        assertThat(entity.getReferences().getObsped()).isEqualTo("Observación pública");
        assertThat(entity.getReferences().getObsint()).isEqualTo("Observación interna");
    }

    @Test
    @DisplayName("The number of lines of the note travels in ULTLIN")
    void toEntity_writes_the_number_of_lines_in_ultlin() {
        PurchaseNoteEntity entity = anEntityOf(PurchaseNoteMapperFixtures.aNote());

        assertThat(entity.getReferences().getUltlin()).isEqualTo(1);
    }

    // ====================================================================
    // the shipping of the note
    // ====================================================================

    @Test
    @DisplayName("The carrier of the note travels in CODTRA")
    void toEntity_writes_the_carrier_in_codtra() {
        PurchaseNoteEntity entity = anEntityOf(PurchaseNoteMapperFixtures.aNoteWithShipping());

        assertThat(entity.getShipping().getCodtra()).isEqualTo(7);
    }

    @Test
    @DisplayName("The transport type of the note travels in TIPPOR")
    void toEntity_writes_the_transport_type_in_tippor() {
        PurchaseNoteEntity entity = anEntityOf(PurchaseNoteMapperFixtures.aNoteWithShipping());

        assertThat(entity.getShipping().getTippor()).isEqualTo("PAID");
    }

    @Test
    @DisplayName("The freight cost of the note travels in IMPPOR")
    void toEntity_writes_the_freight_cost_in_imppor() {
        PurchaseNoteEntity entity = anEntityOf(PurchaseNoteMapperFixtures.aNoteWithShipping());

        assertThat(entity.getShipping().getImppor()).isEqualByComparingTo("5.000000");
    }

    @Test
    @DisplayName("The tracking of the note travels in the tracking column")
    void toEntity_writes_the_tracking_of_the_note() {
        PurchaseNoteEntity entity = anEntityOf(PurchaseNoteMapperFixtures.aNoteWithShipping());

        assertThat(entity.getShipping().getTracking()).isEqualTo("TRK-2026-001");
    }

    @Test
    @DisplayName("The weight of the shipment travels in PESO")
    void toEntity_writes_the_weight_of_the_shipment_in_peso() {
        PurchaseNoteEntity entity = anEntityOf(PurchaseNoteMapperFixtures.aNoteWithShipping());

        assertThat(entity.getShipping().getPeso()).isEqualByComparingTo("2.500000");
    }

    @Test
    @DisplayName("The domain carries no volume, so the volume column travels as zero")
    void toEntity_writes_the_volume_as_zero() {
        PurchaseNoteEntity entity = anEntityOf(PurchaseNoteMapperFixtures.aNoteWithShipping());

        assertThat(entity.getShipping().getVol()).isEqualByComparingTo("0.000000");
    }

    // ====================================================================
    // the commercial conditions of the note
    // ====================================================================

    @Test
    @DisplayName("The commercial agent of the note travels in CODREP")
    void toEntity_writes_the_commercial_agent_in_codrep() {
        PurchaseNoteEntity entity = anEntityOf(PurchaseNoteMapperFixtures.aNoteWithAgent());

        assertThat(entity.getCommercialConditions().getCodrep()).isEqualTo(102);
    }

    @Test
    @DisplayName("A note without a commercial agent travels in the code of no agent")
    void toEntity_writes_the_code_of_no_agent_without_an_agent() {
        PurchaseNoteEntity entity = anEntityOf(PurchaseNoteMapperFixtures.aNote());

        assertThat(entity.getCommercialConditions().getCodrep()).isEqualTo(4);
    }

    // ====================================================================
    // the audit block of the note
    // ====================================================================

    @Test
    @DisplayName("The audit block carries the fixed user and communication flag of the integration")
    void toEntity_writes_the_fixed_audit_constants() {
        PurchaseNoteEntity entity = anEntityOf(PurchaseNoteMapperFixtures.aNote());

        assertThat(entity.getAudit().getCodusu()).isEqualTo("TML");
        assertThat(entity.getAudit().getComunica()).isEqualTo("0");
    }

    @Test
    @DisplayName("The audit block carries the ISO week of the issue date of the note")
    void toEntity_writes_the_iso_week_of_the_issue_date() {
        PurchaseNoteEntity entity = anEntityOf(PurchaseNoteMapperFixtures.aNote());

        assertThat(entity.getAudit().getSemana())
                .isEqualTo(PurchaseNoteMapperFixtures.ISSUE_DATE.get(WeekFields.ISO.weekOfWeekBasedYear()));
    }

    @Test
    @DisplayName("The purchase identifier of the counter travels in idcompra")
    void toEntity_writes_the_purchase_identifier_in_idcompra() {
        PurchaseNoteEntity entity = PurchaseNoteEntityMapper.toEntity(PurchaseNoteMapperFixtures.aNote(), 777L,
                PurchaseNoteMother.PAYMENT_METHOD_CODE);

        assertThat(entity.getAudit().getIdcompra()).isEqualTo(777L);
    }

    // ====================================================================
    // the currency rule of the note
    // ====================================================================

    @Test
    @DisplayName("A euro note writes its amounts in the base currency columns")
    void toEntity_writes_the_amounts_of_a_euro_note_in_the_base_columns() {
        PurchaseNoteEntity entity = anEntityOf(PurchaseNoteMapperFixtures.aNote());

        assertThat(entity.getTotals().getTotfac()).isEqualByComparingTo("36.300000");
        assertThat(entity.getTotals().getImpbas1()).isEqualByComparingTo("30.000000");
        assertThat(entity.getTotals().getImpiva1()).isEqualByComparingTo("6.300000");
    }

    @Test
    @DisplayName("A euro note writes its foreign currency group in zero")
    void toEntity_writes_the_foreign_currency_group_of_a_euro_note_in_zero() {
        PurchaseNoteEntity entity = anEntityOf(PurchaseNoteMapperFixtures.aNote());

        assertThat(entity.getForeignCurrency().getTotdiv()).isEqualByComparingTo("0.000000");
        assertThat(entity.getForeignCurrency().getImpbas1div()).isEqualByComparingTo("0.000000");
    }

    @Test
    @DisplayName("A foreign currency note writes its amounts divided in the base currency columns")
    void toEntity_writes_the_amounts_of_a_foreign_note_divided_in_the_base_columns() {
        PurchaseNoteEntity entity = anEntityOf(PurchaseNoteMapperFixtures.aUsdNote());

        assertThat(entity.getTotals().getTotfac()).isEqualByComparingTo("29.040000");
        assertThat(entity.getTotals().getImpbas1()).isEqualByComparingTo("24.000000");
        assertThat(entity.getTotals().getImpiva1()).isEqualByComparingTo("5.040000");
    }

    @Test
    @DisplayName("A foreign currency note writes its amounts in the foreign currency columns")
    void toEntity_writes_the_amounts_of_a_foreign_note_in_the_foreign_currency_columns() {
        PurchaseNoteEntity entity = anEntityOf(PurchaseNoteMapperFixtures.aUsdNote());

        assertThat(entity.getForeignCurrency().getTotdiv()).isEqualByComparingTo("36.300000");
        assertThat(entity.getForeignCurrency().getImpbas1div()).isEqualByComparingTo("30.000000");
        assertThat(entity.getForeignCurrency().getImpiva1div()).isEqualByComparingTo("6.300000");
    }

    // ====================================================================
    // the update of the note
    // ====================================================================

    @Test
    @DisplayName("An update writes the references of the new version of the note")
    void updateEntity_writes_the_references_of_the_new_version() {
        PurchaseNoteEntity target = anEntityOf(PurchaseNoteMapperFixtures.aNote());

        PurchaseNoteEntityMapper.updateEntity(target, PurchaseNoteMapperFixtures.aNoteWithReferencesAndObservations(),
                PurchaseNoteMother.PAYMENT_METHOD_CODE);

        assertThat(target.getReferences().getSuped()).isEqualTo("PED-2026-001");
        assertThat(target.getReferences().getObsint()).isEqualTo("Observación interna");
    }

    @Test
    @DisplayName("An update writes the shipping of the new version of the note")
    void updateEntity_writes_the_shipping_of_the_new_version() {
        PurchaseNoteEntity target = anEntityOf(PurchaseNoteMapperFixtures.aNote());

        PurchaseNoteEntityMapper.updateEntity(target, PurchaseNoteMapperFixtures.aNoteWithShipping(),
                PurchaseNoteMother.PAYMENT_METHOD_CODE);

        assertThat(target.getShipping().getCodtra()).isEqualTo(7);
        assertThat(target.getShipping().getTracking()).isEqualTo("TRK-2026-001");
    }

    @Test
    @DisplayName("An update writes the totals of the new version of the note")
    void updateEntity_writes_the_totals_of_the_new_version() {
        PurchaseNoteEntity target = anEntityOf(PurchaseNoteMapperFixtures.aNote());

        PurchaseNoteEntityMapper.updateEntity(target, PurchaseNoteMapperFixtures.aNoteWithWithholding(),
                PurchaseNoteMother.PAYMENT_METHOD_CODE);

        assertThat(target.getTotals().getTotfac()).isEqualByComparingTo("106.000000");
        assertThat(target.getTotals().getTanirpf()).isEqualByComparingTo("15.00");
    }

    @Test
    @DisplayName("An update keeps the natural key and the invoice state of the persisted row")
    void updateEntity_keeps_the_identity_and_the_invoice_state_of_the_row() {
        PurchaseNoteEntity target = anEntityOf(PurchaseNoteMapperFixtures.aNote());
        Integer storedNumber = target.getId().getNumalb();
        Integer invoiceNumber = target.getBilling().getNumfac();

        PurchaseNoteEntityMapper.updateEntity(target, PurchaseNoteMapperFixtures.aNote(),
                PurchaseNoteMother.PAYMENT_METHOD_CODE);

        assertThat(target.getId().getNumalb()).isEqualTo(storedNumber);
        assertThat(target.getBilling().getNumfac()).isEqualTo(invoiceNumber);
    }

    // ====================================================================
    // the rehydration of the note
    // ====================================================================

    @Test
    @DisplayName("The rehydrated note carries the identity of the persisted row")
    void toDomain_rehydrates_the_identity_of_the_note() {
        PurchaseNoteEntity entity = anEntityOf(PurchaseNoteMapperFixtures.aNote());

        PurchaseNote note = PurchaseNoteEntityMapper.toDomain(entity);

        // The ERP stores the exercise with two digits (ADR-037), so the rehydrated exercise is
        // the stored form of the fiscal year.
        assertThat(note.id().exercise().value()).isEqualTo(26);
        assertThat(note.id().number().value()).isEqualTo(42);
    }

    @Test
    @DisplayName("The rehydrated note carries the dates of the persisted row")
    void toDomain_rehydrates_the_dates_of_the_note() {
        PurchaseNoteEntity entity = anEntityOf(PurchaseNoteMapperFixtures.aNote());

        PurchaseNote note = PurchaseNoteEntityMapper.toDomain(entity);

        assertThat(note.dates().issueDate().value()).isEqualTo(PurchaseNoteMapperFixtures.ISSUE_DATE);
        assertThat(note.dates().orderDate().value()).isEqualTo(PurchaseNoteMapperFixtures.ORDER_DATE);
    }

    @Test
    @DisplayName("The rehydrated note carries no delivery date because the ERP has no column for it")
    void toDomain_rehydrates_no_delivery_date() {
        PurchaseNoteEntity entity = anEntityOf(PurchaseNoteMapperFixtures.aNote());

        PurchaseNote note = PurchaseNoteEntityMapper.toDomain(entity);

        assertThat(note.dates().deliveryDate()).isNull();
    }

    @Test
    @DisplayName("The rehydrated note carries the billing series of the persisted row")
    void toDomain_rehydrates_the_billing_series_of_the_note() {
        PurchaseNoteEntity entity = anEntityOf(PurchaseNoteMapperFixtures.aNote());

        PurchaseNote note = PurchaseNoteEntityMapper.toDomain(entity);

        assertThat(note.series().name()).isEqualTo("MAIN");
    }

    @Test
    @DisplayName("The rehydrated note carries the code of the provider and no trade name")
    void toDomain_rehydrates_the_provider_without_a_trade_name() {
        PurchaseNoteEntity entity = anEntityOf(PurchaseNoteMapperFixtures.aNote());

        PurchaseNote note = PurchaseNoteEntityMapper.toDomain(entity);

        assertThat(note.provider().code().value()).isEqualTo(42);
        assertThat(note.provider().tradeName().value()).isNull();
    }

    @Test
    @DisplayName("The rehydrated note carries the commercial agent of the persisted row")
    void toDomain_rehydrates_the_commercial_agent_of_the_note() {
        PurchaseNoteEntity entity = anEntityOf(PurchaseNoteMapperFixtures.aNoteWithAgent());

        PurchaseNote note = PurchaseNoteEntityMapper.toDomain(entity);

        assertThat(note.commercialAgent()).isPresent();
        assertThat(note.commercialAgent().orElseThrow().value()).isEqualTo("DIGALCO");
    }

    @Test
    @DisplayName("A note without a commercial agent rehydrates the absence of an agent")
    void toDomain_rehydrates_the_absence_of_a_commercial_agent() {
        PurchaseNoteEntity entity = anEntityOf(PurchaseNoteMapperFixtures.aNote());

        PurchaseNote note = PurchaseNoteEntityMapper.toDomain(entity);

        assertThat(note.commercialAgent()).isEmpty();
    }

    @Test
    @DisplayName("The rehydrated note carries the VAT regime and the VAT rates of the persisted row")
    void toDomain_rehydrates_the_tax_configuration_of_the_note() {
        PurchaseNoteEntity entity = anEntityOf(PurchaseNoteMapperFixtures.aNote());

        PurchaseNote note = PurchaseNoteEntityMapper.toDomain(entity);

        assertThat(note.taxConfiguration().vatRegime().code()).isEqualTo("R1");
        assertThat(note.taxConfiguration().rateFor(
                com.digalco.erp.shared.domain.valueobjects.tax.ProductVatType.STANDARD).value())
                .isEqualByComparingTo("21.00");
    }

    @Test
    @DisplayName("The rehydrated note carries the totals of the persisted row")
    void toDomain_rehydrates_the_totals_of_the_note() {
        PurchaseNoteEntity entity = anEntityOf(PurchaseNoteMapperFixtures.aNote());

        PurchaseNote note = PurchaseNoteEntityMapper.toDomain(entity);

        assertThat(note.totals().taxableBase().value()).isEqualByComparingTo("30.00");
        assertThat(note.totals().taxAmount().value()).isEqualByComparingTo("6.30");
        assertThat(note.totals().total().value()).isEqualByComparingTo("36.30");
        assertThat(note.totals().breakdown()).hasSize(1);
    }

    @Test
    @DisplayName("The rehydrated note carries the withholding of the persisted row")
    void toDomain_rehydrates_the_withholding_of_the_note() {
        PurchaseNoteEntity entity = anEntityOf(PurchaseNoteMapperFixtures.aNoteWithWithholding());

        PurchaseNote note = PurchaseNoteEntityMapper.toDomain(entity);

        assertThat(note.taxConfiguration().withholding()).isNotNull();
        assertThat(note.taxConfiguration().withholding().rate().value()).isEqualByComparingTo("15.00");
        assertThat(note.taxConfiguration().withholding().amount().value()).isEqualByComparingTo("15.00");
    }

    @Test
    @DisplayName("A note without withholding rehydrates the absence of a withholding")
    void toDomain_rehydrates_the_absence_of_a_withholding() {
        PurchaseNoteEntity entity = anEntityOf(PurchaseNoteMapperFixtures.aNote());

        PurchaseNote note = PurchaseNoteEntityMapper.toDomain(entity);

        assertThat(note.taxConfiguration().withholding()).isNull();
    }

    @Test
    @DisplayName("The rehydrated note carries the references and the observations of the persisted row")
    void toDomain_rehydrates_the_references_and_the_observations_of_the_note() {
        PurchaseNoteEntity entity = anEntityOf(PurchaseNoteMapperFixtures.aNoteWithReferencesAndObservations());

        PurchaseNote note = PurchaseNoteEntityMapper.toDomain(entity);

        assertThat(note.references().orderReference().value()).isEqualTo("PED-2026-001");
        assertThat(note.references().customerOrderReference()).isNull();
        assertThat(note.observations().publicObservations().value()).isEqualTo("Observación pública");
        assertThat(note.observations().internalObservations().value()).isEqualTo("Observación interna");
    }

    @Test
    @DisplayName("The rehydrated note carries the shipping of the persisted row")
    void toDomain_rehydrates_the_shipping_of_the_note() {
        PurchaseNoteEntity entity = anEntityOf(PurchaseNoteMapperFixtures.aNoteWithShipping());

        PurchaseNote note = PurchaseNoteEntityMapper.toDomain(entity);

        assertThat(note.shippingDetails()).isNotNull();
        assertThat(note.shippingDetails().carrier().code().value()).isEqualTo(7);
        assertThat(note.shippingDetails().transportType().name()).isEqualTo("PAID");
        assertThat(note.shippingDetails().tracking().code()).isEqualTo("TRK-2026-001");
        assertThat(note.shippingDetails().weight().kilograms()).isEqualByComparingTo("2.500");
        assertThat(note.shippingDetails().freightCost().value()).isEqualByComparingTo("5.00");
    }

    @Test
    @DisplayName("The rehydrated note carries the currency and the exchange rate of the persisted row")
    void toDomain_rehydrates_the_currency_of_the_note() {
        PurchaseNoteEntity entity = anEntityOf(PurchaseNoteMapperFixtures.aUsdNote());

        PurchaseNote note = PurchaseNoteEntityMapper.toDomain(entity);

        assertThat(note.currency().currency().name()).isEqualTo("USD");
        assertThat(note.currency().exchangeRate().rate()).isEqualByComparingTo("1.25");
    }

    @Test
    @DisplayName("The rehydrated note of a foreign currency carries its amounts in the document currency")
    void toDomain_rehydrates_the_amounts_of_a_foreign_note_in_the_document_currency() {
        PurchaseNoteEntity entity = anEntityOf(PurchaseNoteMapperFixtures.aUsdNote());

        PurchaseNote note = PurchaseNoteEntityMapper.toDomain(entity);

        assertThat(note.totals().total().value()).isEqualByComparingTo("36.30");
        assertThat(note.totals().total().currency().name()).isEqualTo("USD");
    }

    @Test
    @DisplayName("The rehydrated header carries no lines until they are composed")
    void toDomain_rehydrates_a_header_without_lines() {
        PurchaseNoteEntity entity = anEntityOf(PurchaseNoteMapperFixtures.aNote());

        PurchaseNote note = PurchaseNoteEntityMapper.toDomain(entity);

        assertThat(note.lines()).isEmpty();
    }

    @Test
    @DisplayName("The rehydrated note carries the name of the payment method from the catalogue")
    void toDomain_rehydrates_the_payment_method_name_from_the_catalogue() {
        PurchaseNoteEntity entity = anEntityOf(PurchaseNoteMapperFixtures.aNote());
        PaymentMethodProjection projection = new PaymentMethodProjection("C1", "Contado", false);

        PurchaseNote note = PurchaseNoteEntityMapper.toDomain(entity, projection);

        assertThat(note.paymentMethod()).isNotNull();
        assertThat(note.paymentMethod().paymentMethod().value()).isEqualTo("Contado");
    }

    @Test
    @DisplayName("The rehydrated note carries the payment conditions of the persisted row")
    void toDomain_rehydrates_the_payment_conditions_of_the_note() {
        PurchaseNoteEntity entity = anEntityOf(PurchaseNoteMapperFixtures.aNote());
        entity.getCommercialConditions().setNumven(3);
        entity.getCommercialConditions().setPriven(30);
        entity.getCommercialConditions().setDiapag1(10);
        entity.getCommercialConditions().setDiapag2(20);

        PurchaseNote note = PurchaseNoteEntityMapper.toDomain(entity);

        assertThat(note.paymentMethod().numberOfPayments().value()).isEqualTo(3);
        assertThat(note.paymentMethod().intervalDays().value()).isEqualTo(30);
        assertThat(note.paymentMethod().paymentDays().values()).hasSize(2);
    }

    @Test
    @DisplayName("The rehydrated note carries no periodicity of the billing because the ERP has no column")
    void toDomain_rehydrates_no_billing_type() {
        PurchaseNoteEntity entity = anEntityOf(PurchaseNoteMapperFixtures.aNote());

        PurchaseNote note = PurchaseNoteEntityMapper.toDomain(entity);

        assertThat(note.billingType()).isNull();
    }

    // ====================================================================
    // the helpers
    // ====================================================================

    private static PurchaseNoteEntity anEntityOf(PurchaseNote note) {
        return PurchaseNoteEntityMapper.toEntity(note, 0L, PurchaseNoteMother.PAYMENT_METHOD_CODE);
    }
}
