package com.digalco.erp.sales.note.infrastructure.erp.wingest.mapper.hierarchy;

import com.digalco.erp.sales.note.domain.valueobjects.LineHierarchy;
import com.digalco.erp.sales.note.domain.valueobjects.LineRole;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.entity.SalesNoteLineEntity;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNoException;

@DisplayName("Legacy SKU reference line hierarchy strategy (COMENTAR pointing at the parent CODART)")
class LegacySkuReferenceLineHierarchyStrategyTest {

    private static final String PARENT_SKU = "SKU-PARENT";
    private static final String CHILD_SKU = "SKU-CHILD";

    private final LegacySkuReferenceLineHierarchyStrategy strategy = new LegacySkuReferenceLineHierarchyStrategy();

    @Test
    @DisplayName("a line with an empty COMENTAR is rehydrated as standalone")
    void a_line_with_an_empty_comment_is_rehydrated_as_standalone() {
        List<LineHierarchy> hierarchies = strategy.resolve(List.of(aLine(1, PARENT_SKU, "")));

        assertThat(hierarchies).hasSize(1);
        assertThat(hierarchies.get(0).role()).isEqualTo(LineRole.STANDALONE);
        assertThat(hierarchies.get(0).parentLineNumber()).isEmpty();
        assertThat(hierarchies.get(0).isMainComponent()).isFalse();
    }

    @Test
    @DisplayName("a child pointing at the parent CODART rehydrates the parent as a pack header")
    void a_child_pointing_at_the_parent_sku_rehydrates_the_parent_as_pack_header() {
        List<LineHierarchy> hierarchies = strategy.resolve(
                List.of(aLine(1, PARENT_SKU, ""), aLine(2, CHILD_SKU, PARENT_SKU)));

        assertThat(hierarchies.get(0).role()).isEqualTo(LineRole.PACK_HEADER);
        assertThat(hierarchies.get(0).parentLineNumber()).isEmpty();
        assertThat(hierarchies.get(1).role()).isEqualTo(LineRole.WORKSHOP_EXTENSION);
        assertThat(hierarchies.get(1).parentLineNumber()).isPresent();
        assertThat(hierarchies.get(1).parentLineNumber().get().value()).isEqualTo(1);
    }

    @Test
    @DisplayName("a parent holding its own CODART never points at itself")
    void a_parent_holding_its_own_sku_never_points_at_itself() {
        List<LineHierarchy> hierarchies = strategy.resolve(
                List.of(aLine(1, PARENT_SKU, PARENT_SKU), aLine(2, CHILD_SKU, PARENT_SKU)));

        assertThat(hierarchies.get(0).role()).isEqualTo(LineRole.PACK_HEADER);
        assertThat(hierarchies.get(0).parentLineNumber()).isEmpty();
        assertThat(hierarchies.get(1).role()).isEqualTo(LineRole.WORKSHOP_EXTENSION);
        assertThat(hierarchies.get(1).parentLineNumber().get().value()).isEqualTo(1);
    }

    @Test
    @DisplayName("a line pointing at an unknown CODART is rehydrated as standalone")
    void a_line_pointing_at_an_unknown_sku_is_rehydrated_as_standalone() {
        List<LineHierarchy> hierarchies = strategy.resolve(
                List.of(aLine(1, PARENT_SKU, ""), aLine(2, CHILD_SKU, "SKU-UNKNOWN")));

        assertThat(hierarchies.get(1).role()).isEqualTo(LineRole.STANDALONE);
        assertThat(hierarchies.get(1).parentLineNumber()).isEmpty();
    }

    @Test
    @DisplayName("a line pointing at a later CODART is rehydrated as standalone")
    void a_line_pointing_at_a_later_sku_is_rehydrated_as_standalone() {
        List<LineHierarchy> hierarchies = strategy.resolve(
                List.of(aLine(1, CHILD_SKU, PARENT_SKU), aLine(2, PARENT_SKU, "")));

        assertThat(hierarchies.get(0).role()).isEqualTo(LineRole.STANDALONE);
        assertThat(hierarchies.get(0).parentLineNumber()).isEmpty();
    }

    @Test
    @DisplayName("a parent without a line number is processed last and is never pointed at")
    void a_parent_without_a_line_number_is_processed_last_and_is_never_pointed_at() {
        List<LineHierarchy> hierarchies = strategy.resolve(
                List.of(aLine(null, PARENT_SKU, ""), aLine(2, CHILD_SKU, PARENT_SKU)));

        assertThat(hierarchies.get(0).role()).isEqualTo(LineRole.STANDALONE);
        assertThat(hierarchies.get(0).parentLineNumber()).isEmpty();
        assertThat(hierarchies.get(1).role()).isEqualTo(LineRole.STANDALONE);
        assertThat(hierarchies.get(1).parentLineNumber()).isEmpty();
    }

    @Test
    @DisplayName("a child whose parent has no line number degrades to standalone")
    void a_child_whose_parent_has_no_line_number_degrades_to_standalone() {
        List<LineHierarchy> hierarchies = strategy.resolve(
                List.of(aLine(null, PARENT_SKU, ""), aLine(null, CHILD_SKU, PARENT_SKU)));

        assertThat(hierarchies.get(0).role()).isEqualTo(LineRole.PACK_HEADER);
        assertThat(hierarchies.get(0).parentLineNumber()).isEmpty();
        assertThat(hierarchies.get(1).role()).isEqualTo(LineRole.STANDALONE);
        assertThat(hierarchies.get(1).parentLineNumber()).isEmpty();
    }

    @Test
    @DisplayName("a line that is a child and a parent becomes the container of its own child")
    void a_line_that_is_a_child_and_a_parent_becomes_the_container_of_its_own_child() {
        List<LineHierarchy> hierarchies = strategy.resolve(
                List.of(aLine(1, PARENT_SKU, ""),
                        aLine(2, CHILD_SKU, PARENT_SKU),
                        aLine(3, "SKU-GRANDCHILD", CHILD_SKU)));

        assertThat(hierarchies.get(0).role()).isEqualTo(LineRole.PACK_HEADER);
        assertThat(hierarchies.get(1).role()).isEqualTo(LineRole.PACK_HEADER);
        assertThat(hierarchies.get(2).role()).isEqualTo(LineRole.WORKSHOP_EXTENSION);
        assertThat(hierarchies.get(2).parentLineNumber().get().value()).isEqualTo(2);
    }

    @Test
    @DisplayName("a child with the same line number as its parent degrades to standalone")
    void a_child_with_the_same_line_number_as_its_parent_degrades_to_standalone() {
        List<LineHierarchy> hierarchies = strategy.resolve(
                List.of(aLine(1, PARENT_SKU, ""), aLine(1, CHILD_SKU, PARENT_SKU)));

        assertThat(hierarchies.get(0).role()).isEqualTo(LineRole.PACK_HEADER);
        assertThat(hierarchies.get(1).role()).isEqualTo(LineRole.STANDALONE);
        assertThat(hierarchies.get(1).parentLineNumber()).isEmpty();
    }

    @Test
    @DisplayName("two lines sharing the same CODART keep the first one as the parent")
    void two_lines_sharing_the_same_sku_keep_the_first_one_as_the_parent() {
        List<LineHierarchy> hierarchies = strategy.resolve(
                List.of(aLine(1, PARENT_SKU, ""), aLine(2, PARENT_SKU, ""), aLine(3, CHILD_SKU, PARENT_SKU)));

        assertThat(hierarchies.get(0).role()).isEqualTo(LineRole.PACK_HEADER);
        assertThat(hierarchies.get(1).role()).isEqualTo(LineRole.STANDALONE);
        assertThat(hierarchies.get(2).role()).isEqualTo(LineRole.WORKSHOP_EXTENSION);
        assertThat(hierarchies.get(2).parentLineNumber().get().value()).isEqualTo(1);
    }

    @Test
    @DisplayName("two children pointing at the same parent share a single pack header")
    void two_children_pointing_at_the_same_parent_share_a_single_pack_header() {
        List<LineHierarchy> hierarchies = strategy.resolve(
                List.of(aLine(1, PARENT_SKU, ""), aLine(2, "SKU-B", PARENT_SKU), aLine(3, "SKU-C", PARENT_SKU)));

        assertThat(hierarchies.get(0).role()).isEqualTo(LineRole.PACK_HEADER);
        assertThat(hierarchies.get(1).role()).isEqualTo(LineRole.WORKSHOP_EXTENSION);
        assertThat(hierarchies.get(1).parentLineNumber().get().value()).isEqualTo(1);
        assertThat(hierarchies.get(2).role()).isEqualTo(LineRole.WORKSHOP_EXTENSION);
        assertThat(hierarchies.get(2).parentLineNumber().get().value()).isEqualTo(1);
    }

    @Test
    @DisplayName("the result stays aligned with the input when the input is not ordered by NUMLIN")
    void the_result_stays_aligned_with_the_input_when_it_is_not_ordered() {
        List<LineHierarchy> hierarchies = strategy.resolve(
                List.of(aLine(2, CHILD_SKU, PARENT_SKU), aLine(1, PARENT_SKU, "")));

        assertThat(hierarchies.get(0).role()).isEqualTo(LineRole.WORKSHOP_EXTENSION);
        assertThat(hierarchies.get(0).parentLineNumber().get().value()).isEqualTo(1);
        assertThat(hierarchies.get(1).role()).isEqualTo(LineRole.PACK_HEADER);
    }

    @Test
    @DisplayName("an empty list returns an empty result")
    void an_empty_list_returns_an_empty_result() {
        assertThat(strategy.resolve(List.of())).isEmpty();
    }

    @Test
    @DisplayName("a null line number and a null COMENTAR do not break the read path")
    void a_null_line_number_and_a_null_comment_do_not_break_the_read_path() {
        assertThatNoException().isThrownBy(() -> strategy.resolve(List.of(aLine(null, null, null))));

        List<LineHierarchy> hierarchies = strategy.resolve(List.of(aLine(null, null, null)));

        assertThat(hierarchies.get(0).role()).isEqualTo(LineRole.STANDALONE);
        assertThat(hierarchies.get(0).parentLineNumber()).isEmpty();
    }

    @Test
    @DisplayName("a line without an identification group does not break the read path")
    void a_line_without_an_identification_group_does_not_break_the_read_path() {
        SalesNoteLineEntity entity = aLine(1, PARENT_SKU, "");
        entity.setIdentification(null);

        assertThatNoException().isThrownBy(() -> strategy.resolve(List.of(entity)));

        List<LineHierarchy> hierarchies = strategy.resolve(List.of(entity));

        assertThat(hierarchies.get(0).role()).isEqualTo(LineRole.STANDALONE);
        assertThat(hierarchies.get(0).parentLineNumber()).isEmpty();
    }

    private static SalesNoteLineEntity aLine(Integer numlin, String codart, String comentar) {
        SalesNoteLineEntity entity = new SalesNoteLineEntity();
        entity.getIdentification().setNumlin(numlin);
        entity.getItem().setCodart(codart);
        entity.getItem().setComentar(comentar);
        return entity;
    }
}
