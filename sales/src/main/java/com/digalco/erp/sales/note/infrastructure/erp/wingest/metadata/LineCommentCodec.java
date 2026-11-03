package com.digalco.erp.sales.note.infrastructure.erp.wingest.metadata;

import com.digalco.erp.sales.note.domain.valueobjects.LineRole;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

import java.util.Optional;
import java.util.OptionalInt;

public final class LineCommentCodec {

    private static final JsonMapper MAPPER = JsonMapper.builder().build();

    private static final String ROLE_FIELD = "role";
    private static final String PARENT_FIELD = "parentLineNumber";
    private static final String MAIN_FIELD = "mainComponent";

    private LineCommentCodec() {
    }

    // The envelope is written defensively: a line built through the bypass path of ADR-007 can
    // carry a null role or a null parent, and the column is not nullable.
    public static String encode(LineCommentPayload payload) {
        LineHierarchyMetadata hierarchy = payload == null ? null : payload.hierarchy();
        if (hierarchy == null || hierarchy.role() == null) {
            hierarchy = LineHierarchyMetadata.standalone();
        }

        // The column carries the envelope only when the line carries information: a standalone line
        // keeps the empty text it had before, so the legacy Wingest screen and the printed delivery
        // note are not flooded with JSON.
        if (isInformationFree(hierarchy)) {
            return "";
        }

        ObjectNode root = MAPPER.createObjectNode();
        root.put(ROLE_FIELD, hierarchy.role().name());
        if (hierarchy.parentLineNumber() == null) {
            root.putNull(PARENT_FIELD);
        } else {
            root.put(PARENT_FIELD, hierarchy.parentLineNumber());
        }
        root.put(MAIN_FIELD, hierarchy.isMainComponent());
        return root.toString();
    }

    private static boolean isInformationFree(LineHierarchyMetadata hierarchy) {
        return hierarchy.role() == LineRole.STANDALONE
                && hierarchy.parentLineNumber() == null
                && !hierarchy.isMainComponent();
    }

    // The read path never throws: a text that is not an envelope is absent, and the caller falls
    // back to the legacy free text of the column (ADR-007).
    public static Optional<LineCommentPayload> decode(String raw) {
        if (raw == null || raw.isBlank()) {
            return Optional.empty();
        }
        try {
            JsonNode node = MAPPER.readTree(raw);
            if (node == null || !node.isObject()) {
                return Optional.empty();
            }
            return Optional.of(new LineCommentPayload(readMetadata(node)));
        } catch (RuntimeException e) {
            return Optional.empty();
        }
    }

    // An envelope always carries the role field: the writer always emits it. A JSON object
    // without that field is legacy content that happens to be JSON.
    public static boolean carriesEnvelope(String raw) {
        if (raw == null || raw.isBlank()) {
            return false;
        }
        try {
            JsonNode node = MAPPER.readTree(raw);
            if (node == null || !node.isObject()) {
                return false;
            }
            JsonNode roleNode = node.get(ROLE_FIELD);
            return roleNode != null && !roleNode.isNull();
        } catch (RuntimeException e) {
            return false;
        }
    }

    private static LineHierarchyMetadata readMetadata(JsonNode node) {
        return new LineHierarchyMetadata(readRole(node), readParentLineNumber(node), readMainComponent(node));
    }

    // An unknown or missing role degrades to the safe default instead of failing the read.
    private static LineRole readRole(JsonNode node) {
        JsonNode roleNode = node.get(ROLE_FIELD);
        if (roleNode == null || !roleNode.isString()) {
            return LineRole.STANDALONE;
        }
        Optional<String> raw = roleNode.asStringOpt().filter(candidate -> !candidate.isBlank());
        if (raw.isEmpty()) {
            return LineRole.STANDALONE;
        }
        try {
            return LineRole.valueOf(raw.get().trim());
        } catch (IllegalArgumentException e) {
            return LineRole.STANDALONE;
        }
    }

    private static Integer readParentLineNumber(JsonNode node) {
        JsonNode parentNode = node.get(PARENT_FIELD);
        if (parentNode == null || !parentNode.isIntegralNumber()) {
            return null;
        }
        OptionalInt value = parentNode.asIntOpt();
        return value.isPresent() ? value.getAsInt() : null;
    }

    private static boolean readMainComponent(JsonNode node) {
        JsonNode mainNode = node.get(MAIN_FIELD);
        return mainNode != null && mainNode.isBoolean() && mainNode.asBoolean();
    }
}
