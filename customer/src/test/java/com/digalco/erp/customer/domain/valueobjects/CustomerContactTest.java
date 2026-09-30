package com.digalco.erp.customer.domain.valueobjects;

import com.digalco.erp.shared.domain.exception.InvalidEmailException;
import com.digalco.erp.shared.domain.exception.InvalidNameException;
import com.digalco.erp.shared.domain.exception.InvalidPhoneNumberException;
import com.digalco.erp.shared.domain.valueobjects.ContactPersonFirstName;
import com.digalco.erp.shared.domain.valueobjects.ContactPersonLastName;
import com.digalco.erp.shared.domain.valueobjects.Country;
import com.digalco.erp.shared.domain.valueobjects.Email;
import com.digalco.erp.shared.domain.valueobjects.PhoneNumber;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link CustomerContact}.
 * <p>
 * Every sub-VO enforces its own invariant from its factory:
 * <ul>
 *   <li>{@link PhoneNumber} — alpha-2 country, {@code +<1-4 digits>}
 *       prefix, non-blank number.</li>
 *   <li>{@link Email} — structurally valid {@code local@domain.tld}.</li>
 *   <li>{@link ContactPersonFirstName} — non-null and non-blank.</li>
 *   <li>{@link ContactPersonLastName} — non-null (blank accepted by design).</li>
 * </ul>
 * Tests cover the composite happy path and per-sub-VO invariant
 * violations, then equality by record semantics.
 */
@DisplayName("CustomerContact composite VO")
class CustomerContactTest {

    private static final String AT = "@";
    private static final String DOT = ".";

    private static PhoneNumber phone() {
        return PhoneNumber.create(new Country("ES"), "+34", "981123456");
    }

    private static Email email() {
        return Email.create("user" + AT + "example" + DOT + "com");
    }

    private static ContactPersonFirstName firstName() {
        return ContactPersonFirstName.create("Juan");
    }

    private static ContactPersonLastName lastName() {
        return ContactPersonLastName.create("Pérez");
    }

    @Nested
    @DisplayName("valid construction")
    class ValidConstruction {

        @Test
        @DisplayName("all fields populated: every accessor returns the wrapped VO")
        void allFieldsPreserved() {
            CustomerContact c = new CustomerContact(phone(), email(), firstName(), lastName());
            assertThat(c.phone()).isEqualTo(phone());
            assertThat(c.email()).isEqualTo(email());
            assertThat(c.contactPersonFirstName()).isEqualTo(firstName());
            assertThat(c.contactPersonLastName()).isEqualTo(lastName());
        }

        @Test
        @DisplayName("blank contactPersonLastName is accepted (last-name may be empty)")
        void blankLastName_accepted() {
            CustomerContact c = new CustomerContact(
                    phone(), email(), firstName(), ContactPersonLastName.create(""));
            assertThat(c.contactPersonLastName().value()).isEqualTo("");
        }
    }

    @Nested
    @DisplayName("sub-VO invariant violations")
    class SubVoViolations {

        @Test
        @DisplayName("null contactPersonFirstName → InvalidNameException(fieldName=\"contactPersonFirstName\")")
        void nullFirstName_rejected() {
            assertThatThrownBy(() -> CustomerContact.create(
                    phone(), email(),
                    ContactPersonFirstName.create(null), lastName()))
                    .isInstanceOf(InvalidNameException.class)
                    .satisfies(ex -> assertThat(((InvalidNameException) ex).fieldName())
                            .isEqualTo("contactPersonFirstName"));
        }

        @Test
        @DisplayName("blank contactPersonFirstName → InvalidNameException(fieldName=\"contactPersonFirstName\")")
        void blankFirstName_rejected() {
            assertThatThrownBy(() -> CustomerContact.create(
                    phone(), email(),
                    ContactPersonFirstName.create(""),
                    lastName()))
                    .isInstanceOf(InvalidNameException.class)
                    .satisfies(ex -> assertThat(((InvalidNameException) ex).fieldName())
                            .isEqualTo("contactPersonFirstName"));
        }

        @Test
        @DisplayName("null contactPersonLastName → InvalidNameException(fieldName=\"contactPersonLastName\")")
        void nullLastName_rejected() {
            assertThatThrownBy(() -> CustomerContact.create(
                    phone(), email(), firstName(),
                    ContactPersonLastName.create(null)))
                    .isInstanceOf(InvalidNameException.class)
                    .satisfies(ex -> assertThat(((InvalidNameException) ex).fieldName())
                            .isEqualTo("contactPersonLastName"));
        }

        @Test
        @DisplayName("invalid email format → InvalidEmailException(reason=\"format\")")
        void invalidEmail_rejected() {
            assertThatThrownBy(() -> new CustomerContact(
                    phone(), Email.create("not-an-email"), firstName(), lastName()))
                    .isInstanceOf(InvalidEmailException.class)
                    .satisfies(ex -> assertThat(((InvalidEmailException) ex).reason())
                            .isEqualTo("format"));
        }

        @Test
        @DisplayName("invalid phone prefix → InvalidPhoneNumberException(field=\"prefix\")")
        void invalidPhonePrefix_rejected() {
            assertThatThrownBy(() -> new CustomerContact(
                    PhoneNumber.create(new Country("ES"), "abc", "981123456"),
                    email(), firstName(), lastName()))
                    .isInstanceOf(InvalidPhoneNumberException.class)
                    .satisfies(ex -> assertThat(((InvalidPhoneNumberException) ex).field())
                            .isEqualTo("prefix"));
        }

        @Test
        @DisplayName("blank phone number → InvalidPhoneNumberException(field=\"number\")")
        void blankPhoneNumber_rejected() {
            assertThatThrownBy(() -> new CustomerContact(
                    PhoneNumber.create(new Country("ES"), "+34", ""),
                    email(), firstName(), lastName()))
                    .isInstanceOf(InvalidPhoneNumberException.class)
                    .satisfies(ex -> assertThat(((InvalidPhoneNumberException) ex).field())
                            .isEqualTo("number"));
        }
    }

    @Nested
    @DisplayName("equality (record semantics)")
    class Equality {

        @Test
        @DisplayName("two CustomerContacts with the same components are equal")
        void equality_byComponents() {
            CustomerContact a = new CustomerContact(phone(), email(), firstName(), lastName());
            CustomerContact b = new CustomerContact(phone(), email(), firstName(), lastName());
            assertThat(a).isEqualTo(b);
            assertThat(a.hashCode()).isEqualTo(b.hashCode());
        }
    }

    @Nested
    @DisplayName("bypass construction (new CustomerContact(...))")
    class BypassConstruction {

        @Test
        @DisplayName("new CustomerContact accepts null sub-VOs verbatim — Entity → Domain bypass")
        void acceptsNullSubVOs() {
            CustomerContact c = new CustomerContact(null, null, null, null);
            assertThat(c.phone()).isNull();
            assertThat(c.email()).isNull();
            assertThat(c.contactPersonFirstName()).isNull();
            assertThat(c.contactPersonLastName()).isNull();
        }

        @Test
        @DisplayName("new CustomerContact preserves bypass sub-VOs verbatim — null email/blank firstName")
        void preservesVerbatim() {
            Email nullEmail = new Email(null);
            ContactPersonFirstName blankFirst = new ContactPersonFirstName("");
            CustomerContact c = new CustomerContact(phone(), nullEmail, blankFirst, lastName());
            assertThat(c.email().value()).isNull();
            assertThat(c.contactPersonFirstName().value()).isEqualTo("");
        }
    }
}
