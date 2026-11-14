package com.digalco.erp.sales.note.domain.valueobjects;

import com.digalco.erp.sales.note.domain.exception.InvalidSalesNoteException;
import com.digalco.erp.sales.note.domain.exception.InvalidSalesNoteValueException;
import com.digalco.erp.shared.domain.valueobjects.line.LineNumber;
import java.util.Optional;

public record LineHierarchy(LineNumber lineNumber,
                            LineRole role,
                            Optional<LineNumber> parentLineNumber,
                            boolean isMainComponent) {

    public LineHierarchy {
        // Compact constructor intentionally empty. See ADR-007.
    }

    public static LineHierarchy standalone(LineNumber lineNumber) {
        return create(lineNumber, LineRole.STANDALONE, Optional.empty(), false);
    }

    public static LineHierarchy packHeader(LineNumber lineNumber) {
        return create(lineNumber, LineRole.PACK_HEADER, Optional.empty(), false);
    }

    public static LineHierarchy packComponent(LineNumber lineNumber, LineNumber parentLineNumber,
                                              boolean isMainComponent) {
        return create(lineNumber, LineRole.PACK_COMPONENT, Optional.of(requireParent(parentLineNumber)),
                isMainComponent);
    }

    public static LineHierarchy workshopExtension(LineNumber lineNumber, LineNumber parentLineNumber) {
        return create(lineNumber, LineRole.WORKSHOP_EXTENSION, Optional.of(requireParent(parentLineNumber)),
                false);
    }

    public static LineHierarchy warrantyExtension(LineNumber lineNumber, LineNumber parentLineNumber) {
        return create(lineNumber, LineRole.WARRANTY_EXTENSION, Optional.of(requireParent(parentLineNumber)),
                false);
    }

    public static LineHierarchy create(LineNumber lineNumber, LineRole role,
                                       Optional<LineNumber> parentLineNumber, boolean isMainComponent) {
        if (lineNumber == null) {
            throw new InvalidSalesNoteException("lineNumber");
        }
        if (role == null) {
            throw new InvalidSalesNoteException("role");
        }
        Optional<LineNumber> parent = parentLineNumber == null ? Optional.empty() : parentLineNumber;
        requireParent(role, parent);
        if (isMainComponent && role != LineRole.PACK_COMPONENT) {
            throw new InvalidSalesNoteValueException("isMainComponent", String.valueOf(isMainComponent),
                    "only a pack component can be the main component of its pack");
        }
        if (parent.isPresent() && parent.get().equals(lineNumber)) {
            throw new InvalidSalesNoteValueException("parentLineNumber", String.valueOf(parent.get().value()),
                    "a line must not be its own parent");
        }
        return new LineHierarchy(lineNumber, role, parent, isMainComponent);
    }

    // The role and its parent are only valid together: a child role without a parent and a
    // container role with a parent are impossible states.
    private static LineNumber requireParent(LineNumber parentLineNumber) {
        if (parentLineNumber == null) {
            throw new InvalidSalesNoteException("parentLineNumber");
        }
        return parentLineNumber;
    }

    private static void requireParent(LineRole role, Optional<LineNumber> parent) {
        boolean parentAllowed = role == LineRole.STANDALONE || role == LineRole.PACK_HEADER;
        if (parentAllowed && parent.isPresent()) {
            throw new InvalidSalesNoteValueException("parentLineNumber", String.valueOf(parent.get().value()),
                    "a " + role + " line must not have a parent line number");
        }
        if (!parentAllowed && parent.isEmpty()) {
            throw new InvalidSalesNoteValueException("parentLineNumber", null,
                    "a " + role + " line requires a parent line number");
        }
    }
}
