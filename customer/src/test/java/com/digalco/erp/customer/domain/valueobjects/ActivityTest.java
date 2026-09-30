package com.digalco.erp.customer.domain.valueobjects;

import com.digalco.erp.shared.domain.exception.InvalidNameException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link Activity}.
 * <p>
 * The VO holds the customer's activity codes as an immutable {@link Set}
 * (single or many entries). Tests cover (1) happy-path construction with
 * one or many entries, (2) invariant violation on null / empty / blank,
 * (3) record equality by value, (4) {@link Activity#hasActivity(String)}
 * membership semantics including null-argument safety.
 */
@DisplayName("Activity value object")
class ActivityTest {

    @Nested
    @DisplayName("valid construction")
    class ValidConstruction {

        @Test
        @DisplayName("single-element list produces a singleton set (\"Empresa\")")
        void singleton_accepted() {
            Activity activity = Activity.of(List.of("Empresa"));
            assertThat(activity.values()).containsExactly("Empresa");
        }

        @Test
        @DisplayName("multi-entry list preserved (and deduped if duplicates appear)")
        void multipleEntries_accepted() {
            Activity activity = Activity.of(List.of("Empresa", "Organismo Público", "Distribuidor"));
            assertThat(activity.values())
                    .containsExactlyInAnyOrder("Empresa", "Organismo Público", "Distribuidor");
        }

        @Test
        @DisplayName("duplicates in the input are collapsed (Set semantics)")
        void duplicatesCollapsed() {
            Activity activity = Activity.of(List.of("Empresa", "Empresa", "Empresa"));
            assertThat(activity.values()).containsExactly("Empresa");
        }

        @Test
        @DisplayName("entry with leading/trailing spaces kept verbatim (no trim)")
        void padded_keptVerbatim() {
            Activity activity = Activity.of(List.of("  Particular  "));
            assertThat(activity.values()).containsExactly("  Particular  ");
        }
    }

    @Nested
    @DisplayName("hasActivity membership query")
    class HasActivity {

        @Test
        @DisplayName("present entry returns true")
        void present_returnsTrue() {
            Activity activity = Activity.of(List.of("Empresa", "Distribuidor"));
            assertThat(activity.hasActivity("Empresa")).isTrue();
            assertThat(activity.hasActivity("Distribuidor")).isTrue();
        }

        @Test
        @DisplayName("absent entry returns false")
        void absent_returnsFalse() {
            Activity activity = Activity.of(List.of("Empresa"));
            assertThat(activity.hasActivity("Distribuidor")).isFalse();
        }

        @Test
        @DisplayName("null argument returns false (no NPE)")
        void nullArg_returnsFalse() {
            Activity activity = Activity.of(List.of("Empresa"));
            assertThat(activity.hasActivity(null)).isFalse();
        }
    }

    @Nested
    @DisplayName("invariant violations")
    class InvariantViolations {

        @Test
        @DisplayName("null collection throws InvalidNameException with fieldName=activity")
        void nullCollection_rejected() {
            assertThatThrownBy(() -> Activity.of(null))
                    .isInstanceOf(InvalidNameException.class)
                    .satisfies(ex -> assertThat(((InvalidNameException) ex).fieldName())
                            .isEqualTo("activity"));
        }

        @Test
        @DisplayName("empty collection throws InvalidNameException")
        void empty_rejected() {
            assertThatThrownBy(() -> Activity.of(List.of()))
                    .isInstanceOf(InvalidNameException.class)
                    .satisfies(ex -> assertThat(((InvalidNameException) ex).fieldName())
                            .isEqualTo("activity"));
        }

        @Test
        @DisplayName("entry containing only whitespace throws InvalidNameException")
        void blankEntry_rejected() {
            assertThatThrownBy(() -> Activity.of(List.of("   ")))
                    .isInstanceOf(InvalidNameException.class);
        }

        @Test
        @DisplayName("null entry inside the collection throws InvalidNameException")
        void nullEntry_rejected() {
            List<String> withNull = new java.util.ArrayList<>();
            withNull.add("Empresa");
            withNull.add(null);
            assertThatThrownBy(() -> Activity.of(withNull))
                    .isInstanceOf(InvalidNameException.class);
        }
    }

    @Test
    @DisplayName("Two Activity instances with the same entries are equal (record semantics)")
    void equality_byValue() {
        Activity a1 = Activity.of(List.of("Particular", "Empresa"));
        Activity a2 = Activity.of(List.of("Empresa", "Particular"));
        assertThat(a1).isEqualTo(a2);
        assertThat(a1.hashCode()).isEqualTo(a2.hashCode());
    }

    @Nested
    @DisplayName("bypass construction (new Activity(...))")
    class BypassConstruction {

        @Test
        @DisplayName("new Activity(null set) succeeds and wraps null in a non-null instance")
        void acceptsNullSet() {
            Activity a = new Activity(null);
            assertThat(a).isNotNull();
            assertThat(a.values()).isNull();
        }

        @Test
        @DisplayName("new Activity accepts an empty set verbatim — no 'at least one' check")
        void acceptsEmptySet() {
            Activity a = new Activity(Set.of());
            assertThat(a.values()).isEmpty();
        }

        @Test
        @DisplayName("new Activity accepts blank entries verbatim")
        void acceptsBlankEntries() {
            Activity a = new Activity(Set.of("   ", "Empresa"));
            assertThat(a.values()).containsExactlyInAnyOrder("   ", "Empresa");
            assertThat(a.hasActivity("   ")).isTrue();
        }

        @Test
        @DisplayName("new Activity accepts null entries verbatim")
        void acceptsNullEntries() {
            java.util.Set<String> withNull = new java.util.HashSet<>();
            withNull.add("Empresa");
            withNull.add(null);
            Activity a = new Activity(withNull);
            assertThat(a.values()).contains("Empresa");
        }
    }
}
