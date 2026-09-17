package com.digalco.erp.customer.domain.valueobjects;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link CustomerContact}.
 * <p>
 * Every field is <em>optional</em> — the DTO itself carries no {@code @NotNull}
 * annotations on these (only format-level constraints via {@code @Email},
 * {@code @Pattern}, etc.). The VO performs <strong>no</strong> domain
 * validation; format is checked at the HTTP boundary via {@code @Valid}.
 * <p>
 * Tests therefore focus on construction with various combinations of
 * {@code null} fields and confirm the record semantics hold (equality
 * by components).
 */
@DisplayName("CustomerContact composite VO")
class CustomerContactTest {

    @Nested
    @DisplayName("valid construction")
    class ValidConstruction {

        @Test
        @DisplayName("all fields populated: every accessor returns the input")
        void allFieldsPreserved() {
            CustomerContact c = new CustomerContact(
                    "981123456", "user" + "@" + "example.com",
                    "Juan", "Pérez");
            assertThat(c.phone()).isEqualTo("981123456");
            assertThat(c.email()).isEqualTo("user" + "@" + "example.com");
            assertThat(c.contactPersonFirstName()).isEqualTo("Juan");
            assertThat(c.contactPersonLastName()).isEqualTo("Pérez");
        }

        @Test
        @DisplayName("every field null is accepted (no validation)")
        void allNull_accepted() {
            CustomerContact c = new CustomerContact(null, null, null, null);
            assertThat(c.phone()).isNull();
            assertThat(c.email()).isNull();
            assertThat(c.contactPersonFirstName()).isNull();
            assertThat(c.contactPersonLastName()).isNull();
        }

        @Test
        @DisplayName("mixed null/present combinations are accepted")
        void mixedNulls_accepted() {
            CustomerContact onlyPhone = new CustomerContact(
                    "600000000", null, null, null);
            assertThat(onlyPhone.phone()).isEqualTo("600000000");
            assertThat(onlyPhone.email()).isNull();

            CustomerContact onlyEmail = new CustomerContact(
                    null, "a" + "@" + "b.com", null, null);
            assertThat(onlyEmail.email()).isEqualTo("a" + "@" + "b.com");
            assertThat(onlyEmail.phone()).isNull();

            CustomerContact onlyNames = new CustomerContact(
                    null, null, "Ana", "García");
            assertThat(onlyNames.contactPersonFirstName()).isEqualTo("Ana");
            assertThat(onlyNames.contactPersonLastName()).isEqualTo("García");
            assertThat(onlyNames.phone()).isNull();
            assertThat(onlyNames.email()).isNull();
        }
    }

    @Nested
    @DisplayName("equality (record semantics)")
    class Equality {

        @Test
        @DisplayName("two CustomerContacts with the same components are equal")
        void equality_byComponents() {
            CustomerContact a = new CustomerContact(
                    "600", "x" + "@" + "y.com", "A", "B");
            CustomerContact b = new CustomerContact(
                    "600", "x" + "@" + "y.com", "A", "B");
            assertThat(a).isEqualTo(b);
            assertThat(a.hashCode()).isEqualTo(b.hashCode());
        }
    }
}