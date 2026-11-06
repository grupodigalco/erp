package com.digalco.erp.sales.note.infrastructure.erp.wingest.mapper;

import com.digalco.erp.sales.note.domain.entities.SalesNote;
import com.digalco.erp.sales.note.domain.entities.SalesNoteLine;
import com.digalco.erp.sales.note.domain.valueobjects.BillingSeries;
import com.digalco.erp.sales.note.domain.valueobjects.Carrier;
import com.digalco.erp.sales.note.domain.valueobjects.DocumentCurrency;
import com.digalco.erp.sales.note.domain.valueobjects.DocumentDates;
import com.digalco.erp.sales.note.domain.valueobjects.DocumentObservations;
import com.digalco.erp.sales.note.domain.valueobjects.DocumentTotals;
import com.digalco.erp.sales.note.domain.valueobjects.DocumentVatRates;
import com.digalco.erp.sales.note.domain.valueobjects.LineCommercialPricing;
import com.digalco.erp.sales.note.domain.valueobjects.LineDescription;
import com.digalco.erp.sales.note.domain.valueobjects.LineDiscount;
import com.digalco.erp.sales.note.domain.valueobjects.LineHierarchy;
import com.digalco.erp.sales.note.domain.valueobjects.LineNumber;
import com.digalco.erp.sales.note.domain.valueobjects.LineRole;
import com.digalco.erp.sales.note.domain.valueobjects.LineTaxInfo;
import com.digalco.erp.sales.note.domain.valueobjects.NoteNumber;
import com.digalco.erp.sales.note.domain.valueobjects.NoteReference;
import com.digalco.erp.sales.note.domain.valueobjects.PackageCount;
import com.digalco.erp.sales.note.domain.valueobjects.Quantity;
import com.digalco.erp.sales.note.domain.valueobjects.References;
import com.digalco.erp.sales.note.domain.valueobjects.SalesCustomer;
import com.digalco.erp.sales.note.domain.valueobjects.ShippingDetails;
import com.digalco.erp.sales.note.domain.valueobjects.TaxConfiguration;
import com.digalco.erp.sales.note.domain.valueobjects.Tracking;
import com.digalco.erp.sales.note.domain.valueobjects.VatBreakdownLine;
import com.digalco.erp.sales.note.domain.valueobjects.VatExemption;
import com.digalco.erp.sales.note.domain.valueobjects.VatRate;
import com.digalco.erp.sales.note.domain.valueobjects.WarrantyCoverage;
import com.digalco.erp.sales.note.domain.valueobjects.Weight;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.entity.SalesNoteLineEntity;
import com.digalco.erp.shared.domain.valueobjects.address.Address;
import com.digalco.erp.shared.domain.valueobjects.fiscal.Exercise;
import com.digalco.erp.shared.domain.valueobjects.fiscal.IntrastatCode;
import com.digalco.erp.shared.domain.valueobjects.identity.Code;
import com.digalco.erp.shared.domain.valueobjects.identity.ProductSku;
import com.digalco.erp.shared.domain.valueobjects.money.Amount;
import com.digalco.erp.shared.domain.valueobjects.money.Currency;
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
import com.digalco.erp.shared.domain.valueobjects.temporal.Date;
import com.digalco.erp.shared.domain.valueobjects.text.ObservationText;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNoException;

@DisplayName("LineHierarchy round trip (domain <-> COMENTAR envelope of albfacli)")
class LineHierarchyRoundTripTest {

    private static final LocalDate ISSUE_DATE = LocalDate.of(2026, 3, 10);
    private static final LocalDate ORDER_DATE = LocalDate.of(2026, 3, 1);

    private static final int EXERCISE = 2026;
    private static final int NOTE_NUMBER = 100;
    private static final int CUSTOMER_CODE = 42;
    private static final int LINE_ID = 42;

    private static final int PARENT_LINE_NUMBER = 1;
    private static final int COMPONENT_LINE_NUMBER = 2;

    private static final String CUSTOMER_ORDER_REFERENCE = "CUSTOMER-ORDER-9";

    @Nested
    @DisplayName("toEntity followed by toDomain")
    class RoundTrip {

        @Test
        @DisplayName("a standalone line is rehydrated as standalone")
        void a_standalone_line_is_rehydrated_as_standalone() {
            SalesNoteLine line = SalesNoteLineEntityMapper.toDomain(aMappedLine(
                    LineHierarchy.standalone(LineNumber.create(PARENT_LINE_NUMBER))));

            assertThat(line.role()).isEqualTo(LineRole.STANDALONE);
            assertThat(line.parentLineNumber()).isEmpty();
            assertThat(line.isMainComponent()).isFalse();
        }

        @Test
        @DisplayName("a line without information keeps the empty text of the column")
        void a_line_without_information_keeps_the_empty_column() {
            SalesNoteLineEntity entity = aMappedLine(
                    LineHierarchy.standalone(LineNumber.create(PARENT_LINE_NUMBER)));

            assertThat(entity.getItem().getComentar()).isEmpty();
        }

        @Test
        @DisplayName("a pack header is rehydrated as a pack header without parent")
        void a_pack_header_is_rehydrated_without_parent() {
            SalesNoteLine line = SalesNoteLineEntityMapper.toDomain(aMappedLine(
                    LineHierarchy.packHeader(LineNumber.create(PARENT_LINE_NUMBER))));

            assertThat(line.role()).isEqualTo(LineRole.PACK_HEADER);
            assertThat(line.parentLineNumber()).isEmpty();
            assertThat(line.isMainComponent()).isFalse();
        }

        @Test
        @DisplayName("a pack component keeps its parent and is not the main component")
        void a_pack_component_keeps_its_parent() {
            SalesNoteLine line = SalesNoteLineEntityMapper.toDomain(aMappedLine(
                    LineHierarchy.packComponent(LineNumber.create(COMPONENT_LINE_NUMBER),
                            LineNumber.create(PARENT_LINE_NUMBER), false)));

            assertThat(line.role()).isEqualTo(LineRole.PACK_COMPONENT);
            assertThat(line.parentLineNumber()).isPresent();
            assertThat(line.parentLineNumber().get().value()).isEqualTo(PARENT_LINE_NUMBER);
            assertThat(line.isMainComponent()).isFalse();
        }

        @Test
        @DisplayName("the main component of a pack keeps the main flag")
        void the_main_component_keeps_the_main_flag() {
            SalesNoteLine line = SalesNoteLineEntityMapper.toDomain(aMappedLine(
                    LineHierarchy.packComponent(LineNumber.create(COMPONENT_LINE_NUMBER),
                            LineNumber.create(PARENT_LINE_NUMBER), true)));

            assertThat(line.role()).isEqualTo(LineRole.PACK_COMPONENT);
            assertThat(line.parentLineNumber().get().value()).isEqualTo(PARENT_LINE_NUMBER);
            assertThat(line.isMainComponent()).isTrue();
        }

        @Test
        @DisplayName("a warranty extension keeps its role and its parent")
        void a_warranty_extension_keeps_its_role_and_parent() {
            SalesNoteLine line = SalesNoteLineEntityMapper.toDomain(aMappedLine(
                    LineHierarchy.warrantyExtension(LineNumber.create(COMPONENT_LINE_NUMBER),
                            LineNumber.create(PARENT_LINE_NUMBER))));

            assertThat(line.role()).isEqualTo(LineRole.WARRANTY_EXTENSION);
            assertThat(line.parentLineNumber().get().value()).isEqualTo(PARENT_LINE_NUMBER);
        }

        @Test
        @DisplayName("a workshop extension keeps its role and its parent")
        void a_workshop_extension_keeps_its_role_and_parent() {
            SalesNoteLine line = SalesNoteLineEntityMapper.toDomain(aMappedLine(
                    LineHierarchy.workshopExtension(LineNumber.create(COMPONENT_LINE_NUMBER),
                            LineNumber.create(PARENT_LINE_NUMBER))));

            assertThat(line.role()).isEqualTo(LineRole.WORKSHOP_EXTENSION);
            assertThat(line.parentLineNumber().get().value()).isEqualTo(PARENT_LINE_NUMBER);
        }

        @Test
        @DisplayName("the customs heading does not travel with a pack component")
        void the_customs_heading_does_not_travel_with_a_pack_component() {
            SalesNoteLineEntity entity = aMappedLineWithHeading(
                    LineHierarchy.packComponent(LineNumber.create(COMPONENT_LINE_NUMBER),
                            LineNumber.create(PARENT_LINE_NUMBER), false));

            assertThat(entity.getItem().getComentar()).doesNotContain("847130");

            SalesNoteLine line = SalesNoteLineEntityMapper.toDomain(entity);

            // The hierarchy is the only thing the column carries, so it still survives.
            assertThat(line.role()).isEqualTo(LineRole.PACK_COMPONENT);
            assertThat(line.parentLineNumber().get().value()).isEqualTo(PARENT_LINE_NUMBER);
            assertThat(line.intrastatCode()).isEmpty();
        }
    }

    @Nested
    @DisplayName("toEntity of a line built through the ADR-007 bypass")
    class BypassLines {

        @Test
        @DisplayName("a line without hierarchy does not break the write path")
        void a_line_without_hierarchy_does_not_break_the_write_path() {
            SalesNoteLine bypass = new SalesNoteLine(null, null, null, null, null, null, null, null, null, null,
                    null);

            assertThatNoException().isThrownBy(() -> SalesNoteLineEntityMapper.toEntity(bypass, aEuroNote(), LINE_ID));

            SalesNoteLineEntity entity = SalesNoteLineEntityMapper.toEntity(bypass, aEuroNote(), LINE_ID);

            assertThat(entity.getItem().getComentar()).isEmpty();
        }

        @Test
        @DisplayName("a line without hierarchy is rehydrated as a standalone line without heading")
        void a_line_without_hierarchy_is_rehydrated_as_standalone() {
            SalesNoteLine bypass = new SalesNoteLine(null, null, null, null, null, null, null, null, null, null,
                    null);
            SalesNoteLineEntity entity = SalesNoteLineEntityMapper.toEntity(bypass, aEuroNote(), LINE_ID);

            assertThatNoException().isThrownBy(() -> SalesNoteLineEntityMapper.toDomain(entity));

            SalesNoteLine line = SalesNoteLineEntityMapper.toDomain(entity);

            assertThat(line.role()).isEqualTo(LineRole.STANDALONE);
            assertThat(line.parentLineNumber()).isEmpty();
            assertThat(line.isMainComponent()).isFalse();
            assertThat(line.intrastatCode()).isEmpty();
        }

        @Test
        @DisplayName("a null role with a null parent is written as the standalone default")
        void a_null_role_with_a_null_parent_is_written_as_standalone() {
            SalesNoteLine bypass = aLine(new LineHierarchy(new LineNumber(3), null, null, true));

            assertThatNoException().isThrownBy(() -> SalesNoteLineEntityMapper.toEntity(bypass, aEuroNote(), LINE_ID));

            SalesNoteLineEntity entity = SalesNoteLineEntityMapper.toEntity(bypass, aEuroNote(), LINE_ID);

            assertThat(entity.getItem().getComentar()).isEmpty();
        }

        @Test
        @DisplayName("a null role with a null parent is rehydrated as a standalone line")
        void a_null_role_with_a_null_parent_is_rehydrated_as_standalone() {
            SalesNoteLine bypass = aLine(new LineHierarchy(new LineNumber(3), null, null, true));
            SalesNoteLineEntity entity = SalesNoteLineEntityMapper.toEntity(bypass, aEuroNote(), LINE_ID);

            SalesNoteLine line = SalesNoteLineEntityMapper.toDomain(entity);

            assertThat(line.role()).isEqualTo(LineRole.STANDALONE);
            assertThat(line.parentLineNumber()).isEmpty();
            assertThat(line.isMainComponent()).isFalse();
        }
    }

    @Nested
    @DisplayName("toEntity of an incoherent hierarchy")
    class IncoherentHierarchies {

        @Test
        @DisplayName("a container role with a parent loses the parent on the write path")
        void a_container_role_with_a_parent_loses_the_parent_on_write() {
            SalesNoteLineEntity entity = aMappedLine(
                    new LineHierarchy(new LineNumber(3), LineRole.PACK_HEADER,
                            Optional.of(new LineNumber(PARENT_LINE_NUMBER)), false));

            assertThat(entity.getItem().getComentar()).contains("\"role\":\"PACK_HEADER\"");
            assertThat(entity.getItem().getComentar()).contains("\"parentLineNumber\":null");
        }

        @Test
        @DisplayName("a container role with a parent loses the parent on the read path")
        void a_container_role_with_a_parent_loses_the_parent_on_read() {
            SalesNoteLineEntity entity = aMappedLine(
                    new LineHierarchy(new LineNumber(3), LineRole.PACK_HEADER,
                            Optional.of(new LineNumber(PARENT_LINE_NUMBER)), false));

            SalesNoteLine line = SalesNoteLineEntityMapper.toDomain(entity);

            assertThat(line.role()).isEqualTo(LineRole.PACK_HEADER);
            assertThat(line.parentLineNumber()).isEmpty();
        }

        @Test
        @DisplayName("the main flag outside a pack component is dropped on the write path")
        void the_main_flag_outside_a_pack_component_is_dropped_on_write() {
            SalesNoteLineEntity entity = aMappedLine(
                    new LineHierarchy(new LineNumber(3), LineRole.WORKSHOP_EXTENSION,
                            Optional.of(new LineNumber(PARENT_LINE_NUMBER)), true));

            assertThat(entity.getItem().getComentar()).contains("\"mainComponent\":false");
        }

        @Test
        @DisplayName("the main flag outside a pack component is dropped on the read path")
        void the_main_flag_outside_a_pack_component_is_dropped_on_read() {
            SalesNoteLineEntity entity = aMappedLine(
                    new LineHierarchy(new LineNumber(3), LineRole.WORKSHOP_EXTENSION,
                            Optional.of(new LineNumber(PARENT_LINE_NUMBER)), true));

            SalesNoteLine line = SalesNoteLineEntityMapper.toDomain(entity);

            assertThat(line.role()).isEqualTo(LineRole.WORKSHOP_EXTENSION);
            assertThat(line.parentLineNumber().get().value()).isEqualTo(PARENT_LINE_NUMBER);
            assertThat(line.isMainComponent()).isFalse();
        }

        @Test
        @DisplayName("a self parent degrades to a standalone line without parent")
        void a_self_parent_degrades_to_standalone() {
            SalesNoteLineEntity entity = aMappedLine(
                    new LineHierarchy(new LineNumber(3), LineRole.PACK_COMPONENT,
                            Optional.of(new LineNumber(3)), false));

            assertThat(entity.getItem().getComentar()).isEmpty();

            SalesNoteLine line = SalesNoteLineEntityMapper.toDomain(entity);

            assertThat(line.role()).isEqualTo(LineRole.STANDALONE);
            assertThat(line.parentLineNumber()).isEmpty();
            assertThat(line.isMainComponent()).isFalse();
        }

        @Test
        @DisplayName("a parent greater than the line degrades to a standalone line without parent")
        void a_parent_greater_than_the_line_degrades_to_standalone() {
            SalesNoteLineEntity entity = aMappedLine(
                    new LineHierarchy(new LineNumber(2), LineRole.PACK_COMPONENT,
                            Optional.of(new LineNumber(5)), false));

            assertThat(entity.getItem().getComentar()).isEmpty();

            SalesNoteLine line = SalesNoteLineEntityMapper.toDomain(entity);

            assertThat(line.role()).isEqualTo(LineRole.STANDALONE);
            assertThat(line.parentLineNumber()).isEmpty();
            assertThat(line.isMainComponent()).isFalse();
        }
    }

    @Nested
    @DisplayName("toDomain of a legacy or a malformed row")
    class LegacyRows {

        @Test
        @DisplayName("a legacy free text in COMENTAR is rehydrated as standalone")
        void a_legacy_free_text_is_rehydrated_as_standalone() {
            SalesNoteLineEntity entity = aMappedLine(LineHierarchy.standalone(LineNumber.create(PARENT_LINE_NUMBER)));
            entity.getItem().setComentar("legacy free text");

            SalesNoteLine line = SalesNoteLineEntityMapper.toDomain(entity);

            assertThat(line.role()).isEqualTo(LineRole.STANDALONE);
            assertThat(line.parentLineNumber()).isEmpty();
            assertThat(line.isMainComponent()).isFalse();
        }

        @Test
        @DisplayName("a null COMENTAR is rehydrated as standalone without throwing")
        void a_null_comment_is_rehydrated_as_standalone() {
            SalesNoteLineEntity entity = aMappedLine(LineHierarchy.standalone(LineNumber.create(PARENT_LINE_NUMBER)));
            entity.getItem().setComentar(null);

            assertThatNoException().isThrownBy(() -> SalesNoteLineEntityMapper.toDomain(entity));

            SalesNoteLine line = SalesNoteLineEntityMapper.toDomain(entity);
            assertThat(line.role()).isEqualTo(LineRole.STANDALONE);
            assertThat(line.parentLineNumber()).isEmpty();
        }

        @Test
        @DisplayName("an empty COMENTAR is rehydrated as standalone without throwing")
        void an_empty_comment_is_rehydrated_as_standalone() {
            SalesNoteLineEntity entity = aMappedLine(LineHierarchy.standalone(LineNumber.create(PARENT_LINE_NUMBER)));
            entity.getItem().setComentar("");

            assertThatNoException().isThrownBy(() -> SalesNoteLineEntityMapper.toDomain(entity));

            SalesNoteLine line = SalesNoteLineEntityMapper.toDomain(entity);
            assertThat(line.role()).isEqualTo(LineRole.STANDALONE);
            assertThat(line.parentLineNumber()).isEmpty();
        }

        @Test
        @DisplayName("a child role without a parent degrades to standalone")
        void a_child_role_without_parent_degrades_to_standalone() {
            SalesNoteLineEntity entity = aMappedLine(LineHierarchy.standalone(LineNumber.create(PARENT_LINE_NUMBER)));
            entity.getItem().setComentar("{\"role\":\"PACK_COMPONENT\",\"parentLineNumber\":null,"
                    + "\"mainComponent\":true}");

            SalesNoteLine line = SalesNoteLineEntityMapper.toDomain(entity);

            assertThat(line.role()).isEqualTo(LineRole.STANDALONE);
            assertThat(line.parentLineNumber()).isEmpty();
            assertThat(line.isMainComponent()).isFalse();
        }

        @Test
        @DisplayName("an envelope with an unknown role is rehydrated as standalone")
        void an_envelope_with_an_unknown_role_is_rehydrated_as_standalone() {
            SalesNoteLineEntity entity = aMappedLine(LineHierarchy.standalone(LineNumber.create(PARENT_LINE_NUMBER)));
            entity.getItem().setComentar("{\"role\":\"UNKNOWN_ROLE\",\"parentLineNumber\":null,"
                    + "\"mainComponent\":false}");

            SalesNoteLine line = SalesNoteLineEntityMapper.toDomain(entity);

            assertThat(line.role()).isEqualTo(LineRole.STANDALONE);
            assertThat(line.parentLineNumber()).isEmpty();
            assertThat(line.isMainComponent()).isFalse();
        }

        @Test
        @DisplayName("an envelope with a self parent is rehydrated as a standalone line")
        void an_envelope_with_a_self_parent_is_rehydrated_as_standalone() {
            SalesNoteLineEntity entity = aMappedLine(
                    new LineHierarchy(new LineNumber(3), LineRole.STANDALONE, Optional.empty(), false));
            entity.getItem().setComentar("{\"role\":\"PACK_COMPONENT\",\"parentLineNumber\":3,"
                    + "\"mainComponent\":false}");

            SalesNoteLine line = SalesNoteLineEntityMapper.toDomain(entity);

            assertThat(line.role()).isEqualTo(LineRole.STANDALONE);
            assertThat(line.parentLineNumber()).isEmpty();
            assertThat(line.isMainComponent()).isFalse();
        }

        @Test
        @DisplayName("an envelope with a parent greater than the line is rehydrated as a standalone line")
        void an_envelope_with_a_greater_parent_is_rehydrated_as_standalone() {
            SalesNoteLineEntity entity = aMappedLine(
                    new LineHierarchy(new LineNumber(2), LineRole.STANDALONE, Optional.empty(), false));
            entity.getItem().setComentar("{\"role\":\"PACK_COMPONENT\",\"parentLineNumber\":5,"
                    + "\"mainComponent\":false}");

            SalesNoteLine line = SalesNoteLineEntityMapper.toDomain(entity);

            assertThat(line.role()).isEqualTo(LineRole.STANDALONE);
            assertThat(line.parentLineNumber()).isEmpty();
            assertThat(line.isMainComponent()).isFalse();
        }
    }

    @Nested
    @DisplayName("toDomain of a whole albaran")
    class AlbaranRows {

        @Test
        @DisplayName("a legacy albaran rehydrates the parent as a pack header and the child under it")
        void a_legacy_albaran_rehydrates_the_parent_and_the_child() {
            List<SalesNoteLineEntity> entities = List.of(
                    aLegacyLine(1, "SKU-PARENT", ""),
                    aLegacyLine(2, "SKU-CHILD", "SKU-PARENT"));

            List<SalesNoteLine> lines = SalesNoteLineEntityMapper.toDomain(entities, Currency.EUR,
                    BigDecimal.ONE, null);

            assertThat(lines.get(0).role()).isEqualTo(LineRole.PACK_HEADER);
            assertThat(lines.get(0).parentLineNumber()).isEmpty();
            assertThat(lines.get(1).role()).isEqualTo(LineRole.WORKSHOP_EXTENSION);
            assertThat(lines.get(1).parentLineNumber().get().value()).isEqualTo(1);
        }

        @Test
        @DisplayName("a legacy line mapped on its own is rehydrated as standalone")
        void a_legacy_line_mapped_on_its_own_is_rehydrated_as_standalone() {
            SalesNoteLine line = SalesNoteLineEntityMapper.toDomain(aLegacyLine(2, "SKU-CHILD", "SKU-PARENT"));

            assertThat(line.role()).isEqualTo(LineRole.STANDALONE);
            assertThat(line.parentLineNumber()).isEmpty();
        }

        @Test
        @DisplayName("a modern albaran keeps the roles of its lines")
        void a_modern_albaran_keeps_the_roles_of_its_lines() {
            List<SalesNoteLineEntity> entities = List.of(
                    aMappedLine(LineHierarchy.packHeader(LineNumber.create(PARENT_LINE_NUMBER))),
                    aMappedLine(LineHierarchy.packComponent(LineNumber.create(COMPONENT_LINE_NUMBER),
                            LineNumber.create(PARENT_LINE_NUMBER), false)));

            List<SalesNoteLine> lines = SalesNoteLineEntityMapper.toDomain(entities, Currency.EUR,
                    BigDecimal.ONE, null);

            assertThat(lines.get(0).role()).isEqualTo(LineRole.PACK_HEADER);
            assertThat(lines.get(1).role()).isEqualTo(LineRole.PACK_COMPONENT);
            assertThat(lines.get(1).parentLineNumber().get().value()).isEqualTo(PARENT_LINE_NUMBER);
        }

        @Test
        @DisplayName("a scrambled legacy albaran keeps the hierarchy aligned with its lines")
        void a_scrambled_legacy_albaran_keeps_the_hierarchy_aligned_with_its_lines() {
            List<SalesNoteLineEntity> entities = List.of(
                    aLegacyLine(2, "SKU-CHILD", "SKU-PARENT"),
                    aLegacyLine(1, "SKU-PARENT", ""));

            List<SalesNoteLine> lines = SalesNoteLineEntityMapper.toDomain(entities, Currency.EUR,
                    BigDecimal.ONE, null);

            assertThat(lines.get(0).role()).isEqualTo(LineRole.WORKSHOP_EXTENSION);
            assertThat(lines.get(0).parentLineNumber().get().value()).isEqualTo(1);
            assertThat(lines.get(1).role()).isEqualTo(LineRole.PACK_HEADER);
        }

        @Test
        @DisplayName("a null or empty list of lines returns an empty result")
        void a_null_or_empty_list_of_lines_returns_an_empty_result() {
            assertThat(SalesNoteLineEntityMapper.toDomain((List<SalesNoteLineEntity>) null, Currency.EUR,
                    BigDecimal.ONE, null)).isEmpty();
            assertThat(SalesNoteLineEntityMapper.toDomain(List.of(), Currency.EUR,
                    BigDecimal.ONE, null)).isEmpty();
        }

        @Test
        @DisplayName("a line without an item group is rehydrated with the absent values")
        void a_line_without_an_item_group_is_rehydrated_with_the_absent_values() {
            SalesNoteLineEntity entity = aLegacyLine(1, "SKU-PARENT", "");
            entity.setItem(null);

            assertThatNoException().isThrownBy(() -> SalesNoteLineEntityMapper.toDomain(entity));

            SalesNoteLine line = SalesNoteLineEntityMapper.toDomain(entity);

            assertThat(line.role()).isEqualTo(LineRole.STANDALONE);
            assertThat(line.sku()).isNull();
            assertThat(line.description()).isNull();
            assertThat(line.quantity()).isNull();
            assertThat(line.intrastatCode()).isEmpty();
        }

        @Test
        @DisplayName("a line without an item group does not break the read of a whole albaran")
        void a_line_without_an_item_group_does_not_break_the_read_of_a_whole_albaran() {
            SalesNoteLineEntity withoutItem = aLegacyLine(1, "SKU-PARENT", "");
            withoutItem.setItem(null);
            List<SalesNoteLineEntity> entities = List.of(withoutItem,
                    aLegacyLine(2, "SKU-CHILD", "SKU-PARENT"));

            assertThatNoException().isThrownBy(() -> SalesNoteLineEntityMapper.toDomain(entities,
                    Currency.EUR, BigDecimal.ONE, null));

            List<SalesNoteLine> lines = SalesNoteLineEntityMapper.toDomain(entities, Currency.EUR,
                    BigDecimal.ONE, null);

            assertThat(lines.get(0).sku()).isNull();
            assertThat(lines.get(0).role()).isEqualTo(LineRole.STANDALONE);
            // Without its item group the line holds neither an article code nor a comment, so it
            // cannot be the parent of the legacy reference of the other line.
            assertThat(lines.get(1).role()).isEqualTo(LineRole.STANDALONE);
            assertThat(lines.get(1).parentLineNumber()).isEmpty();
        }

        @Test
        @DisplayName("a line without an identification group does not break the read path")
        void a_line_without_an_identification_group_does_not_break_the_read_path() {
            SalesNoteLineEntity entity = aLegacyLine(1, "SKU-PARENT", "");
            entity.setIdentification(null);

            assertThatNoException().isThrownBy(() -> SalesNoteLineEntityMapper.toDomain(entity));

            SalesNoteLine line = SalesNoteLineEntityMapper.toDomain(entity);

            assertThat(line.role()).isEqualTo(LineRole.STANDALONE);
            assertThat(line.parentLineNumber()).isEmpty();
        }

        private SalesNoteLineEntity aLegacyLine(int numlin, String codart, String comentar) {
            SalesNoteLineEntity entity = new SalesNoteLineEntity();
            entity.getIdentification().setNumlin(numlin);
            entity.getItem().setCodart(codart);
            entity.getItem().setComentar(comentar);
            return entity;
        }
    }

    // ====================================================================
    // Fixtures
    // ====================================================================

    private static SalesNoteLineEntity aMappedLine(LineHierarchy hierarchy) {
        return SalesNoteLineEntityMapper.toEntity(aLine(hierarchy), aEuroNote(), LINE_ID);
    }

    private static SalesNoteLineEntity aMappedLineWithHeading(LineHierarchy hierarchy) {
        return SalesNoteLineEntityMapper.toEntity(aLineWithHeading(hierarchy), aEuroNote(), LINE_ID);
    }

    private static SalesNoteLine aLine(LineHierarchy hierarchy) {
        return aLine(hierarchy, null);
    }

    private static SalesNoteLine aLineWithHeading(LineHierarchy hierarchy) {
        return aLine(hierarchy, IntrastatCode.create("8471.30"));
    }

    private static SalesNoteLine aLine(LineHierarchy hierarchy, IntrastatCode intrastatCode) {
        return new SalesNoteLine(
                hierarchy,
                ProductSku.create("SKU-1"),
                LineDescription.create("Description 1"),
                Weight.create(new BigDecimal("1.000")),
                Optional.ofNullable(intrastatCode),
                Quantity.create(new BigDecimal("2")),
                WarrantyCoverage.none(),
                LineCommercialPricing.create(amount("60.00", Currency.EUR), amount("100.00", Currency.EUR),
                        LineDiscount.none(), Quantity.create(new BigDecimal("2"))),
                LineTaxInfo.create(ProductVatType.STANDARD, VatRate.create(new BigDecimal("21.00"))),
                List.of(),
                List.of());
    }

    private static SalesNote aEuroNote() {
        Currency currency = Currency.EUR;
        DocumentTotals totals = DocumentTotals.create(amount("200.00", currency), amount("42.00", currency),
                amount("0.00", currency), amount("242.00", currency),
                List.of(new VatBreakdownLine(ProductVatType.STANDARD, VatRate.create(new BigDecimal("21.00")),
                        amount("200.00", currency), amount("42.00", currency), amount("242.00", currency))));
        return SalesNote.create(
                Exercise.create(EXERCISE),
                BillingSeries.MAIN,
                NoteNumber.create(NOTE_NUMBER),
                DocumentDates.create(Date.of(ISSUE_DATE), Date.of(ISSUE_DATE), Date.of(ORDER_DATE)),
                References.create(
                        NoteReference.create("ORDER-1"),
                        NoteReference.create(CUSTOMER_ORDER_REFERENCE),
                        NoteReference.create("12345")),
                SalesCustomer.create(Code.create(CUSTOMER_CODE), TradeName.create("ACME")),
                null,
                PaymentMethod.create(PaymentMethodName.create("Transfer"),
                        PaymentDays.of(List.of(10, 20)), PaymentIntervalDays.create(30),
                        NumberOfPayments.create(2)),
                BillingType.MONTHLY,
                TaxConfiguration.create(VatRegime.of("RE"), VatExemption.NONE,
                        DocumentVatRates.create(Map.of(ProductVatType.STANDARD,
                                VatRate.create(new BigDecimal("21.00")))), null),
                totals,
                ShippingDetails.create(
                        TransportType.PAID,
                        Address.create("CALLE", "Principal", "1", null, null, "A Coruña", "15010", "A Coruña",
                                "ES", "España"),
                        Carrier.create(Code.create(7), ShippingServiceName.create("SEUR")),
                        PackageCount.create(2),
                        Weight.create(new BigDecimal("2.500")),
                        Tracking.create("TRK-123", "https://tracking.example.com/1"),
                        null),
                DocumentObservations.create(ObservationText.create("public observation"),
                        ObservationText.create("internal observation")),
                DocumentCurrency.create(currency, BigDecimal.ONE),
                List.of(aLine(LineHierarchy.standalone(LineNumber.create(PARENT_LINE_NUMBER)))));
    }

    private static Amount amount(String value, Currency currency) {
        return Amount.create(new BigDecimal(value), currency);
    }
}
