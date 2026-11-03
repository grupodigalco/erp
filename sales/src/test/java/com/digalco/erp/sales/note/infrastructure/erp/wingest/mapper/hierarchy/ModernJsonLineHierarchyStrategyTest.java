package com.digalco.erp.sales.note.infrastructure.erp.wingest.mapper.hierarchy;

import com.digalco.erp.sales.note.domain.valueobjects.LineHierarchy;
import com.digalco.erp.sales.note.domain.valueobjects.LineRole;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.entity.SalesNoteLineEntity;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("Modern JSON line hierarchy strategy (COMENTAR envelope)")
class ModernJsonLineHierarchyStrategyTest {

    private final ModernJsonLineHierarchyStrategy strategy = new ModernJsonLineHierarchyStrategy();

    @Test
    @DisplayName("a line with an envelope keeps its role, its parent and the main flag")
    void a_line_with_an_envelope_keeps_its_role_its_parent_and_the_main_flag() {
        List<LineHierarchy> hierarchies = strategy.resolve(
                List.of(aLine(2, "{\"role\":\"PACK_COMPONENT\",\"parentLineNumber\":1,"
                        + "\"mainComponent\":true}")));

        assertThat(hierarchies.get(0).role()).isEqualTo(LineRole.PACK_COMPONENT);
        assertThat(hierarchies.get(0).parentLineNumber()).isPresent();
        assertThat(hierarchies.get(0).parentLineNumber().get().value()).isEqualTo(1);
        assertThat(hierarchies.get(0).isMainComponent()).isTrue();
    }

    @Test
    @DisplayName("a line without an envelope is rehydrated as standalone")
    void a_line_without_an_envelope_is_rehydrated_as_standalone() {
        List<LineHierarchy> hierarchies = strategy.resolve(List.of(aLine(1, "legacy free text")));

        assertThat(hierarchies.get(0).role()).isEqualTo(LineRole.STANDALONE);
        assertThat(hierarchies.get(0).parentLineNumber()).isEmpty();
        assertThat(hierarchies.get(0).isMainComponent()).isFalse();
    }

    @Test
    @DisplayName("the result stays aligned with the input")
    void the_result_stays_aligned_with_the_input() {
        List<LineHierarchy> hierarchies = strategy.resolve(List.of(
                aLine(1, "{\"role\":\"PACK_HEADER\",\"parentLineNumber\":null,\"mainComponent\":false}"),
                aLine(2, null)));

        assertThat(hierarchies.get(0).role()).isEqualTo(LineRole.PACK_HEADER);
        assertThat(hierarchies.get(1).role()).isEqualTo(LineRole.STANDALONE);
    }

    private static SalesNoteLineEntity aLine(Integer numlin, String comentar) {
        SalesNoteLineEntity entity = new SalesNoteLineEntity();
        entity.getIdentification().setNumlin(numlin);
        entity.getItem().setComentar(comentar);
        return entity;
    }
}
