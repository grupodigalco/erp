package com.digalco.erp.sales.note.infrastructure.erp.wingest.mapper.hierarchy;

import com.digalco.erp.sales.note.domain.valueobjects.LineHierarchy;
import com.digalco.erp.sales.note.domain.valueobjects.LineRole;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.entity.SalesNoteLineEntity;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNoException;

@DisplayName("Line hierarchy rehydration resolver (format selection per albaran)")
class LineHierarchyRehydrationResolverTest {

    private static final String ENVELOPE = "{\"role\":\"PACK_HEADER\",\"parentLineNumber\":null,"
            + "\"mainComponent\":false}";

    @Test
    @DisplayName("an albaran with an envelope selects the modern strategy")
    void an_albaran_with_an_envelope_selects_the_modern_strategy() {
        assertThat(LineHierarchyRehydrationResolver.select(List.of(aLine(1, ENVELOPE))))
                .isInstanceOf(ModernJsonLineHierarchyStrategy.class);
    }

    @Test
    @DisplayName("an albaran without an envelope selects the legacy strategy")
    void an_albaran_without_an_envelope_selects_the_legacy_strategy() {
        assertThat(LineHierarchyRehydrationResolver.select(List.of(aLine(1, "legacy free text"))))
                .isInstanceOf(LegacySkuReferenceLineHierarchyStrategy.class);
    }

    @Test
    @DisplayName("a mixed albaran selects the modern strategy for the whole albaran")
    void a_mixed_albaran_selects_the_modern_strategy_for_the_whole_albaran() {
        List<SalesNoteLineEntity> entities = List.of(aLine(1, ENVELOPE), aLine(2, "SKU-PARENT"));

        assertThat(LineHierarchyRehydrationResolver.select(entities))
                .isInstanceOf(ModernJsonLineHierarchyStrategy.class);

        List<LineHierarchy> hierarchies = LineHierarchyRehydrationResolver.resolve(entities);

        assertThat(hierarchies.get(1).role()).isEqualTo(LineRole.STANDALONE);
        assertThat(hierarchies.get(1).parentLineNumber()).isEmpty();
    }

    @Test
    @DisplayName("a legacy albaran with a JSON row without the role field still selects the legacy strategy")
    void a_legacy_albaran_with_a_json_row_without_the_role_field_selects_the_legacy_strategy() {
        List<SalesNoteLineEntity> entities = List.of(
                aLine(1, "SKU-PARENT", ""),
                aLine(2, "SKU-CHILD", "SKU-PARENT"),
                aLine(3, "SKU-OTHER", "{\"foo\":1}"));

        assertThat(LineHierarchyRehydrationResolver.select(entities))
                .isInstanceOf(LegacySkuReferenceLineHierarchyStrategy.class);

        List<LineHierarchy> hierarchies = LineHierarchyRehydrationResolver.resolve(entities);

        assertThat(hierarchies.get(0).role()).isEqualTo(LineRole.PACK_HEADER);
        assertThat(hierarchies.get(1).role()).isEqualTo(LineRole.WORKSHOP_EXTENSION);
        assertThat(hierarchies.get(1).parentLineNumber().get().value()).isEqualTo(1);
    }

    @Test
    @DisplayName("a null or empty list selects the modern strategy and returns an empty result")
    void a_null_or_empty_list_selects_the_modern_strategy_and_returns_an_empty_result() {
        assertThat(LineHierarchyRehydrationResolver.select(null))
                .isInstanceOf(ModernJsonLineHierarchyStrategy.class);
        assertThat(LineHierarchyRehydrationResolver.select(List.of()))
                .isInstanceOf(ModernJsonLineHierarchyStrategy.class);

        assertThat(LineHierarchyRehydrationResolver.resolve(null)).isEmpty();
        assertThat(LineHierarchyRehydrationResolver.resolve(List.of())).isEmpty();
    }

    @Test
    @DisplayName("a null entity does not break the selection")
    void a_null_entity_does_not_break_the_selection() {
        assertThatNoException().isThrownBy(() -> LineHierarchyRehydrationResolver.select(
                java.util.Arrays.asList(aLine(1, ENVELOPE), null)));

        assertThat(LineHierarchyRehydrationResolver.select(java.util.Arrays.asList(aLine(1, ENVELOPE), null)))
                .isInstanceOf(ModernJsonLineHierarchyStrategy.class);
    }

    private static SalesNoteLineEntity aLine(Integer numlin, String comentar) {
        return aLine(numlin, null, comentar);
    }

    private static SalesNoteLineEntity aLine(Integer numlin, String codart, String comentar) {
        SalesNoteLineEntity entity = new SalesNoteLineEntity();
        entity.getIdentification().setNumlin(numlin);
        entity.getItem().setCodart(codart);
        entity.getItem().setComentar(comentar);
        return entity;
    }
}
