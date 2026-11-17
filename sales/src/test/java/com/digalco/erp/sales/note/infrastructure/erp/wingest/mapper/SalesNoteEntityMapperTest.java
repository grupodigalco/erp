package com.digalco.erp.sales.note.infrastructure.erp.wingest.mapper;

import com.digalco.erp.sales.note.domain.entities.SalesNote;
import com.digalco.erp.sales.note.domain.entities.SalesNoteLine;
import com.digalco.erp.shared.domain.valueobjects.billing.BillingSeries;
import com.digalco.erp.sales.note.domain.valueobjects.Carrier;
import com.digalco.erp.sales.note.domain.valueobjects.DocumentCurrency;
import com.digalco.erp.sales.note.domain.valueobjects.DocumentDates;
import com.digalco.erp.sales.note.domain.valueobjects.DocumentObservations;
import com.digalco.erp.sales.note.domain.valueobjects.DocumentTotals;
import com.digalco.erp.sales.note.domain.valueobjects.DocumentVatRates;
import com.digalco.erp.sales.note.domain.valueobjects.LineCommercialPricing;
import com.digalco.erp.shared.domain.valueobjects.line.LineDescription;
import com.digalco.erp.sales.note.domain.valueobjects.LineDiscount;
import com.digalco.erp.sales.note.domain.valueobjects.LineHierarchy;
import com.digalco.erp.shared.domain.valueobjects.line.LineNumber;
import com.digalco.erp.sales.note.domain.valueobjects.LineTaxInfo;
import com.digalco.erp.shared.domain.valueobjects.fiscal.NoteNumber;
import com.digalco.erp.sales.note.domain.valueobjects.NoteReference;
import com.digalco.erp.sales.note.domain.valueobjects.ObservationText;
import com.digalco.erp.sales.note.domain.valueobjects.PackageCount;
import com.digalco.erp.shared.domain.valueobjects.quantity.Quantity;
import com.digalco.erp.sales.note.domain.valueobjects.References;
import com.digalco.erp.sales.note.domain.valueobjects.SalesCustomer;
import com.digalco.erp.sales.note.domain.valueobjects.SalesNoteId;
import com.digalco.erp.sales.note.domain.valueobjects.ShippingDetails;
import com.digalco.erp.sales.note.domain.valueobjects.TaxConfiguration;
import com.digalco.erp.sales.note.domain.valueobjects.Tracking;
import com.digalco.erp.sales.note.domain.valueobjects.VatBreakdownLine;
import com.digalco.erp.sales.note.domain.valueobjects.VatExemption;
import com.digalco.erp.sales.note.domain.valueobjects.VatRate;
import com.digalco.erp.sales.note.domain.valueobjects.WarrantyCoverage;
import com.digalco.erp.sales.note.domain.valueobjects.Weight;
import com.digalco.erp.sales.note.domain.valueobjects.Withholding;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.entity.SalesNoteEntity;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.entity.SalesNoteEntityId;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.mapper.commercial.SalesNoteCommercialConditionsMapper;
import com.digalco.erp.shared.application.projection.PaymentMethodProjection;
import com.digalco.erp.shared.application.projection.PostalCodeProjection;
import com.digalco.erp.shared.domain.valueobjects.address.Address;
import com.digalco.erp.shared.domain.valueobjects.fiscal.Exercise;
import com.digalco.erp.shared.domain.valueobjects.identity.Code;
import com.digalco.erp.shared.domain.valueobjects.identity.ProductSku;
import com.digalco.erp.shared.domain.valueobjects.money.Amount;
import com.digalco.erp.shared.infrastructure.erp.wingest.mapping.WingestDateTranslator;
import com.digalco.erp.shared.domain.valueobjects.money.Currency;
import com.digalco.erp.shared.domain.valueobjects.name.AgentName;
import com.digalco.erp.shared.domain.valueobjects.name.TradeName;
import com.digalco.erp.shared.domain.valueobjects.payment.BillingType;
import com.digalco.erp.shared.domain.valueobjects.payment.NumberOfPayments;
import com.digalco.erp.shared.domain.valueobjects.payment.PaymentDays;
import com.digalco.erp.shared.domain.valueobjects.payment.PaymentIntervalDays;
import com.digalco.erp.shared.domain.valueobjects.payment.PaymentMethod;
import com.digalco.erp.shared.domain.valueobjects.payment.PaymentMethodName;
import com.digalco.erp.shared.domain.valueobjects.shipping.ShippingServiceName;
import com.digalco.erp.shared.domain.valueobjects.shipping.TransportType;
import com.digalco.erp.shared.domain.valueobjects.tax.ProductVatType;
import com.digalco.erp.shared.domain.valueobjects.tax.VatRegime;
import com.digalco.erp.shared.domain.valueobjects.tax.WithholdingRate;
import com.digalco.erp.shared.domain.valueobjects.temporal.Date;
import com.digalco.erp.shared.infrastructure.erp.wingest.commercial.WingestAgentCode;
import com.digalco.erp.shared.infrastructure.erp.wingest.currency.CurrencyColumnCodes;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("SalesNoteEntityMapper (root facade: header albfacca <-> SalesNote aggregate)")
class SalesNoteEntityMapperTest {

    private static final LocalDate ISSUE_DATE = LocalDate.of(2026, 3, 10);
    private static final LocalDate DELIVERY_DATE = LocalDate.of(2026, 3, 12);
    private static final LocalDate ORDER_DATE = LocalDate.of(2026, 3, 1);

    private static final int EXERCISE = 2026;

    // Wingest stores the fiscal year in a two digit column, so the persisted exercise is the
    // two digit form of the domain exercise (ADR-037).
    private static final int STORED_EXERCISE = 26;
    private static final int NOTE_NUMBER = 100;
    private static final int CUSTOMER_CODE = 42;
    private static final int CARRIER_CODE = 7;

    // 2026-03-10 belongs to the ISO week 11 and 2026-03-01 to the ISO week 9.
    private static final int ISSUE_ISO_WEEK = 11;
    private static final int ORDER_ISO_WEEK = 9;

    // The sale identifier is allocated by the counter service and handed to the mapper, which
    // writes it into the audit block of the header.
    private static final long ID_VENTA = 12345L;

    private static final String FORPAG_CODE = "30";
    private static final String USER_CODE = "TML";
    private static final String CHANNEL = "B";
    private static final String COMMUNICATION_FLAG = "0";

    // The updated version of the note: a second delivery of the same header.
    private static final LocalDate UPDATED_ISSUE_DATE = LocalDate.of(2026, 4, 5);
    private static final LocalDate UPDATED_DELIVERY_DATE = LocalDate.of(2026, 4, 7);
    private static final LocalDate UPDATED_ORDER_DATE = LocalDate.of(2026, 4, 1);
    private static final int UPDATED_CARRIER_CODE = 9;

    // 2026-04-05 is a Sunday, so it belongs to the ISO week 14.
    private static final int UPDATED_ISSUE_ISO_WEEK = 14;

    // ====================================================================
    // toEntity: natural key and identification
    // ====================================================================

    @Nested
    @DisplayName("toEntity: natural key and identification")
    class ToEntityIdentification {

        @Test
        @DisplayName("the natural key writes CAN 'B', the exercise and the note number")
        void toEntity_writes_the_natural_key() {
            SalesNoteEntity entity = SalesNoteEntityMapper.toEntity(aEuroNote(), ID_VENTA);

            assertThat(entity.getId().getCan()).isEqualTo(CHANNEL);
            assertThat(entity.getId().getEjealb()).isEqualTo(STORED_EXERCISE);
            assertThat(entity.getId().getNumalb()).isEqualTo(NOTE_NUMBER);
        }

        @Test
        @DisplayName("CODCLI writes the customer code and SERFAC the billing series")
        void toEntity_writes_the_customer_code_and_the_series() {
            SalesNoteEntity entity = SalesNoteEntityMapper.toEntity(aEuroNote(), ID_VENTA);

            assertThat(entity.getIdentification().getCodcli()).isEqualTo(CUSTOMER_CODE);
            assertThat(entity.getIdentification().getSerfac())
                    .isEqualTo(1);
        }

        @Test
        @DisplayName("SERFAC writes the code of the rectifying series")
        void toEntity_writes_the_rectifying_series_code() {
            SalesNote note = aEuroNote(BillingSeries.RECTIFYING);
            SalesNoteEntity entity = SalesNoteEntityMapper.toEntity(note, ID_VENTA);

            assertThat(entity.getIdentification().getSerfac())
                    .isEqualTo(2);
        }
    }

    // ====================================================================
    // toEntity: the adapter defaults
    // ====================================================================

    @Nested
    @DisplayName("toEntity: adapter defaults")
    class ToEntityDefaults {

        @Test
        @DisplayName("CODUSU and USUARIO write 'TML'")
        void toEntity_writes_the_user_code() {
            SalesNoteEntity entity = SalesNoteEntityMapper.toEntity(aEuroNote(), ID_VENTA);

            assertThat(entity.getAudit().getCodusu()).isEqualTo(USER_CODE);
            assertThat(entity.getAudit().getUsuario()).isEqualTo(USER_CODE);
        }

        @Test
        @DisplayName("CODOPE writes the fixed operator code 0")
        void toEntity_writes_the_operator_code() {
            SalesNoteEntity entity = SalesNoteEntityMapper.toEntity(aEuroNote(), ID_VENTA);

            // The expected value is read from the declared default and pinned at the same time:
            // the first assertion proves the mapper writes the default, the second fails if the
            // default itself drifts away from the value Wingest expects.
            assertThat(entity.getAudit().getCodope())
                    .isEqualTo(SalesNoteDefaults.OPERATOR_CODE)
                    .isZero();
        }

        @Test
        @DisplayName("CODREP writes the NONE code 4 when the note carries no commercial agent")
        void toEntity_writes_the_none_code_without_a_commercial_agent() {
            SalesNoteEntity entity = SalesNoteEntityMapper.toEntity(aEuroNote(), ID_VENTA);

            assertThat(entity.getCommercialConditions().getCodrep())
                    .isEqualTo(WingestAgentCode.NONE.code());
        }

        @Test
        @DisplayName("COMUNICA writes the fixed communication flag '0'")
        void toEntity_writes_the_communication_flag() {
            SalesNoteEntity entity = SalesNoteEntityMapper.toEntity(aEuroNote(), ID_VENTA);

            assertThat(entity.getAudit().getComunica()).isEqualTo(COMMUNICATION_FLAG);
        }

        @Test
        @DisplayName("IDVENTA writes the sale identifier the mapper receives")
        void toEntity_writes_the_received_sale_identifier() {
            SalesNoteEntity entity = SalesNoteEntityMapper.toEntity(aEuroNote(), ID_VENTA);

            assertThat(entity.getAudit().getIdventa()).isEqualTo(ID_VENTA);
        }

        @Test
        @DisplayName("IMPPORMAN writes true")
        void toEntity_writes_true_impporman() {
            SalesNoteEntity entity = SalesNoteEntityMapper.toEntity(aEuroNote(), ID_VENTA);

            assertThat(entity.getAudit().isImpporman()).isTrue();
        }

        @Test
        @DisplayName("EJEFAC and NUMFAC write 0 — a new note is not invoiced")
        void toEntity_writes_zero_invoice_columns() {
            SalesNoteEntity entity = SalesNoteEntityMapper.toEntity(aEuroNote(), ID_VENTA);

            assertThat(entity.getBilling().getEjefac()).isZero();
            assertThat(entity.getBilling().getNumfac()).isZero();
        }

        @Test
        @DisplayName("TARCLI and IVAOBS write the documented empty defaults")
        void toEntity_writes_the_empty_commercial_defaults() {
            SalesNoteEntity entity = SalesNoteEntityMapper.toEntity(aEuroNote(), ID_VENTA);

            assertThat(entity.getCommercialConditions().getTarcli()).isZero();
            assertThat(entity.getTaxConfiguration().getIvaobs()).isEmpty();
        }
    }

    // ====================================================================
    // toEntity: audit columns
    // ====================================================================

    @Nested
    @DisplayName("toEntity: audit columns")
    class ToEntityAudit {

        @Test
        @DisplayName("SEMANA writes the ISO week of the issue date")
        void toEntity_writes_the_iso_week_of_the_issue_date() {
            SalesNoteEntity entity = SalesNoteEntityMapper.toEntity(aEuroNote(), ID_VENTA);

            assertThat(entity.getAudit().getSemana()).isEqualTo(ISSUE_ISO_WEEK);
        }

        @Test
        @DisplayName("SEMANA falls back to the ISO week of the order date when there is no issue date")
        void toEntity_falls_back_to_the_order_date_week() {
            SalesNoteEntity entity = SalesNoteEntityMapper.toEntity(aEuroNoteWithoutIssueDate(), ID_VENTA);

            assertThat(entity.getAudit().getSemana()).isEqualTo(ORDER_ISO_WEEK);
        }

        @Test
        @DisplayName("WEBNUM writes the numeric web order reference")
        void toEntity_writes_the_numeric_web_order_reference() {
            SalesNoteEntity entity = SalesNoteEntityMapper.toEntity(aEuroNote(), ID_VENTA);

            assertThat(entity.getAudit().getWebnum()).isEqualTo(12345L);
        }

        @Test
        @DisplayName("WEBNUM writes 0 when the web order reference is absent")
        void toEntity_writes_zero_web_number_without_reference() {
            SalesNoteEntity entity = SalesNoteEntityMapper.toEntity(aEuroNoteWithoutWebReference(), ID_VENTA);

            assertThat(entity.getAudit().getWebnum()).isZero();
        }

        @Test
        @DisplayName("WEBNUM writes 0 when the web order reference is not numeric")
        void toEntity_writes_zero_web_number_for_a_non_numeric_reference() {
            SalesNoteEntity entity = SalesNoteEntityMapper.toEntity(aEuroNoteWithWebReference("WEB-123"), ID_VENTA);

            assertThat(entity.getAudit().getWebnum()).isZero();
        }
    }

    // ====================================================================
    // toEntity: dates
    // ====================================================================

    @Nested
    @DisplayName("toEntity: dates")
    class ToEntityDates {

        @Test
        @DisplayName("the three dates widen to LocalDateTime at the start of the day")
        void toEntity_widens_the_dates_to_start_of_day() {
            SalesNoteEntity entity = SalesNoteEntityMapper.toEntity(aEuroNote(), ID_VENTA);

            assertThat(entity.getDates().getFecalb()).isEqualTo(WingestDateTranslator.toColumn(ISSUE_DATE));
            assertThat(entity.getDates().getFecent()).isEqualTo(WingestDateTranslator.toColumn(DELIVERY_DATE));
            assertThat(entity.getDates().getFecped()).isEqualTo(WingestDateTranslator.toColumn(ORDER_DATE));
        }

        @Test
        @DisplayName("FECALB falls back to the order date when there is no issue date")
        void toEntity_falls_back_to_the_order_date_for_the_issue_date() {
            SalesNoteEntity entity = SalesNoteEntityMapper.toEntity(aEuroNoteWithoutIssueDate(), ID_VENTA);

            assertThat(entity.getDates().getFecalb()).isEqualTo(WingestDateTranslator.toColumn(ORDER_DATE));
        }

        @Test
        @DisplayName("FECENT falls back to the order date when there is no delivery date")
        void toEntity_falls_back_to_the_order_date_for_the_delivery_date() {
            SalesNoteEntity entity = SalesNoteEntityMapper.toEntity(aEuroNoteWithoutDeliveryDate(), ID_VENTA);

            assertThat(entity.getDates().getFecent()).isEqualTo(WingestDateTranslator.toColumn(ORDER_DATE));
        }
    }

    // ====================================================================
    // toEntity: commercial conditions
    // ====================================================================

    @Nested
    @DisplayName("toEntity: commercial conditions")
    class ToEntityCommercialConditions {

        @Test
        @DisplayName("FORPAG writes the payment method code resolved by the caller")
        void toEntity_writes_the_resolved_payment_method_code() {
            SalesNoteEntity entity = SalesNoteEntityMapper.toEntity(aEuroNote(), FORPAG_CODE, ID_VENTA);

            assertThat(entity.getCommercialConditions().getForpag()).isEqualTo(FORPAG_CODE);
        }

        @Test
        @DisplayName("FORPAG writes an empty code when the caller resolves none")
        void toEntity_writes_an_empty_payment_method_code_by_default() {
            SalesNoteEntity entity = SalesNoteEntityMapper.toEntity(aEuroNote(), ID_VENTA);

            assertThat(entity.getCommercialConditions().getForpag()).isEmpty();
        }

        @Test
        @DisplayName("TIPFAC writes the Wingest code of the billing type")
        void toEntity_writes_the_billing_type_code() {
            SalesNoteEntity entity = SalesNoteEntityMapper.toEntity(aEuroNote(), ID_VENTA);

            assertThat(entity.getCommercialConditions().getTipfac()).isEqualTo("ME");
        }

        @Test
        @DisplayName("NUMPAG, PRIPAG, ENTPAG and DIAPAG1/2 write the payment method")
        void toEntity_writes_the_payment_method_columns() {
            SalesNoteEntity entity = SalesNoteEntityMapper.toEntity(aEuroNote(), ID_VENTA);

            assertThat(entity.getCommercialConditions().getNumpag()).isEqualTo(2);
            assertThat(entity.getCommercialConditions().getPripag()).isEqualTo(30);
            assertThat(entity.getCommercialConditions().getEntpag()).isEqualTo(30);
            assertThat(entity.getCommercialConditions().getDiapag1()).isEqualTo(10);
            assertThat(entity.getCommercialConditions().getDiapag2()).isEqualTo(20);
        }
    }

    // ====================================================================
    // toEntity: VAT tramos
    // ====================================================================

    @Nested
    @DisplayName("toEntity: VAT tramos")
    class ToEntityVatTramos {

        @Test
        @DisplayName("TPCIVA1..5 write the tax rate of the category of every tramo")
        void toEntity_writes_the_tax_rate_of_every_tramo() {
            SalesNoteEntity entity = SalesNoteEntityMapper.toEntity(aEuroNote(), ID_VENTA);

            assertThat(entity.getTaxConfiguration().getTpciva1()).isEqualByComparingTo("21.000");
            assertThat(entity.getTaxConfiguration().getTpciva2()).isEqualByComparingTo("10.000");
            assertThat(entity.getTaxConfiguration().getTpciva3()).isEqualByComparingTo("0.000");
            assertThat(entity.getTaxConfiguration().getTpciva4()).isEqualByComparingTo("0.000");
            assertThat(entity.getTaxConfiguration().getTpciva5()).isEqualByComparingTo("0.000");
        }

        @Test
        @DisplayName("TPCREC1..5 write zero — the domain does not model the equivalence surcharge")
        void toEntity_writes_zero_equivalence_surcharge_rates() {
            SalesNoteEntity entity = SalesNoteEntityMapper.toEntity(aEuroNote(), ID_VENTA);

            assertThat(entity.getTaxConfiguration().getTpcrec1()).isEqualByComparingTo("0.000");
            assertThat(entity.getTaxConfiguration().getTpcrec2()).isEqualByComparingTo("0.000");
            assertThat(entity.getTaxConfiguration().getTpcrec3()).isEqualByComparingTo("0.000");
            assertThat(entity.getTaxConfiguration().getTpcrec4()).isEqualByComparingTo("0.000");
            assertThat(entity.getTaxConfiguration().getTpcrec5()).isEqualByComparingTo("0.000");
        }

        @Test
        @DisplayName("ESIMPBAS1..4 write false — the exemption is a document property")
        void toEntity_writes_false_exempt_bases() {
            SalesNoteEntity entity = SalesNoteEntityMapper.toEntity(aEuroNote(), ID_VENTA);

            assertThat(entity.getTaxConfiguration().isEsimpbas1()).isFalse();
            assertThat(entity.getTaxConfiguration().isEsimpbas2()).isFalse();
            assertThat(entity.getTaxConfiguration().isEsimpbas3()).isFalse();
            assertThat(entity.getTaxConfiguration().isEsimpbas4()).isFalse();
        }

        @Test
        @DisplayName("IMPBAS1..5 aggregate the taxable base of every tramo")
        void toEntity_aggregates_the_taxable_base_per_tramo() {
            SalesNoteEntity entity = SalesNoteEntityMapper.toEntity(aEuroNote(), ID_VENTA);

            assertThat(entity.getTotals().getImpbas1()).isEqualByComparingTo("100.000000");
            assertThat(entity.getTotals().getImpbas2()).isEqualByComparingTo("100.000000");
            assertThat(entity.getTotals().getImpbas3()).isEqualByComparingTo("0.000000");
            assertThat(entity.getTotals().getImpbas4()).isEqualByComparingTo("0.000000");
            assertThat(entity.getTotals().getImpbas5()).isEqualByComparingTo("0.000000");
        }

        @Test
        @DisplayName("IMPIVA1..5 aggregate the tax amount of every tramo")
        void toEntity_aggregates_the_tax_amount_per_tramo() {
            SalesNoteEntity entity = SalesNoteEntityMapper.toEntity(aEuroNote(), ID_VENTA);

            assertThat(entity.getTotals().getImpiva1()).isEqualByComparingTo("21.000000");
            assertThat(entity.getTotals().getImpiva2()).isEqualByComparingTo("10.000000");
            assertThat(entity.getTotals().getImpiva3()).isEqualByComparingTo("0.000000");
            assertThat(entity.getTotals().getImpiva4()).isEqualByComparingTo("0.000000");
            assertThat(entity.getTotals().getImpiva5()).isEqualByComparingTo("0.000000");
        }

        @Test
        @DisplayName("IMPREC1..5 write zero")
        void toEntity_writes_zero_equivalence_surcharge_amounts() {
            SalesNoteEntity entity = SalesNoteEntityMapper.toEntity(aEuroNote(), ID_VENTA);

            assertThat(entity.getTotals().getImprec1()).isEqualByComparingTo("0.000000");
            assertThat(entity.getTotals().getImprec2()).isEqualByComparingTo("0.000000");
            assertThat(entity.getTotals().getImprec3()).isEqualByComparingTo("0.000000");
            assertThat(entity.getTotals().getImprec4()).isEqualByComparingTo("0.000000");
            assertThat(entity.getTotals().getImprec5()).isEqualByComparingTo("0.000000");
        }
    }

    // ====================================================================
    // toEntity: totals
    // ====================================================================

    @Nested
    @DisplayName("toEntity: totals")
    class ToEntityTotals {

        @Test
        @DisplayName("NETO, TOTCOS and TOTFAC write the taxable base, the derived cost and the total")
        void toEntity_writes_the_header_totals() {
            SalesNoteEntity entity = SalesNoteEntityMapper.toEntity(aEuroNote(), ID_VENTA);

            assertThat(entity.getTotals().getNeto()).isEqualByComparingTo("200.000000");
            assertThat(entity.getTotals().getTotcos()).isEqualByComparingTo("120.000000");
            assertThat(entity.getTotals().getTotfac()).isEqualByComparingTo("231.000000");
        }

        @Test
        @DisplayName("the amounts are written with the column scale of 6 decimals")
        void toEntity_writes_the_amounts_with_the_column_scale() {
            SalesNoteEntity entity = SalesNoteEntityMapper.toEntity(aEuroNote(), ID_VENTA);

            assertThat(entity.getTotals().getNeto().scale()).isEqualTo(6);
            assertThat(entity.getTotals().getTotfac().scale()).isEqualTo(6);
        }

        @Test
        @DisplayName("IMPDESPRO writes zero")
        void toEntity_writes_zero_discount_amount() {
            SalesNoteEntity entity = SalesNoteEntityMapper.toEntity(aEuroNote(), ID_VENTA);

            assertThat(entity.getTotals().getImpdespro()).isEqualByComparingTo("0.000000");
        }

        @Test
        @DisplayName("TANIRPF, IMPBASIRPF and IMPIRPF write the withholding")
        void toEntity_writes_the_withholding() {
            SalesNoteEntity entity = SalesNoteEntityMapper.toEntity(aEuroNoteWithWithholding(), ID_VENTA);

            assertThat(entity.getTotals().getTanirpf()).isEqualByComparingTo("15.00");
            assertThat(entity.getTotals().getImpbasirpf()).isEqualByComparingTo("200.000000");
            assertThat(entity.getTotals().getImpirpf()).isEqualByComparingTo("30.000000");
        }

        @Test
        @DisplayName("TANIRPF, IMPBASIRPF and IMPIRPF write zero when there is no withholding")
        void toEntity_writes_zero_withholding_without_withholding() {
            SalesNoteEntity entity = SalesNoteEntityMapper.toEntity(aEuroNote(), ID_VENTA);

            assertThat(entity.getTotals().getTanirpf()).isEqualByComparingTo("0.00");
            assertThat(entity.getTotals().getImpbasirpf()).isEqualByComparingTo("0.000000");
            assertThat(entity.getTotals().getImpirpf()).isEqualByComparingTo("0.000000");
        }
    }

    // ====================================================================
    // toEntity: foreign currency
    // ====================================================================

    @Nested
    @DisplayName("toEntity: foreign currency")
    class ToEntityForeignCurrency {

        @Test
        @DisplayName("a EUR note writes zero, never null, in every *div column")
        void toEntity_writes_zero_in_every_div_column_for_a_euro_note() {
            SalesNoteEntity entity = SalesNoteEntityMapper.toEntity(aEuroNote(), ID_VENTA);

            assertThat(entity.getForeignCurrency().getTotdiv()).isEqualByComparingTo("0.000000");
            assertThat(entity.getForeignCurrency().getGasfindiv()).isEqualByComparingTo("0.000000");
            assertThat(entity.getForeignCurrency().getPunverdiv()).isEqualByComparingTo("0.000000");
            assertThat(entity.getForeignCurrency().getImpirpfdiv()).isEqualByComparingTo("0.000000");
            assertThat(entity.getForeignCurrency().getIbirpfdiv()).isEqualByComparingTo("0.000000");
            assertThat(entity.getForeignCurrency().getImpbas1div()).isEqualByComparingTo("0.000000");
            assertThat(entity.getForeignCurrency().getImpbas2div()).isEqualByComparingTo("0.000000");
            assertThat(entity.getForeignCurrency().getImpbas3div()).isEqualByComparingTo("0.000000");
            assertThat(entity.getForeignCurrency().getImpbas4div()).isEqualByComparingTo("0.000000");
            assertThat(entity.getForeignCurrency().getImpbas5div()).isEqualByComparingTo("0.000000");
            assertThat(entity.getForeignCurrency().getImpiva1div()).isEqualByComparingTo("0.000000");
            assertThat(entity.getForeignCurrency().getImpiva2div()).isEqualByComparingTo("0.000000");
            assertThat(entity.getForeignCurrency().getImpiva3div()).isEqualByComparingTo("0.000000");
            assertThat(entity.getForeignCurrency().getImpiva4div()).isEqualByComparingTo("0.000000");
            assertThat(entity.getForeignCurrency().getImpiva5div()).isEqualByComparingTo("0.000000");
            assertThat(entity.getForeignCurrency().getImprec1div()).isEqualByComparingTo("0.000000");
            assertThat(entity.getForeignCurrency().getImprec2div()).isEqualByComparingTo("0.000000");
            assertThat(entity.getForeignCurrency().getImprec3div()).isEqualByComparingTo("0.000000");
            assertThat(entity.getForeignCurrency().getImprec4div()).isEqualByComparingTo("0.000000");
            assertThat(entity.getForeignCurrency().getImprec5div()).isEqualByComparingTo("0.000000");
            assertThat(entity.getForeignCurrency().getDesprodiv()).isEqualByComparingTo("0.000000");
            assertThat(entity.getForeignCurrency().getImppordiv()).isEqualByComparingTo("0.000000");
        }

        @Test
        @DisplayName("a USD note writes the document amounts in the *div columns")
        void toEntity_writes_the_document_amounts_in_the_div_columns() {
            SalesNoteEntity entity = SalesNoteEntityMapper.toEntity(aUsdNote(), ID_VENTA);

            assertThat(entity.getForeignCurrency().getTotdiv()).isEqualByComparingTo("233.750000");
            assertThat(entity.getForeignCurrency().getImpbas1div()).isEqualByComparingTo("125.000000");
            assertThat(entity.getForeignCurrency().getImpbas2div()).isEqualByComparingTo("75.000000");
            assertThat(entity.getForeignCurrency().getImpiva1div()).isEqualByComparingTo("26.250000");
            assertThat(entity.getForeignCurrency().getImpiva2div()).isEqualByComparingTo("7.500000");
            assertThat(entity.getForeignCurrency().getPunverdiv()).isEqualByComparingTo("0.000000");
            assertThat(entity.getForeignCurrency().getImprec1div()).isEqualByComparingTo("0.000000");
        }

        @Test
        @DisplayName("PUNVERDIV writes zero — the exchange rate travels in ULTVAL, not in the amount column")
        void toEntity_writes_zero_punverdiv() {
            SalesNoteEntity entity = SalesNoteEntityMapper.toEntity(aUsdNote(), ID_VENTA);

            assertThat(entity.getForeignCurrency().getPunverdiv()).isEqualByComparingTo("0.000000");
            assertThat(entity.getTaxConfiguration().getUltval()).isEqualByComparingTo("1.25");
        }

        @Test
        @DisplayName("a USD note writes the base currency amounts in the non-div columns")
        void toEntity_writes_the_base_currency_amounts_in_the_non_div_columns() {
            SalesNoteEntity entity = SalesNoteEntityMapper.toEntity(aUsdNote(), ID_VENTA);

            assertThat(entity.getTotals().getNeto()).isEqualByComparingTo("160.000000");
            assertThat(entity.getTotals().getImpbas1()).isEqualByComparingTo("100.000000");
            assertThat(entity.getTotals().getImpbas2()).isEqualByComparingTo("60.000000");
            assertThat(entity.getTotals().getImpiva1()).isEqualByComparingTo("21.000000");
            assertThat(entity.getTotals().getImpiva2()).isEqualByComparingTo("6.000000");
            assertThat(entity.getTotals().getTotfac()).isEqualByComparingTo("187.000000");
        }

        @Test
        @DisplayName("CODDIV writes the Wingest currency code and ULTVAL the exchange rate")
        void toEntity_writes_the_currency_code_and_the_exchange_rate() {
            SalesNoteEntity entity = SalesNoteEntityMapper.toEntity(aUsdNote(), ID_VENTA);

            assertThat(entity.getTaxConfiguration().getCoddiv()).isEqualTo(CurrencyColumnCodes.USD_CODE);
            assertThat(entity.getTaxConfiguration().getUltval()).isEqualByComparingTo("1.25");
        }

        @Test
        @DisplayName("a EUR note writes the empty currency sentinel")
        void toEntity_writes_the_empty_currency_sentinel_for_a_euro_note() {
            SalesNoteEntity entity = SalesNoteEntityMapper.toEntity(aEuroNote(), ID_VENTA);

            assertThat(entity.getTaxConfiguration().getCoddiv()).isEqualTo(CurrencyColumnCodes.EMPTY_SENTINEL);
        }
    }

    // ====================================================================
    // toEntity: truncation and remaining columns
    // ====================================================================

    @Nested
    @DisplayName("toEntity: truncation and remaining columns")
    class ToEntityTruncation {

        @Test
        @DisplayName("SUPED truncates the order reference to 30 characters")
        void toEntity_truncates_the_order_reference() {
            SalesNoteEntity entity = SalesNoteEntityMapper.toEntity(aEuroNoteWithLongValues(), ID_VENTA);

            assertThat(entity.getReferences().getSuped())
                    .hasSize(30)
                    .isEqualTo("ORDER-REFERENCE-0123456789ABCD");
        }

        @Test
        @DisplayName("CODPOSENV truncates the delivery postal code to 10 characters")
        void to_entity_truncates_the_delivery_postal_code() {
            SalesNoteEntity entity = SalesNoteEntityMapper.toEntity(aEuroNoteWithLongValues(), ID_VENTA);

            assertThat(entity.getShipping().getCodposenv()).hasSize(10).isEqualTo("15010-1234");
        }

        @Test
        @DisplayName("TRACKING truncates the tracking code to 15 characters")
        void to_entity_truncates_the_tracking_code() {
            SalesNoteEntity entity = SalesNoteEntityMapper.toEntity(aEuroNoteWithLongValues(), ID_VENTA);

            assertThat(entity.getShipping().getTracking()).hasSize(15).isEqualTo("TRACKING-012345");
        }

        @Test
        @DisplayName("WEBTRACKING truncates the tracking URL to 50 characters")
        void to_entity_truncates_the_tracking_url() {
            SalesNoteEntity entity = SalesNoteEntityMapper.toEntity(aEuroNoteWithLongValues(), ID_VENTA);

            assertThat(entity.getShipping().getWebtracking()).hasSize(50);
        }

        @Test
        @DisplayName("TIPPOR holds the transport type and never exceeds its cap")
        void to_entity_writes_the_transport_type_within_its_cap() {
            SalesNoteEntity entity = SalesNoteEntityMapper.toEntity(aEuroNote(), ID_VENTA);

            assertThat(entity.getShipping().getTippor())
                    .isEqualTo(TransportType.PAID.name())
                    .hasSizeLessThanOrEqualTo(75);
        }

        @Test
        @DisplayName("OBSERVA and OBSINT write the public and internal observations")
        void to_entity_writes_the_observations() {
            SalesNoteEntity entity = SalesNoteEntityMapper.toEntity(aEuroNote(), ID_VENTA);

            assertThat(entity.getReferences().getObserva()).isEqualTo("public observation");
            assertThat(entity.getReferences().getObsint()).isEqualTo("internal observation");
        }

        @Test
        @DisplayName("ULTLIN writes the number of lines of the note")
        void to_entity_writes_the_line_count() {
            SalesNoteEntity entity = SalesNoteEntityMapper.toEntity(aEuroNote(), ID_VENTA);

            assertThat(entity.getReferences().getUltlin()).isEqualTo(2L);
        }

        @Test
        @DisplayName("the shipping group writes the carrier, the postal code and the weight")
        void to_entity_writes_the_shipping_columns() {
            SalesNoteEntity entity = SalesNoteEntityMapper.toEntity(aEuroNote(), ID_VENTA);

            assertThat(entity.getShipping().getCodtra()).isEqualTo(CARRIER_CODE);
            assertThat(entity.getShipping().getCodposenv()).isEqualTo("15010");
            assertThat(entity.getShipping().getTracking()).isEqualTo("TRK-123");
            assertThat(entity.getShipping().getWebtracking()).isEqualTo("https://tracking.example.com/1");
            assertThat(entity.getShipping().getPeso()).isEqualByComparingTo("2.500000");
            assertThat(entity.getShipping().getCodzonenv()).isEmpty();
            assertThat(entity.getShipping().getUsuprop()).isEmpty();
            assertThat(entity.getShipping().getFircli4()).isEmpty();
        }
    }

    // ====================================================================
    // toEntity: the commercial agent
    // ====================================================================

    @Nested
    @DisplayName("toEntity: the commercial agent")
    class ToEntityCommercialAgent {

        @Test
        @DisplayName("CODREP writes the code of the agent of the note")
        void toEntity_writes_the_code_of_the_agent_of_the_note() {
            SalesNoteEntity entity = SalesNoteEntityMapper.toEntity(aEuroNoteWithAgent("DIGALCO"), ID_VENTA);

            assertThat(entity.getCommercialConditions().getCodrep()).isEqualTo(102);
        }

        @Test
        @DisplayName("CODREP writes the NONE code 4 when the note carries no agent")
        void toEntity_writes_the_none_code_without_an_agent() {
            SalesNoteEntity entity = SalesNoteEntityMapper.toEntity(aEuroNote(), ID_VENTA);

            assertThat(entity.getCommercialConditions().getCodrep())
                    .isEqualTo(WingestAgentCode.NONE.code());
        }

        @Test
        @DisplayName("toDomainCommercialAgent returns the agent name of the header code")
        void to_domain_commercial_agent_returns_the_agent_of_the_header_code() {
            SalesNoteEntity entity = SalesNoteEntityMapper.toEntity(aEuroNoteWithAgent("DIGALCO"), ID_VENTA);

            assertThat(SalesNoteCommercialConditionsMapper.toDomainCommercialAgent(entity))
                    .contains(AgentName.create("DIGALCO"));
        }

        @Test
        @DisplayName("toDomainCommercialAgent is empty for the NONE code")
        void to_domain_commercial_agent_is_empty_for_the_none_code() {
            SalesNoteEntity entity = SalesNoteEntityMapper.toEntity(aEuroNote(), ID_VENTA);

            assertThat(SalesNoteCommercialConditionsMapper.toDomainCommercialAgent(entity)).isEmpty();
        }

        @Test
        @DisplayName("toDomainCommercialAgent is empty for a code outside the catalogue")
        void to_domain_commercial_agent_is_empty_for_an_unknown_code() {
            SalesNoteEntity entity = SalesNoteEntityMapper.toEntity(aEuroNote(), ID_VENTA);
            entity.getCommercialConditions().setCodrep(9999);

            assertThat(SalesNoteCommercialConditionsMapper.toDomainCommercialAgent(entity)).isEmpty();
        }
    }

    // ====================================================================
    // toEntity: the delivery postal code
    // ====================================================================

    @Nested
    @DisplayName("toEntity: the delivery postal code")
    class ToEntityPostalCode {

        private static final PostalCodeProjection POSTAL_CODE_PROJECTION =
                new PostalCodeProjection("08001", "Madrid", "Madrid", "España", "ES");

        @Test
        @DisplayName("CODPOSENV writes the canonical postal code of the projection")
        void to_entity_writes_the_canonical_postal_code_of_the_projection() {
            SalesNoteEntity entity = SalesNoteEntityMapper.toEntity(aEuroNote(),
                    (PaymentMethodProjection) null, POSTAL_CODE_PROJECTION, ID_VENTA);

            assertThat(entity.getShipping().getCodposenv())
                    .as("the catalogue owns the canonical form of the delivery postal code")
                    .isEqualTo("08001");
        }

        @Test
        @DisplayName("CODPOSENV writes the postal code of the domain when the catalogue resolves none")
        void to_entity_writes_the_domain_postal_code_without_a_projection() {
            SalesNoteEntity entity = SalesNoteEntityMapper.toEntity(aEuroNote(), ID_VENTA);

            assertThat(entity.getShipping().getCodposenv()).isEqualTo("15010");
        }

        @Test
        @DisplayName("the update writes the canonical postal code of the projection")
        void update_entity_writes_the_canonical_postal_code_of_the_projection() {
            SalesNoteEntity entity = aPersistedNote();

            SalesNoteEntityMapper.updateEntity(entity, anUpdatedEuroNote(),
                    (PaymentMethodProjection) null, POSTAL_CODE_PROJECTION);

            assertThat(entity.getShipping().getCodposenv()).isEqualTo("08001");
        }

        @Test
        @DisplayName("the update writes the postal code of the domain when the catalogue resolves none")
        void update_entity_writes_the_domain_postal_code_without_a_projection() {
            SalesNoteEntity entity = aPersistedNote();

            SalesNoteEntityMapper.updateEntity(entity, anUpdatedEuroNote(), FORPAG_CODE);

            assertThat(entity.getShipping().getCodposenv()).isEqualTo("28001");
        }
    }

    // ====================================================================
    // toDomain: the header rehydrated into the aggregate
    // ====================================================================

    @Nested
    @DisplayName("toDomain: the header rehydrated into the aggregate")
    class ToDomain {

        @Test
        @DisplayName("a null entity rehydrates to null")
        void to_domain_of_a_null_entity_is_null() {
            assertThat(SalesNoteEntityMapper.toDomain(null)).isNull();
        }

        @Test
        @DisplayName("the exercise, the series and the number are rehydrated")
        void to_domain_rehydrates_the_identification() {
            SalesNote note = SalesNoteEntityMapper.toDomain(SalesNoteEntityMapper.toEntity(aEuroNote(), ID_VENTA));

            assertThat(note.id().exercise().value()).isEqualTo(STORED_EXERCISE);
            assertThat(note.series()).isEqualTo(BillingSeries.MAIN);
            assertThat(note.id().number().value()).isEqualTo(NOTE_NUMBER);
        }

        @Test
        @DisplayName("the customer code is rehydrated")
        void to_domain_rehydrates_the_customer_code() {
            SalesNote note = SalesNoteEntityMapper.toDomain(SalesNoteEntityMapper.toEntity(aEuroNote(), ID_VENTA));

            assertThat(note.customer().code().value()).isEqualTo(CUSTOMER_CODE);
        }

        @Test
        @DisplayName("the three dates are rehydrated")
        void to_domain_rehydrates_the_dates() {
            SalesNote note = SalesNoteEntityMapper.toDomain(SalesNoteEntityMapper.toEntity(aEuroNote(), ID_VENTA));

            assertThat(note.dates().issueDate().value()).isEqualTo(ISSUE_DATE);
            assertThat(note.dates().deliveryDate().value()).isEqualTo(DELIVERY_DATE);
            assertThat(note.dates().orderDate().value()).isEqualTo(ORDER_DATE);
        }

        @Test
        @DisplayName("the order reference is rehydrated and the absent references stay absent")
        void to_domain_rehydrates_the_references() {
            SalesNote note = SalesNoteEntityMapper.toDomain(SalesNoteEntityMapper.toEntity(aEuroNote(), ID_VENTA));

            assertThat(note.references().orderReference().value()).isEqualTo("ORDER-1");
            assertThat(note.references().customerOrderReference()).isNull();
            assertThat(note.references().webOrderReference()).isNull();
        }

        @Test
        @DisplayName("the totals are rehydrated in the document currency")
        void to_domain_rehydrates_the_totals() {
            SalesNote note = SalesNoteEntityMapper.toDomain(SalesNoteEntityMapper.toEntity(aEuroNote(), ID_VENTA));

            assertThat(note.totals().taxableBase().value()).isEqualByComparingTo("200.00");
            assertThat(note.totals().taxAmount().value()).isEqualByComparingTo("31.00");
            assertThat(note.totals().withholdingAmount().value()).isEqualByComparingTo("0.00");
            assertThat(note.totals().total().value()).isEqualByComparingTo("231.00");
            assertThat(note.totals().taxableBase().currency()).isEqualTo(Currency.EUR);
        }

        @Test
        @DisplayName("the VAT breakdown is rehydrated with the very same categories")
        void to_domain_rehydrates_the_vat_breakdown() {
            SalesNote note = SalesNoteEntityMapper.toDomain(SalesNoteEntityMapper.toEntity(aEuroNote(), ID_VENTA));

            assertThat(note.totals().breakdown()).hasSize(2);
            assertThat(note.totals().breakdown().get(0).vatType()).isEqualTo(ProductVatType.STANDARD);
            assertThat(note.totals().breakdown().get(0).percentage().value()).isEqualByComparingTo("21.00");
            assertThat(note.totals().breakdown().get(0).taxableBase().value()).isEqualByComparingTo("100.00");
            assertThat(note.totals().breakdown().get(0).taxAmount().value()).isEqualByComparingTo("21.00");
            assertThat(note.totals().breakdown().get(1).vatType()).isEqualTo(ProductVatType.REDUCED);
            assertThat(note.totals().breakdown().get(1).percentage().value()).isEqualByComparingTo("10.00");
            assertThat(note.totals().breakdown().get(1).taxableBase().value()).isEqualByComparingTo("100.00");
            assertThat(note.totals().breakdown().get(1).taxAmount().value()).isEqualByComparingTo("10.00");
        }

        @Test
        @DisplayName("the tax configuration is rehydrated with the regime and the rates")
        void to_domain_rehydrates_the_tax_configuration() {
            SalesNote note = SalesNoteEntityMapper.toDomain(SalesNoteEntityMapper.toEntity(aEuroNote(), ID_VENTA));

            assertThat(note.taxConfiguration().vatRegime().code()).isEqualTo("RE");
            assertThat(note.taxConfiguration().rateFor(ProductVatType.STANDARD).value())
                    .isEqualByComparingTo("21.00");
            assertThat(note.taxConfiguration().rateFor(ProductVatType.REDUCED).value())
                    .isEqualByComparingTo("10.00");
        }

        @Test
        @DisplayName("the currency and the exchange rate are rehydrated")
        void to_domain_rehydrates_the_currency() {
            SalesNote note = SalesNoteEntityMapper.toDomain(SalesNoteEntityMapper.toEntity(aUsdNote(), ID_VENTA));

            assertThat(note.currency().currency()).isEqualTo(Currency.USD);
            assertThat(note.currency().exchangeRate().rate()).isEqualByComparingTo("1.25");
        }

        @Test
        @DisplayName("a USD note rehydrates its totals in the document currency")
        void to_domain_rehydrates_the_totals_in_the_document_currency() {
            SalesNote note = SalesNoteEntityMapper.toDomain(SalesNoteEntityMapper.toEntity(aUsdNote(), ID_VENTA));

            assertThat(note.totals().taxableBase().currency()).isEqualTo(Currency.USD);
            assertThat(note.totals().taxableBase().value()).isEqualByComparingTo("200.00");
            assertThat(note.totals().taxAmount().value()).isEqualByComparingTo("33.75");
            assertThat(note.totals().total().value()).isEqualByComparingTo("233.75");
        }

        @Test
        @DisplayName("the commercial agent is rehydrated from the header code")
        void to_domain_rehydrates_the_commercial_agent() {
            SalesNote note = SalesNoteEntityMapper.toDomain(
                    SalesNoteEntityMapper.toEntity(aEuroNoteWithAgent("DIGALCO"), ID_VENTA));

            assertThat(note.commercialAgent()).contains(AgentName.create("DIGALCO"));
        }

        @Test
        @DisplayName("the commercial agent stays absent when the header holds the NONE code")
        void to_domain_leaves_the_commercial_agent_absent_for_the_none_code() {
            SalesNote note = SalesNoteEntityMapper.toDomain(SalesNoteEntityMapper.toEntity(aEuroNote(), ID_VENTA));

            assertThat(note.commercialAgent()).isEmpty();
        }

        @Test
        @DisplayName("the shipping details are rehydrated")
        void to_domain_rehydrates_the_shipping_details() {
            SalesNote note = SalesNoteEntityMapper.toDomain(SalesNoteEntityMapper.toEntity(aEuroNote(), ID_VENTA));

            assertThat(note.shippingDetails().transportType()).isEqualTo(TransportType.PAID);
            assertThat(note.shippingDetails().carrier().code().value()).isEqualTo(CARRIER_CODE);
            assertThat(note.shippingDetails().tracking().code()).isEqualTo("TRK-123");
            assertThat(note.shippingDetails().weight().kilograms()).isEqualByComparingTo("2.500");
        }
    }

    @Nested
    @DisplayName("toDomain: the payment method rehydrated with and without the catalogue projection")
    class ToDomainPaymentMethod {

        private static final PaymentMethodProjection PAYMENT_METHOD_PROJECTION =
                new PaymentMethodProjection("00", "Recibo 30 días", true);

        @Test
        @DisplayName("the payment method name is the catalogue description when a projection is supplied")
        void to_domain_takes_the_payment_method_name_from_the_projection() {
            SalesNoteEntity entity = SalesNoteEntityMapper.toEntity(aEuroNote(), FORPAG_CODE, ID_VENTA);

            SalesNote note = SalesNoteEntityMapper.toDomain(entity, PAYMENT_METHOD_PROJECTION);

            assertThat(note.paymentMethod().paymentMethod()).isNotNull();
            assertThat(note.paymentMethod().paymentMethod().value())
                    .as("the domain name is the catalogue description — never the forpag code")
                    .isEqualTo("Recibo 30 días");
        }

        @Test
        @DisplayName("without a projection the payment method name stays absent, never the forpag code")
        void to_domain_leaves_the_payment_method_name_absent_without_a_projection() {
            SalesNoteEntity entity = SalesNoteEntityMapper.toEntity(aEuroNote(), FORPAG_CODE, ID_VENTA);

            SalesNote note = SalesNoteEntityMapper.toDomain(entity);

            assertThat(note.paymentMethod().paymentMethod())
                    .as("absence is null — the forpag code must never become the domain name")
                    .isNull();
        }

        @Test
        @DisplayName("toEntity with a projection writes the payment method code of the projection")
        void to_entity_writes_the_payment_method_code_of_the_projection() {
            SalesNoteEntity entity = SalesNoteEntityMapper.toEntity(aEuroNote(), PAYMENT_METHOD_PROJECTION, ID_VENTA);

            assertThat(entity.getCommercialConditions().getForpag()).isEqualTo("00");
        }

        @Test
        @DisplayName("toEntity without a projection writes an empty payment method code")
        void to_entity_writes_an_empty_payment_method_code_without_a_projection() {
            SalesNoteEntity entity = SalesNoteEntityMapper.toEntity(aEuroNote(), (PaymentMethodProjection) null, ID_VENTA);

            assertThat(entity.getCommercialConditions().getForpag()).isEmpty();
        }
    }

    // ====================================================================
    // updateEntity: the in-place mutation of a persisted header
    // ====================================================================

    @Nested
    @DisplayName("updateEntity: the in-place mutation of a persisted header")
    class UpdateEntity {

        @Test
        @DisplayName("the update preserves the invoice state and the internal sale identifier")
        void update_preserves_the_invoice_state_and_the_internal_sale_identifier() {
            SalesNoteEntity entity = aPersistedNote();

            SalesNoteEntityMapper.updateEntity(entity, anUpdatedEuroNote(), FORPAG_CODE);

            assertThat(entity.getAudit().getIdventa()).isEqualTo(12345L);
            assertThat(entity.getBilling().getNumfac()).isEqualTo(54321);
            assertThat(entity.getBilling().getEjefac()).isEqualTo(26);
        }

        @Test
        @DisplayName("the update keeps the very same natural key")
        void update_keeps_the_same_natural_key() {
            SalesNoteEntity entity = aPersistedNote();
            SalesNoteEntityId naturalKey = entity.getId();

            SalesNoteEntityMapper.updateEntity(entity, anUpdatedEuroNote(), FORPAG_CODE);

            assertThat(entity.getId()).isSameAs(naturalKey);
            assertThat(entity.getId().getCan()).isEqualTo(CHANNEL);
            assertThat(entity.getId().getEjealb()).isEqualTo(STORED_EXERCISE);
            assertThat(entity.getId().getNumalb()).isEqualTo(NOTE_NUMBER);
        }

        @Test
        @DisplayName("the update does not touch the customer code and the series")
        void update_does_not_touch_the_customer_code_and_the_series() {
            SalesNoteEntity entity = aPersistedNote();

            SalesNoteEntityMapper.updateEntity(entity, anUpdatedEuroNote(), FORPAG_CODE);

            assertThat(entity.getIdentification().getCodcli()).isEqualTo(7);
            assertThat(entity.getIdentification().getSerfac()).isEqualTo(2);
        }

        @Test
        @DisplayName("the update writes the three dates of the new note")
        void update_writes_the_three_dates_of_the_new_note() {
            SalesNoteEntity entity = aPersistedNote();

            SalesNoteEntityMapper.updateEntity(entity, anUpdatedEuroNote(), FORPAG_CODE);

            assertThat(entity.getDates().getFecalb())
                    .isEqualTo(WingestDateTranslator.toColumn(UPDATED_ISSUE_DATE));
            assertThat(entity.getDates().getFecent())
                    .isEqualTo(WingestDateTranslator.toColumn(UPDATED_DELIVERY_DATE));
            assertThat(entity.getDates().getFecped())
                    .isEqualTo(WingestDateTranslator.toColumn(UPDATED_ORDER_DATE));
        }

        @Test
        @DisplayName("the update writes the totals of the new note")
        void update_writes_the_totals_of_the_new_note() {
            SalesNoteEntity entity = aPersistedNote();

            SalesNoteEntityMapper.updateEntity(entity, anUpdatedEuroNote(), FORPAG_CODE);

            assertThat(entity.getTotals().getNeto()).isEqualByComparingTo("300.000000");
            assertThat(entity.getTotals().getTotcos()).isEqualByComparingTo("130.000000");
            assertThat(entity.getTotals().getImpbas1()).isEqualByComparingTo("150.000000");
            assertThat(entity.getTotals().getImpbas2()).isEqualByComparingTo("150.000000");
            assertThat(entity.getTotals().getImpiva1()).isEqualByComparingTo("31.500000");
            assertThat(entity.getTotals().getImpiva2()).isEqualByComparingTo("15.000000");
            assertThat(entity.getTotals().getTotfac()).isEqualByComparingTo("346.500000");
        }

        @Test
        @DisplayName("the update writes the commercial conditions of the new note")
        void update_writes_the_commercial_conditions_of_the_new_note() {
            SalesNoteEntity entity = aPersistedNote();

            SalesNoteEntityMapper.updateEntity(entity, anUpdatedEuroNote(), "15");

            assertThat(entity.getCommercialConditions().getForpag()).isEqualTo("15");
            assertThat(entity.getCommercialConditions().getTipfac()).isEqualTo("D3");
            assertThat(entity.getCommercialConditions().getNumpag()).isEqualTo(1);
            assertThat(entity.getCommercialConditions().getPripag()).isEqualTo(45);
            assertThat(entity.getCommercialConditions().getEntpag()).isZero();
            assertThat(entity.getCommercialConditions().getDiapag1()).isEqualTo(30);
            assertThat(entity.getCommercialConditions().getDiapag2()).isZero();
            assertThat(entity.getCommercialConditions().getCodrep()).isEqualTo(102);
        }

        @Test
        @DisplayName("the update preserves the payment method code when the caller resolves none")
        void update_preserves_the_payment_method_code_without_a_resolved_code() {
            SalesNoteEntity entity = aPersistedNote();

            SalesNoteEntityMapper.updateEntity(entity, anUpdatedEuroNote(), (String) null);

            assertThat(entity.getCommercialConditions().getForpag()).isEqualTo(FORPAG_CODE);
        }

        @Test
        @DisplayName("the update preserves the payment method code when the projection is absent")
        void update_preserves_the_payment_method_code_without_a_projection() {
            SalesNoteEntity entity = aPersistedNote();

            SalesNoteEntityMapper.updateEntity(entity, anUpdatedEuroNote(), (PaymentMethodProjection) null);

            assertThat(entity.getCommercialConditions().getForpag()).isEqualTo(FORPAG_CODE);
        }

        @Test
        @DisplayName("the update writes the shipping block of the new note")
        void update_writes_the_shipping_block_of_the_new_note() {
            SalesNoteEntity entity = aPersistedNote();

            SalesNoteEntityMapper.updateEntity(entity, anUpdatedEuroNote(), FORPAG_CODE);

            assertThat(entity.getShipping().getCodposenv()).isEqualTo("28001");
            assertThat(entity.getShipping().getCodtra()).isEqualTo(UPDATED_CARRIER_CODE);
            assertThat(entity.getShipping().getTracking()).isEqualTo("TRK-999");
            assertThat(entity.getShipping().getWebtracking())
                    .isEqualTo("https://tracking.example.com/9");
            assertThat(entity.getShipping().getPeso()).isEqualByComparingTo("4.250000");
            assertThat(entity.getShipping().getTippor()).isEqualTo(TransportType.PAID.name());
        }

        @Test
        @DisplayName("the update clears the shipping block when the new note has no shipping details")
        void update_clears_the_shipping_block_without_shipping_details() {
            SalesNoteEntity entity = aPersistedNote();

            SalesNoteEntityMapper.updateEntity(entity, anUpdatedEuroNoteWithoutShipping(), FORPAG_CODE);

            assertThat(entity.getShipping().getCodposenv()).isEmpty();
            assertThat(entity.getShipping().getCodzonenv()).isEmpty();
            assertThat(entity.getShipping().getUsuprop()).isEmpty();
            assertThat(entity.getShipping().getFircli4()).isEmpty();
            assertThat(entity.getShipping().getCodtra()).isZero();
            assertThat(entity.getShipping().getTippor()).isEmpty();
            assertThat(entity.getShipping().getImppor()).isEqualByComparingTo("0.000000");
            assertThat(entity.getShipping().getTracking()).isEmpty();
            assertThat(entity.getShipping().getWebtracking()).isEmpty();
            assertThat(entity.getShipping().getPeso()).isEqualByComparingTo("0.000000");
        }

        @Test
        @DisplayName("the update writes the references of the new note")
        void update_writes_the_references_of_the_new_note() {
            SalesNoteEntity entity = aPersistedNote();

            SalesNoteEntityMapper.updateEntity(entity, anUpdatedEuroNote(), FORPAG_CODE);

            assertThat(entity.getReferences().getSuped()).isEqualTo("ORDER-2");
            assertThat(entity.getReferences().getObserva()).isEqualTo("updated public observation");
            assertThat(entity.getReferences().getObsint()).isEqualTo("updated internal observation");
            assertThat(entity.getReferences().getUltlin()).isEqualTo(2L);
        }

        @Test
        @DisplayName("the update writes the tax configuration of the new note")
        void update_writes_the_tax_configuration_of_the_new_note() {
            SalesNoteEntity entity = aPersistedNote();

            SalesNoteEntityMapper.updateEntity(entity, anUpdatedEuroNote(), FORPAG_CODE);

            assertThat(entity.getTaxConfiguration().getRegiva()).isEqualTo("RE");
            assertThat(entity.getTaxConfiguration().getTpciva1()).isEqualByComparingTo("21.000");
            assertThat(entity.getTaxConfiguration().getTpciva2()).isEqualByComparingTo("10.000");
            assertThat(entity.getTaxConfiguration().getTpciva3()).isEqualByComparingTo("0.000");
            assertThat(entity.getTaxConfiguration().getCoddiv())
                    .isEqualTo(CurrencyColumnCodes.EMPTY_SENTINEL);
            assertThat(entity.getTaxConfiguration().getUltval()).isEqualByComparingTo("1.00000000");
        }

        @Test
        @DisplayName("the update writes the div columns of a foreign currency note")
        void update_writes_the_div_columns_of_a_foreign_currency_note() {
            SalesNoteEntity entity = aPersistedNote();

            SalesNoteEntityMapper.updateEntity(entity, anUpdatedUsdNote(), FORPAG_CODE);

            assertThat(entity.getForeignCurrency().getTotdiv()).isEqualByComparingTo("346.500000");
            assertThat(entity.getForeignCurrency().getImpbas1div()).isEqualByComparingTo("150.000000");
            assertThat(entity.getForeignCurrency().getImpbas2div()).isEqualByComparingTo("150.000000");
            assertThat(entity.getForeignCurrency().getImpiva1div()).isEqualByComparingTo("31.500000");
            assertThat(entity.getForeignCurrency().getImpiva2div()).isEqualByComparingTo("15.000000");
        }

        @Test
        @DisplayName("the update writes zero in the div columns when the new note has no foreign currency")
        void update_writes_zero_in_the_div_columns_without_a_foreign_currency() {
            SalesNoteEntity entity = aPersistedNote();
            SalesNoteEntityMapper.updateEntity(entity, anUpdatedUsdNote(), FORPAG_CODE);

            SalesNoteEntityMapper.updateEntity(entity, anUpdatedEuroNote(), FORPAG_CODE);

            assertThat(entity.getForeignCurrency().getTotdiv()).isEqualByComparingTo("0.000000");
            assertThat(entity.getForeignCurrency().getGasfindiv()).isEqualByComparingTo("0.000000");
            assertThat(entity.getForeignCurrency().getPunverdiv()).isEqualByComparingTo("0.000000");
            assertThat(entity.getForeignCurrency().getImpirpfdiv()).isEqualByComparingTo("0.000000");
            assertThat(entity.getForeignCurrency().getIbirpfdiv()).isEqualByComparingTo("0.000000");
            assertThat(entity.getForeignCurrency().getDesprodiv()).isEqualByComparingTo("0.000000");
            assertThat(entity.getForeignCurrency().getImppordiv()).isEqualByComparingTo("0.000000");
            assertThat(entity.getForeignCurrency().getImpbas1div()).isEqualByComparingTo("0.000000");
            assertThat(entity.getForeignCurrency().getImpbas2div()).isEqualByComparingTo("0.000000");
            assertThat(entity.getForeignCurrency().getImpbas3div()).isEqualByComparingTo("0.000000");
            assertThat(entity.getForeignCurrency().getImpbas4div()).isEqualByComparingTo("0.000000");
            assertThat(entity.getForeignCurrency().getImpbas5div()).isEqualByComparingTo("0.000000");
            assertThat(entity.getForeignCurrency().getImpiva1div()).isEqualByComparingTo("0.000000");
            assertThat(entity.getForeignCurrency().getImpiva2div()).isEqualByComparingTo("0.000000");
            assertThat(entity.getForeignCurrency().getImpiva3div()).isEqualByComparingTo("0.000000");
            assertThat(entity.getForeignCurrency().getImpiva4div()).isEqualByComparingTo("0.000000");
            assertThat(entity.getForeignCurrency().getImpiva5div()).isEqualByComparingTo("0.000000");
            assertThat(entity.getForeignCurrency().getImprec1div()).isEqualByComparingTo("0.000000");
            assertThat(entity.getForeignCurrency().getImprec2div()).isEqualByComparingTo("0.000000");
            assertThat(entity.getForeignCurrency().getImprec3div()).isEqualByComparingTo("0.000000");
            assertThat(entity.getForeignCurrency().getImprec4div()).isEqualByComparingTo("0.000000");
            assertThat(entity.getForeignCurrency().getImprec5div()).isEqualByComparingTo("0.000000");
        }

        @Test
        @DisplayName("the update re-derives the ISO week and the web number of the new note")
        void update_rederives_the_iso_week_and_the_web_number() {
            SalesNoteEntity entity = aPersistedNote();

            SalesNoteEntityMapper.updateEntity(entity, anUpdatedEuroNote(), FORPAG_CODE);

            assertThat(entity.getAudit().getSemana()).isEqualTo(UPDATED_ISSUE_ISO_WEEK);
            assertThat(entity.getAudit().getWebnum()).isEqualTo(54321L);
        }
    }

    // ====================================================================
    // withLines: the composition of the header and the lines
    // ====================================================================

    @Nested
    @DisplayName("withLines: the composition of the header and the lines")
    class WithLines {

        @Test
        @DisplayName("the composed note carries the lines of the argument")
        void with_lines_composes_the_header_and_the_lines() {
            SalesNote header = SalesNoteEntityMapper.toDomain(
                    SalesNoteEntityMapper.toEntity(aEuroNote(), ID_VENTA));
            SalesNoteLine line = aLine(1, "100.00", "60.00", "1", ProductVatType.STANDARD, "21.00",
                    Currency.EUR);

            SalesNote composed = SalesNoteEntityMapper.withLines(header, List.of(line));

            assertThat(composed.lines()).hasSize(1);
            assertThat(composed.lines().get(0).sku().value()).isEqualTo("SKU-1");
        }

        @Test
        @DisplayName("the composed note keeps every field of the header")
        void with_lines_keeps_every_field_of_the_header() {
            SalesNote header = SalesNoteEntityMapper.toDomain(
                    SalesNoteEntityMapper.toEntity(aEuroNote(), ID_VENTA));

            SalesNote composed = SalesNoteEntityMapper.withLines(header, List.of());

            assertThat(composed.id().exercise().value()).isEqualTo(STORED_EXERCISE);
            assertThat(composed.series()).isEqualTo(BillingSeries.MAIN);
            assertThat(composed.id().number().value()).isEqualTo(NOTE_NUMBER);
            assertThat(composed.customer().code().value()).isEqualTo(CUSTOMER_CODE);
            assertThat(composed.totals().total().value()).isEqualByComparingTo("231.00");
            assertThat(composed.taxConfiguration().vatRegime().code()).isEqualTo("RE");
            assertThat(composed.currency().currency()).isEqualTo(Currency.EUR);
        }

        @Test
        @DisplayName("the composed note accepts a relaxed snapshot that the validating factory rejects")
        void with_lines_accepts_a_relaxed_snapshot() {
            SalesNote header = SalesNoteEntityMapper.toDomain(
                    SalesNoteEntityMapper.toEntity(aEuroNote(), ID_VENTA));
            // A line without hierarchy and without amounts is a legacy row, never a valid note.
            SalesNoteLine relaxed = new SalesNoteLine(null, null, null, null, null, null, null, null, null,
                    List.of(), List.of());

            SalesNote composed = SalesNoteEntityMapper.withLines(header, List.of(relaxed));

            assertThat(composed.lines()).hasSize(1);
            assertThat(composed.lines().get(0).hierarchy()).isNull();
        }
    }

    // ====================================================================
    // Fixtures
    // ====================================================================

    // A row that already lives in the database: the invoice state and the internal sale
    // identifier belong to the persisted row, not to the aggregate.
    private static SalesNoteEntity aPersistedNote() {
        SalesNoteEntity entity = SalesNoteEntityMapper.toEntity(aEuroNote(), FORPAG_CODE, ID_VENTA);
        entity.getBilling().setNumfac(54321);
        entity.getBilling().setEjefac(26);
        entity.getIdentification().setCodcli(7);
        entity.getIdentification().setSerfac(2);
        return entity;
    }

    private static SalesNote anUpdatedEuroNote() {
        return anUpdatedNote(Currency.EUR, BigDecimal.ONE, aUpdatedShipping());
    }

    private static SalesNote anUpdatedEuroNoteWithoutShipping() {
        return anUpdatedNote(Currency.EUR, BigDecimal.ONE, null);
    }

    private static SalesNote anUpdatedUsdNote() {
        return anUpdatedNote(Currency.USD, new BigDecimal("1.25"), aUpdatedShipping());
    }

    private static SalesNote anUpdatedNote(Currency currency,
                                            BigDecimal exchangeRate,
                                            ShippingDetails shippingDetails) {
        SalesNoteLine line1 = aLine(1, "150.00", "90.00", "1", ProductVatType.STANDARD, "21.00", currency);
        SalesNoteLine line2 = aLine(2, "75.00", "20.00", "2", ProductVatType.REDUCED, "10.00", currency);
        DocumentTotals totals = DocumentTotals.create(amount("300.00", currency), amount("46.50", currency),
                amount("0.00", currency), amount("346.50", currency),
                List.of(
                        aBreakdownLine(ProductVatType.STANDARD, "21.00", "150.00", "31.50", currency),
                        aBreakdownLine(ProductVatType.REDUCED, "10.00", "150.00", "15.00", currency)));
        TaxConfiguration taxConfiguration = TaxConfiguration.create(VatRegime.of("RE"), VatExemption.NONE,
                aVatRates(), null);
        return assemble(BillingSeries.MAIN, taxConfiguration, totals, List.of(line1, line2),
                DocumentCurrency.create(currency, exchangeRate),
                aDates(UPDATED_ISSUE_DATE, UPDATED_DELIVERY_DATE, UPDATED_ORDER_DATE),
                aReferences("ORDER-2", "54321"), shippingDetails, AgentName.create("DIGALCO"),
                PaymentMethod.create(PaymentMethodName.create("Transfer"), PaymentDays.of(List.of(30)),
                        PaymentIntervalDays.create(45), NumberOfPayments.create(1)),
                BillingType.DEPOSIT30,
                DocumentObservations.create(ObservationText.create("updated public observation"),
                        ObservationText.create("updated internal observation")));
    }

    private static ShippingDetails aUpdatedShipping() {
        return ShippingDetails.create(
                TransportType.PAID,
                Address.create("CALLE", "Principal", "1", null, null, "Madrid", "28001", "Madrid",
                        "ES", "España"),
                Carrier.create(Code.create(UPDATED_CARRIER_CODE), ShippingServiceName.create("SEUR")),
                PackageCount.create(2),
                Weight.create(new BigDecimal("4.250")),
                Tracking.create("TRK-999", "https://tracking.example.com/9"),
                null);
    }

    private static SalesNote aEuroNote() {
        return aEuroNote(BillingSeries.MAIN);
    }

    private static SalesNote aEuroNote(BillingSeries series) {
        Currency currency = Currency.EUR;
        SalesNoteLine line1 = aLine(1, "100.00", "60.00", "1", ProductVatType.STANDARD, "21.00", currency);
        SalesNoteLine line2 = aLine(2, "50.00", "30.00", "2", ProductVatType.REDUCED, "10.00", currency);
        return buildNote(series, currency, BigDecimal.ONE, List.of(line1, line2),
                new BigDecimal("200.00"), new BigDecimal("31.00"), new BigDecimal("231.00"),
                List.of(
                        aBreakdownLine(ProductVatType.STANDARD, "21.00", "100.00", "21.00", currency),
                        aBreakdownLine(ProductVatType.REDUCED, "10.00", "100.00", "10.00", currency)),
                ISSUE_DATE, DELIVERY_DATE, "ORDER-1", "12345", "15010",
                "TRK-123", "https://tracking.example.com/1", null);
    }

    private static SalesNote aEuroNoteWithAgent(String agentName) {
        Currency currency = Currency.EUR;
        SalesNoteLine line1 = aLine(1, "100.00", "60.00", "1", ProductVatType.STANDARD, "21.00", currency);
        SalesNoteLine line2 = aLine(2, "50.00", "30.00", "2", ProductVatType.REDUCED, "10.00", currency);
        return buildNote(BillingSeries.MAIN, currency, BigDecimal.ONE, List.of(line1, line2),
                new BigDecimal("200.00"), new BigDecimal("31.00"), new BigDecimal("231.00"),
                List.of(
                        aBreakdownLine(ProductVatType.STANDARD, "21.00", "100.00", "21.00", currency),
                        aBreakdownLine(ProductVatType.REDUCED, "10.00", "100.00", "10.00", currency)),
                ISSUE_DATE, DELIVERY_DATE, "ORDER-1", "12345", "15010",
                "TRK-123", "https://tracking.example.com/1", null, AgentName.create(agentName));
    }

    private static SalesNote aEuroNoteWithLongValues() {
        Currency currency = Currency.EUR;
        SalesNoteLine line1 = aLine(1, "100.00", "60.00", "1", ProductVatType.STANDARD, "21.00", currency);
        SalesNoteLine line2 = aLine(2, "50.00", "30.00", "2", ProductVatType.REDUCED, "10.00", currency);
        return buildNote(BillingSeries.MAIN, currency, BigDecimal.ONE, List.of(line1, line2),
                new BigDecimal("200.00"), new BigDecimal("31.00"), new BigDecimal("231.00"),
                List.of(
                        aBreakdownLine(ProductVatType.STANDARD, "21.00", "100.00", "21.00", currency),
                        aBreakdownLine(ProductVatType.REDUCED, "10.00", "100.00", "10.00", currency)),
                ISSUE_DATE, DELIVERY_DATE, "ORDER-REFERENCE-0123456789ABCDEF", "12345", "15010-1234-5678",
                "TRACKING-0123456789ABCDEF", "https://tracking.example.com/0123456789012345678901234567890", null);
    }

    private static SalesNote aUsdNote() {
        Currency currency = Currency.USD;
        SalesNoteLine line1 = aLine(1, "125.00", "75.00", "1", ProductVatType.STANDARD, "21.00", currency);
        SalesNoteLine line2 = aLine(2, "37.50", "25.00", "2", ProductVatType.REDUCED, "10.00", currency);
        return buildNote(BillingSeries.MAIN, currency, new BigDecimal("1.25"), List.of(line1, line2),
                new BigDecimal("200.00"), new BigDecimal("33.75"), new BigDecimal("233.75"),
                List.of(
                        aBreakdownLine(ProductVatType.STANDARD, "21.00", "125.00", "26.25", currency),
                        aBreakdownLine(ProductVatType.REDUCED, "10.00", "75.00", "7.50", currency)),
                ISSUE_DATE, DELIVERY_DATE, "ORDER-1", "12345", "15010",
                "TRK-123", "https://tracking.example.com/1", null);
    }

    private static SalesNote aEuroNoteWithWithholding() {
        Currency currency = Currency.EUR;
        SalesNoteLine line1 = aLine(1, "100.00", "60.00", "1", ProductVatType.STANDARD, "21.00", currency);
        SalesNoteLine line2 = aLine(2, "50.00", "30.00", "2", ProductVatType.REDUCED, "10.00", currency);
        Withholding withholding = Withholding.create(WithholdingRate.of(new BigDecimal("15.00")),
                amount("200.00", currency), amount("30.00", currency));
        TaxConfiguration taxConfiguration = TaxConfiguration.create(VatRegime.of("RE"), VatExemption.NONE,
                aVatRates(), withholding);
        DocumentTotals totals = DocumentTotals.create(amount("200.00", currency), amount("31.00", currency),
                amount("30.00", currency), amount("201.00", currency),
                List.of(
                        aBreakdownLine(ProductVatType.STANDARD, "21.00", "100.00", "21.00", currency),
                        aBreakdownLine(ProductVatType.REDUCED, "10.00", "100.00", "10.00", currency)));
        return assemble(BillingSeries.MAIN, taxConfiguration, totals, List.of(line1, line2), DocumentCurrency.euro(),
                aDates(ISSUE_DATE, DELIVERY_DATE), aReferences("ORDER-1", "12345"),
                aShipping("15010", "TRK-123", "https://tracking.example.com/1", null));
    }

    private static SalesNote aEuroNoteWithoutIssueDate() {
        Currency currency = Currency.EUR;
        SalesNoteLine line1 = aLine(1, "100.00", "60.00", "1", ProductVatType.STANDARD, "21.00", currency);
        SalesNoteLine line2 = aLine(2, "50.00", "30.00", "2", ProductVatType.REDUCED, "10.00", currency);
        return buildNote(BillingSeries.MAIN, currency, BigDecimal.ONE, List.of(line1, line2),
                new BigDecimal("200.00"), new BigDecimal("31.00"), new BigDecimal("231.00"),
                List.of(
                        aBreakdownLine(ProductVatType.STANDARD, "21.00", "100.00", "21.00", currency),
                        aBreakdownLine(ProductVatType.REDUCED, "10.00", "100.00", "10.00", currency)),
                null, DELIVERY_DATE, "ORDER-1", "12345", "15010",
                "TRK-123", "https://tracking.example.com/1", null);
    }

    private static SalesNote aEuroNoteWithoutDeliveryDate() {
        Currency currency = Currency.EUR;
        SalesNoteLine line1 = aLine(1, "100.00", "60.00", "1", ProductVatType.STANDARD, "21.00", currency);
        SalesNoteLine line2 = aLine(2, "50.00", "30.00", "2", ProductVatType.REDUCED, "10.00", currency);
        return buildNote(BillingSeries.MAIN, currency, BigDecimal.ONE, List.of(line1, line2),
                new BigDecimal("200.00"), new BigDecimal("31.00"), new BigDecimal("231.00"),
                List.of(
                        aBreakdownLine(ProductVatType.STANDARD, "21.00", "100.00", "21.00", currency),
                        aBreakdownLine(ProductVatType.REDUCED, "10.00", "100.00", "10.00", currency)),
                ISSUE_DATE, null, "ORDER-1", "12345", "15010",
                "TRK-123", "https://tracking.example.com/1", null);
    }

    private static SalesNote aEuroNoteWithoutWebReference() {
        Currency currency = Currency.EUR;
        SalesNoteLine line1 = aLine(1, "100.00", "60.00", "1", ProductVatType.STANDARD, "21.00", currency);
        SalesNoteLine line2 = aLine(2, "50.00", "30.00", "2", ProductVatType.REDUCED, "10.00", currency);
        return buildNote(BillingSeries.MAIN, currency, BigDecimal.ONE, List.of(line1, line2),
                new BigDecimal("200.00"), new BigDecimal("31.00"), new BigDecimal("231.00"),
                List.of(
                        aBreakdownLine(ProductVatType.STANDARD, "21.00", "100.00", "21.00", currency),
                        aBreakdownLine(ProductVatType.REDUCED, "10.00", "100.00", "10.00", currency)),
                ISSUE_DATE, DELIVERY_DATE, "ORDER-1", null, "15010",
                "TRK-123", "https://tracking.example.com/1", null);
    }

    private static SalesNote aEuroNoteWithWebReference(String webReference) {
        Currency currency = Currency.EUR;
        SalesNoteLine line1 = aLine(1, "100.00", "60.00", "1", ProductVatType.STANDARD, "21.00", currency);
        SalesNoteLine line2 = aLine(2, "50.00", "30.00", "2", ProductVatType.REDUCED, "10.00", currency);
        return buildNote(BillingSeries.MAIN, currency, BigDecimal.ONE, List.of(line1, line2),
                new BigDecimal("200.00"), new BigDecimal("31.00"), new BigDecimal("231.00"),
                List.of(
                        aBreakdownLine(ProductVatType.STANDARD, "21.00", "100.00", "21.00", currency),
                        aBreakdownLine(ProductVatType.REDUCED, "10.00", "100.00", "10.00", currency)),
                ISSUE_DATE, DELIVERY_DATE, "ORDER-1", webReference, "15010",
                "TRK-123", "https://tracking.example.com/1", null);
    }

    private static SalesNote buildNote(BillingSeries series,
                                       Currency currency,
                                       BigDecimal exchangeRate,
                                       List<SalesNoteLine> lines,
                                       BigDecimal taxableBase,
                                       BigDecimal taxAmount,
                                       BigDecimal total,
                                       List<VatBreakdownLine> breakdown,
                                       LocalDate issueDate,
                                       LocalDate deliveryDate,
                                       String orderReference,
                                       String webReference,
                                       String postalCode,
                                       String trackingCode,
                                       String trackingUrl,
                                       Amount freightCost) {
        return buildNote(series, currency, exchangeRate, lines, taxableBase, taxAmount, total, breakdown,
                issueDate, deliveryDate, orderReference, webReference, postalCode, trackingCode, trackingUrl,
                freightCost, null);
    }

    private static SalesNote buildNote(BillingSeries series,
                                       Currency currency,
                                       BigDecimal exchangeRate,
                                       List<SalesNoteLine> lines,
                                       BigDecimal taxableBase,
                                       BigDecimal taxAmount,
                                       BigDecimal total,
                                       List<VatBreakdownLine> breakdown,
                                       LocalDate issueDate,
                                       LocalDate deliveryDate,
                                       String orderReference,
                                       String webReference,
                                       String postalCode,
                                       String trackingCode,
                                       String trackingUrl,
                                       Amount freightCost,
                                       AgentName commercialAgent) {
        DocumentTotals totals = DocumentTotals.create(amount(taxableBase, currency), amount(taxAmount, currency),
                amount("0.00", currency), amount(total, currency), breakdown);
        return assemble(series, TaxConfiguration.create(VatRegime.of("RE"), VatExemption.NONE, aVatRates(), null),
                totals, lines, DocumentCurrency.create(currency, exchangeRate),
                aDates(issueDate, deliveryDate), aReferences(orderReference, webReference),
                aShipping(postalCode, trackingCode, trackingUrl, freightCost), commercialAgent);
    }

    private static SalesNote assemble(BillingSeries series,
                                      TaxConfiguration taxConfiguration,
                                      DocumentTotals totals,
                                      List<SalesNoteLine> lines,
                                      DocumentCurrency currency,
                                      DocumentDates dates,
                                      References references,
                                      ShippingDetails shippingDetails) {
        return assemble(series, taxConfiguration, totals, lines, currency, dates, references, shippingDetails,
                null);
    }

    private static SalesNote assemble(BillingSeries series,
                                      TaxConfiguration taxConfiguration,
                                      DocumentTotals totals,
                                      List<SalesNoteLine> lines,
                                      DocumentCurrency currency,
                                      DocumentDates dates,
                                      References references,
                                      ShippingDetails shippingDetails,
                                      AgentName commercialAgent) {
        return assemble(series, taxConfiguration, totals, lines, currency, dates, references, shippingDetails,
                commercialAgent,
                PaymentMethod.create(PaymentMethodName.create("Transfer"),
                        PaymentDays.of(List.of(10, 20)), PaymentIntervalDays.create(30),
                        NumberOfPayments.create(2)),
                BillingType.MONTHLY,
                DocumentObservations.create(ObservationText.create("public observation"),
                        ObservationText.create("internal observation")));
    }

    private static SalesNote assemble(BillingSeries series,
                                      TaxConfiguration taxConfiguration,
                                      DocumentTotals totals,
                                      List<SalesNoteLine> lines,
                                      DocumentCurrency currency,
                                      DocumentDates dates,
                                      References references,
                                      ShippingDetails shippingDetails,
                                      AgentName commercialAgent,
                                      PaymentMethod paymentMethod,
                                      BillingType billingType,
                                      DocumentObservations observations) {
        return SalesNote.create(SalesNoteId.create(Exercise.create(EXERCISE), NoteNumber.create(NOTE_NUMBER)), series,
                dates,
                references, SalesCustomer.create(Code.create(CUSTOMER_CODE), TradeName.create("ACME")), commercialAgent,
                paymentMethod, billingType, taxConfiguration, totals, shippingDetails, observations, currency, lines);
    }

    private static DocumentDates aDates(LocalDate issueDate, LocalDate deliveryDate) {
        return DocumentDates.create(Date.of(issueDate), Date.of(deliveryDate), Date.of(ORDER_DATE));
    }

    private static DocumentDates aDates(LocalDate issueDate, LocalDate deliveryDate, LocalDate orderDate) {
        return DocumentDates.create(Date.of(issueDate), Date.of(deliveryDate), Date.of(orderDate));
    }

    private static References aReferences(String orderReference, String webReference) {
        return References.create(
                orderReference == null ? null : NoteReference.create(orderReference),
                NoteReference.create("CUSTOMER-ORDER-9"),
                webReference == null ? null : NoteReference.create(webReference));
    }

    private static ShippingDetails aShipping(String postalCode,
                                             String trackingCode,
                                             String trackingUrl,
                                             Amount freightCost) {
        return ShippingDetails.create(
                TransportType.PAID,
                Address.create("CALLE", "Principal", "1", null, null, "A Coruña", postalCode, "A Coruña",
                        "ES", "España"),
                Carrier.create(Code.create(CARRIER_CODE), ShippingServiceName.create("SEUR")),
                PackageCount.create(2),
                Weight.create(new BigDecimal("2.500")),
                Tracking.create(trackingCode, trackingUrl),
                freightCost);
    }

    private static DocumentVatRates aVatRates() {
        return DocumentVatRates.create(Map.of(
                ProductVatType.STANDARD, VatRate.create(new BigDecimal("21.00")),
                ProductVatType.REDUCED, VatRate.create(new BigDecimal("10.00"))));
    }

    private static SalesNoteLine aLine(int lineNumber,
                                       String unitPrice,
                                       String unitCost,
                                       String quantity,
                                       ProductVatType vatType,
                                       String vatRate,
                                       Currency currency) {
        return SalesNoteLine.create(
                LineHierarchy.standalone(LineNumber.create(lineNumber)),
                ProductSku.create("SKU-" + lineNumber),
                LineDescription.create("Description " + lineNumber),
                Weight.create(new BigDecimal("1.000")),
                null,
                Quantity.create(new BigDecimal(quantity)),
                WarrantyCoverage.none(),
                LineCommercialPricing.create(amount(unitCost, currency), amount(unitPrice, currency),
                        LineDiscount.none(), Quantity.create(new BigDecimal(quantity))),
                LineTaxInfo.create(vatType, VatRate.create(new BigDecimal(vatRate))),
                List.of(),
                List.of());
    }

    private static VatBreakdownLine aBreakdownLine(ProductVatType vatType,
                                                    String percentage,
                                                    String taxableBase,
                                                    String taxAmount,
                                                    Currency currency) {
        return VatBreakdownLine.create(vatType, VatRate.create(new BigDecimal(percentage)),
                amount(taxableBase, currency), amount(taxAmount, currency),
                amount(new BigDecimal(taxableBase).add(new BigDecimal(taxAmount)).toPlainString(), currency));
    }

    private static Amount amount(String value, Currency currency) {
        return Amount.create(new BigDecimal(value), currency);
    }

    private static Amount amount(BigDecimal value, Currency currency) {
        return Amount.create(value, currency);
    }
}
