package com.digalco.erp.sales.note.domain.valueobjects;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.digalco.erp.sales.note.domain.exception.InvalidSalesNoteException;
import com.digalco.erp.sales.note.domain.exception.InvalidSalesNoteValueException;
import com.digalco.erp.shared.domain.valueobjects.line.LineNumber;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("LineHierarchy value object")
class LineHierarchyTest {

    private static final LineNumber LINE = LineNumber.create(1);

    private static final LineNumber PARENT = LineNumber.create(1);

    @Test
    @DisplayName("standalone has no parent and is not the main component")
    void standalone_has_no_parent_and_is_not_the_main_component() {
        LineHierarchy hierarchy = LineHierarchy.standalone(LINE);

        assertThat(hierarchy.lineNumber()).isEqualTo(LINE);
        assertThat(hierarchy.role()).isEqualTo(LineRole.STANDALONE);
        assertThat(hierarchy.parentLineNumber()).isEmpty();
        assertThat(hierarchy.isMainComponent()).isFalse();
    }

    @Test
    @DisplayName("pack header has no parent and is not the main component")
    void pack_header_has_no_parent_and_is_not_the_main_component() {
        LineHierarchy hierarchy = LineHierarchy.packHeader(LINE);

        assertThat(hierarchy.role()).isEqualTo(LineRole.PACK_HEADER);
        assertThat(hierarchy.parentLineNumber()).isEmpty();
        assertThat(hierarchy.isMainComponent()).isFalse();
    }

    @Test
    @DisplayName("pack component keeps the parent line number")
    void pack_component_keeps_the_parent_line_number() {
        LineHierarchy hierarchy = LineHierarchy.packComponent(LineNumber.create(2), PARENT, false);

        assertThat(hierarchy.role()).isEqualTo(LineRole.PACK_COMPONENT);
        assertThat(hierarchy.parentLineNumber()).contains(PARENT);
        assertThat(hierarchy.isMainComponent()).isFalse();
    }

    @Test
    @DisplayName("pack component can be the main component")
    void pack_component_can_be_the_main_component() {
        LineHierarchy hierarchy = LineHierarchy.packComponent(LineNumber.create(2), PARENT, true);

        assertThat(hierarchy.isMainComponent()).isTrue();
    }

    @Test
    @DisplayName("workshop extension keeps the parent line number and is not the main component")
    void workshop_extension_keeps_the_parent_line_number_and_is_not_the_main_component() {
        LineHierarchy hierarchy = LineHierarchy.workshopExtension(LineNumber.create(2), PARENT);

        assertThat(hierarchy.role()).isEqualTo(LineRole.WORKSHOP_EXTENSION);
        assertThat(hierarchy.parentLineNumber()).contains(PARENT);
        assertThat(hierarchy.isMainComponent()).isFalse();
    }

    @Test
    @DisplayName("warranty extension keeps the parent line number and is not the main component")
    void warranty_extension_keeps_the_parent_line_number_and_is_not_the_main_component() {
        LineHierarchy hierarchy = LineHierarchy.warrantyExtension(LineNumber.create(2), PARENT);

        assertThat(hierarchy.role()).isEqualTo(LineRole.WARRANTY_EXTENSION);
        assertThat(hierarchy.parentLineNumber()).contains(PARENT);
        assertThat(hierarchy.isMainComponent()).isFalse();
    }

    @Test
    @DisplayName("pack component without a parent line number is rejected")
    void pack_component_without_a_parent_line_number_is_rejected() {
        assertThatThrownBy(() -> LineHierarchy.packComponent(LineNumber.create(2), null, false))
                .isInstanceOf(InvalidSalesNoteException.class)
                .hasMessageContaining("parentLineNumber");
    }

    @Test
    @DisplayName("workshop extension without a parent line number is rejected")
    void workshop_extension_without_a_parent_line_number_is_rejected() {
        assertThatThrownBy(() -> LineHierarchy.workshopExtension(LineNumber.create(2), null))
                .isInstanceOf(InvalidSalesNoteException.class)
                .hasMessageContaining("parentLineNumber");
    }

    @Test
    @DisplayName("warranty extension without a parent line number is rejected")
    void warranty_extension_without_a_parent_line_number_is_rejected() {
        assertThatThrownBy(() -> LineHierarchy.warrantyExtension(LineNumber.create(2), null))
                .isInstanceOf(InvalidSalesNoteException.class)
                .hasMessageContaining("parentLineNumber");
    }

    @Test
    @DisplayName("a line that is its own parent is rejected")
    void a_line_that_is_its_own_parent_is_rejected() {
        LineNumber line = LineNumber.create(3);

        assertThatThrownBy(() -> LineHierarchy.packComponent(line, line, false))
                .isInstanceOf(InvalidSalesNoteValueException.class)
                .hasMessageContaining("must not be its own parent");
    }

    @Test
    @DisplayName("the main component flag on a standalone line is rejected")
    void the_main_component_flag_on_a_standalone_line_is_rejected() {
        assertThatThrownBy(() -> LineHierarchy.create(LINE, LineRole.STANDALONE, Optional.empty(), true))
                .isInstanceOf(InvalidSalesNoteValueException.class)
                .hasMessageContaining("main component");
    }

    @Test
    @DisplayName("the main component flag on a pack header is rejected")
    void the_main_component_flag_on_a_pack_header_is_rejected() {
        assertThatThrownBy(() -> LineHierarchy.create(LINE, LineRole.PACK_HEADER, Optional.empty(), true))
                .isInstanceOf(InvalidSalesNoteValueException.class)
                .hasMessageContaining("main component");
    }

    @Test
    @DisplayName("a pack component without a parent line number is rejected")
    void a_pack_component_without_a_parent_line_number_is_rejected() {
        assertThatThrownBy(() -> LineHierarchy.create(LineNumber.create(2), LineRole.PACK_COMPONENT,
                Optional.empty(), false))
                .isInstanceOf(InvalidSalesNoteValueException.class)
                .hasMessageContaining("parent line number");
    }

    @Test
    @DisplayName("a hierarchy with a null role is rejected")
    void a_hierarchy_with_a_null_role_is_rejected() {
        assertThatThrownBy(() -> LineHierarchy.create(LINE, null, Optional.empty(), false))
                .isInstanceOf(InvalidSalesNoteException.class)
                .hasMessageContaining("role");
    }

    @Test
    @DisplayName("a hierarchy with a null line number is rejected")
    void a_hierarchy_with_a_null_line_number_is_rejected() {
        assertThatThrownBy(() -> LineHierarchy.create(null, LineRole.STANDALONE, Optional.empty(), false))
                .isInstanceOf(InvalidSalesNoteException.class)
                .hasMessageContaining("lineNumber");
    }
}
