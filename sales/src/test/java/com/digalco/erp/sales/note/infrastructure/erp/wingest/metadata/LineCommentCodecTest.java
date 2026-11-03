package com.digalco.erp.sales.note.infrastructure.erp.wingest.metadata;

import com.digalco.erp.sales.note.domain.valueobjects.LineRole;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNoException;

@DisplayName("LineCommentCodec (JSON envelope of the COMENTAR column)")
class LineCommentCodecTest {

    @Nested
    @DisplayName("encode")
    class Encode {

        @Test
        @DisplayName("a pack component with a parent and the main flag is written as a compact envelope")
        void encode_writes_the_compact_envelope() {
            LineCommentPayload payload = new LineCommentPayload(
                    new LineHierarchyMetadata(LineRole.PACK_COMPONENT, 3, true));

            assertThat(LineCommentCodec.encode(payload)).isEqualTo(
                    "{\"role\":\"PACK_COMPONENT\",\"parentLineNumber\":3,\"mainComponent\":true}");
        }

        @Test
        @DisplayName("the envelope does not carry the customs heading")
        void encode_does_not_carry_the_customs_heading() {
            LineCommentPayload payload = new LineCommentPayload(
                    new LineHierarchyMetadata(LineRole.PACK_COMPONENT, 3, true));

            assertThat(LineCommentCodec.encode(payload)).doesNotContain("intrastatCode");
        }

        @Test
        @DisplayName("a container line without a parent writes a null parent")
        void encode_writes_a_null_parent() {
            LineCommentPayload payload = new LineCommentPayload(
                    new LineHierarchyMetadata(LineRole.PACK_HEADER, null, false));

            assertThat(LineCommentCodec.encode(payload)).isEqualTo(
                    "{\"role\":\"PACK_HEADER\",\"parentLineNumber\":null,\"mainComponent\":false}");
        }

        @Test
        @DisplayName("an information free payload is written as an empty text")
        void encode_of_an_information_free_payload_is_empty() {
            LineCommentPayload payload = new LineCommentPayload(
                    new LineHierarchyMetadata(LineRole.STANDALONE, null, false));

            assertThat(LineCommentCodec.encode(payload)).isEmpty();
        }

        @Test
        @DisplayName("a payload without hierarchy does not throw and writes the standalone default")
        void encode_writes_the_default_without_hierarchy() {
            assertThatNoException().isThrownBy(() -> LineCommentCodec.encode(new LineCommentPayload(null)));

            assertThat(LineCommentCodec.encode(new LineCommentPayload(null))).isEmpty();
        }

        @Test
        @DisplayName("a payload with a null role does not throw and writes the standalone default")
        void encode_writes_the_default_with_a_null_role() {
            LineCommentPayload payload = new LineCommentPayload(
                    new LineHierarchyMetadata(null, 5, true));

            assertThatNoException().isThrownBy(() -> LineCommentCodec.encode(payload));

            // The standalone default carries no information, so the column keeps its empty text.
            assertThat(LineCommentCodec.encode(payload)).isEmpty();
        }

        @Test
        @DisplayName("a null payload does not throw and writes the standalone default")
        void encode_writes_the_default_with_a_null_payload() {
            assertThatNoException().isThrownBy(() -> LineCommentCodec.encode(null));

            assertThat(LineCommentCodec.encode(null)).isEmpty();
        }
    }

    @Nested
    @DisplayName("decode")
    class Decode {

        @Test
        @DisplayName("a valid envelope returns the role, the parent and the main flag")
        void decode_returns_the_content_of_the_envelope() {
            Optional<LineCommentPayload> payload = LineCommentCodec.decode(
                    "{\"role\":\"PACK_COMPONENT\",\"parentLineNumber\":3,\"mainComponent\":true}");

            assertThat(payload).isPresent();
            assertThat(payload.get().hierarchy().role()).isEqualTo(LineRole.PACK_COMPONENT);
            assertThat(payload.get().hierarchy().parentLineNumber()).isEqualTo(3);
            assertThat(payload.get().hierarchy().isMainComponent()).isTrue();
        }

        @Test
        @DisplayName("a null text is absent")
        void decode_of_a_null_text_is_absent() {
            assertThat(LineCommentCodec.decode(null)).isEmpty();
        }

        @Test
        @DisplayName("a blank text is absent")
        void decode_of_a_blank_text_is_absent() {
            assertThat(LineCommentCodec.decode("")).isEmpty();
            assertThat(LineCommentCodec.decode("   ")).isEmpty();
        }

        @Test
        @DisplayName("a legacy free text is absent")
        void decode_of_a_legacy_free_text_is_absent() {
            assertThat(LineCommentCodec.decode("847130")).isEmpty();
            assertThat(LineCommentCodec.decode("legacy free text")).isEmpty();
        }

        @Test
        @DisplayName("an unknown role degrades to standalone")
        void decode_degrades_an_unknown_role_to_standalone() {
            Optional<LineCommentPayload> payload = LineCommentCodec.decode(
                    "{\"role\":\"UNKNOWN_ROLE\",\"parentLineNumber\":3,\"mainComponent\":true}");

            assertThat(payload).isPresent();
            assertThat(payload.get().hierarchy().role()).isEqualTo(LineRole.STANDALONE);
        }

        @Test
        @DisplayName("a malformed envelope is absent and does not throw")
        void decode_of_a_malformed_envelope_is_absent() {
            assertThatNoException().isThrownBy(() -> LineCommentCodec.decode("{\"role\":"));

            assertThat(LineCommentCodec.decode("{\"role\":")).isEmpty();
        }

        @Test
        @DisplayName("a JSON value that is not an object is absent")
        void decode_of_a_non_object_json_is_absent() {
            assertThat(LineCommentCodec.decode("[1,2,3]")).isEmpty();
            assertThat(LineCommentCodec.decode("\"a scalar\"")).isEmpty();
            assertThat(LineCommentCodec.decode("true")).isEmpty();
        }
    }

    @Nested
    @DisplayName("carriesEnvelope")
    class CarriesEnvelope {

        @Test
        @DisplayName("an envelope written by the bridge carries the envelope")
        void an_envelope_written_by_the_bridge_carries_the_envelope() {
            String raw = LineCommentCodec.encode(new LineCommentPayload(
                    new LineHierarchyMetadata(LineRole.PACK_COMPONENT, 3, true)));

            assertThat(LineCommentCodec.carriesEnvelope(raw)).isTrue();
        }

        @Test
        @DisplayName("a JSON object without the role field is not an envelope")
        void a_json_object_without_the_role_field_is_not_an_envelope() {
            assertThat(LineCommentCodec.carriesEnvelope("{\"foo\":1}")).isFalse();
        }

        @Test
        @DisplayName("a legacy free text is not an envelope")
        void a_legacy_free_text_is_not_an_envelope() {
            assertThat(LineCommentCodec.carriesEnvelope("legacy free text")).isFalse();
            assertThat(LineCommentCodec.carriesEnvelope("847130")).isFalse();
        }

        @Test
        @DisplayName("a null or a blank text is not an envelope")
        void a_null_or_a_blank_text_is_not_an_envelope() {
            assertThat(LineCommentCodec.carriesEnvelope(null)).isFalse();
            assertThat(LineCommentCodec.carriesEnvelope("")).isFalse();
            assertThat(LineCommentCodec.carriesEnvelope("   ")).isFalse();
        }

        @Test
        @DisplayName("a malformed text is not an envelope and does not throw")
        void a_malformed_text_is_not_an_envelope_and_does_not_throw() {
            assertThatNoException().isThrownBy(() -> LineCommentCodec.carriesEnvelope("{\"role\":"));

            assertThat(LineCommentCodec.carriesEnvelope("{\"role\":")).isFalse();
        }
    }
}
