package com.digalco.erp.shared.infrastructure.erp.mapping;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("MappingUtils (truncate + nz primitives used across every mapper)")
class MappingUtilsTest {

    // ====================================================================
    // truncate(value, max) — substring-or-verbatim helper
    //
    // Behaviour:
    //   - null          → null (no NPE, no coercion to "")
    //   - |v| ≤ max     → verbatim
    //   - |v|  > max    → substring(0, max)  (NO null-pad, NO elision)
    //   - max == 0      → substring(0, 0) == "" for any non-null v
    // It is used for derived fields (email/percon/nomcom/libre1) that silently
    // collapse to the Wingest DDL varchar cap. Round-trip fields (cif/iban)
    // do NOT go through here — those live in the use case and are returned as 422.
    // ====================================================================

    @Nested
    @DisplayName("truncate(value, max)")
    class Truncate {

        @Test
        @DisplayName("null value → null (no coercion to an empty string, no NPE)")
        void truncate_null_value_returns_null() {
            assertThat(MappingUtils.truncate(null, 10))
                    .as("null input must pass through verbatim, NEVER collapse to '' (silent coercion hides bugs)")
                    .isNull();
        }

        @Test
        @DisplayName("value shorter than max → verbatim (no padding, no truncation)")
        void truncate_value_shorter_than_max_returns_verbatim() {
            assertThat(MappingUtils.truncate("abc", 10))
                    .as("short values must pass through untouched — the helper is conservative")
                    .isEqualTo("abc");
        }

        @Test
        @DisplayName("value of exactly max chars → verbatim (boundary, no off-by-one)")
        void truncate_value_exactly_max_chars_returns_verbatim() {
            String ten = "abcdefghij";
            assertThat(MappingUtils.truncate(ten, 10))
                    .as("boundary: |value| == max must NOT be truncated (substring(0,max) is exclusive)")
                    .isEqualTo(ten)
                    .hasSize(10);
        }

        @Test
        @DisplayName("value longer than max → substring(0, max) (truncated at the start, no trailing elision)")
        void truncate_value_longer_than_max_returns_substring_0_max() {
            String eleven = "abcdefghijk";
            assertThat(MappingUtils.truncate(eleven, 10))
                    .as("overflow: substring(0, max) keeps the leading max chars, drops the tail")
                    .isEqualTo("abcdefghij")
                    .hasSize(10)
                    .doesNotContain("k");
        }

        @Test
        @DisplayName("max == 0 → substring(0, 0) == \"\" for any non-null value")
        void truncate_zero_max_returns_empty_string() {
            assertThat(MappingUtils.truncate("abc", 0))
                    .as("max=0 collapses any non-null value to '' — but null still returns null")
                    .isEmpty();
        }

        @Test
        @DisplayName("max == 0 with a null value → null (the null branch wins over the substring branch)")
        void truncate_zero_max_with_null_returns_null() {
            assertThat(MappingUtils.truncate(null, 0))
                    .as("null short-circuits before the length check; max=0 with null is null, not ''")
                    .isNull();
        }
    }

    // ====================================================================
    // nz(value) — null-to-empty collapse
    //
    // Behaviour: null → "" (everything else verbatim, no trim).
    // It is used for nullable DDL columns (tel1/email/percon left blank)
    // before applying the canonical VO bypass.
    // ====================================================================

    @Nested
    @DisplayName("nz(value)")
    class Nz {

        @Test
        @DisplayName("null → \"\" (collapse to an empty string, no NPE)")
        void nz_null_returns_empty_string() {
            assertThat(MappingUtils.nz(null))
                    .as("null must collapse to '' so the downstream VO bypass canonical stays safe")
                    .isEmpty();
        }

        @Test
        @DisplayName("\"\" → \"\" (verbatim — the helper does NOT trim, does NOT normalise blanks)")
        void nz_empty_string_returns_empty_string() {
            assertThat(MappingUtils.nz(""))
                    .as("empty input is already a present-but-empty string — pass through verbatim")
                    .isEmpty();
        }

        @Test
        @DisplayName("\"x\" → \"x\" (verbatim — the helper is not a trim, it does not touch the content)")
        void nz_non_blank_returns_verbatim() {
            assertThat(MappingUtils.nz("x"))
                    .as("non-null input must pass through verbatim; nz is a null-collapse, not a trim")
                    .isEqualTo("x");
        }

        @Test
        @DisplayName("\"   \" (whitespace) → \"   \" verbatim — nz does not collapse blanks to \"\"")
        void nz_whitespace_only_returns_verbatim() {
            assertThat(MappingUtils.nz("   "))
                    .as("whitespace is a non-null string — nz must NOT collapse it to empty (blank-cell is the caller's responsibility)")
                    .isEqualTo("   ");
        }
    }

    // ====================================================================
    // nullIfBlank(value) — blank-to-null collapse
    //
    // Behaviour: null/blank → null (everything else verbatim, no trim).
    // It is the "absence" helper of the read path: a value missing in the ERP
    // is projected as null, never as an empty VO.
    // ====================================================================

    @Nested
    @DisplayName("nullIfBlank(value)")
    class NullIfBlank {

        @Test
        @DisplayName("null → null (absence, no coercion to \"\")")
        void nullIfBlank_null_returns_null() {
            assertThat(MappingUtils.nullIfBlank(null))
                    .as("null input must pass through as null — absence is null, never ''")
                    .isNull();
        }

        @Test
        @DisplayName("\"\" → null (the empty string is an absence)")
        void nullIfBlank_empty_string_returns_null() {
            assertThat(MappingUtils.nullIfBlank(""))
                    .as("an empty string is an absent value — it must collapse to null")
                    .isNull();
        }

        @Test
        @DisplayName("\"   \" (whitespace) → null (a blank is an absence too)")
        void nullIfBlank_whitespace_only_returns_null() {
            assertThat(MappingUtils.nullIfBlank("   "))
                    .as("a blank string is an absent value — it must collapse to null")
                    .isNull();
        }

        @Test
        @DisplayName("\"value\" → \"value\" (verbatim — the helper is not a trim)")
        void nullIfBlank_non_blank_returns_verbatim() {
            assertThat(MappingUtils.nullIfBlank("value"))
                    .as("a present value must pass through verbatim")
                    .isEqualTo("value");
        }
    }

    // ====================================================================
    // valueObjectOrNull(rawValue, factory) — absence → null, value → VO
    //
    // Behaviour:
    //   - null/blank → null (absence) and the factory is NOT invoked
    //   - present    → the VO's validated factory applied to the value
    // The factory never receives null: create(null) throws InvalidNameException
    // in the name VOs, so the absence must be resolved first.
    // ====================================================================

    @Nested
    @DisplayName("valueObjectOrNull(rawValue, factory)")
    class ValueObjectOrNull {

        @Test
        @DisplayName("null → null (absence, without invoking the factory)")
        void valueObjectOrNull_null_returns_null_without_invoking_factory() {
            boolean[] factoryInvoked = {false};

            String result = MappingUtils.valueObjectOrNull(null, value -> {
                factoryInvoked[0] = true;
                return value;
            });

            assertThat(result).isNull();
            assertThat(factoryInvoked[0])
                    .as("the factory must NOT be invoked for an absent value — create(null) would throw")
                    .isFalse();
        }

        @Test
        @DisplayName("\"   \" (whitespace) → null (a blank is an absence, without invoking the factory)")
        void valueObjectOrNull_blank_returns_null_without_invoking_factory() {
            boolean[] factoryInvoked = {false};

            String result = MappingUtils.valueObjectOrNull("   ", value -> {
                factoryInvoked[0] = true;
                return value;
            });

            assertThat(result).isNull();
            assertThat(factoryInvoked[0])
                    .as("a blank value must NOT reach the factory")
                    .isFalse();
        }

        @Test
        @DisplayName("\"value\" → the VO built by the validated factory")
        void valueObjectOrNull_present_value_delegates_to_factory() {
            String result = MappingUtils.valueObjectOrNull("value", String::toUpperCase);

            assertThat(result)
                    .as("a present value must be delegated to the VO's validated factory")
                    .isEqualTo("VALUE");
        }
    }
}