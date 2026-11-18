package com.digalco.erp.shared.domain.valueobjects.contact;

import com.digalco.erp.shared.domain.valueobjects.contact.InvalidEmailException;
import com.digalco.erp.shared.domain.valueobjects.name.InvalidNameException;
import com.digalco.erp.shared.domain.valueobjects.contact.InvalidPhoneNumberException;
import com.digalco.erp.shared.domain.valueobjects.name.ContactPersonFirstName;
import com.digalco.erp.shared.domain.valueobjects.name.ContactPersonLastName;
import com.digalco.erp.shared.domain.valueobjects.contact.Email;
import com.digalco.erp.shared.domain.valueobjects.contact.PhoneNumber;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("Contact composite VO")
class ContactTest {

    private static final String AT = "@";
    private static final String DOT = ".";

    private static PhoneNumber phone() {
        return PhoneNumber.create("+34", "981123456");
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
            Contact c = new Contact(phone(), email(), firstName(), lastName());
            assertThat(c.phone()).isEqualTo(phone());
            assertThat(c.email()).isEqualTo(email());
            assertThat(c.contactPersonFirstName()).isEqualTo(firstName());
            assertThat(c.contactPersonLastName()).isEqualTo(lastName());
        }

        @Test
        @DisplayName("create with only a first name keeps the last name absent")
        void create_onlyFirstName() {
            Contact c = Contact.create(phone(), email(), firstName(), null);
            assertThat(c.contactPersonFirstName()).isEqualTo(firstName());
            assertThat(c.contactPersonLastName()).isNull();
        }

        @Test
        @DisplayName("create with only a last name keeps the first name absent")
        void create_onlyLastName() {
            Contact c = Contact.create(phone(), email(), null, lastName());
            assertThat(c.contactPersonFirstName()).isNull();
            assertThat(c.contactPersonLastName()).isEqualTo(lastName());
        }

        @Test
        @DisplayName("create with both names keeps both")
        void create_bothNames() {
            Contact c = Contact.create(phone(), email(), firstName(), lastName());
            assertThat(c.contactPersonFirstName()).isEqualTo(firstName());
            assertThat(c.contactPersonLastName()).isEqualTo(lastName());
        }

        @Test
        @DisplayName("create with no names at all is valid — the names are independently optional")
        void create_noNames() {
            Contact c = Contact.create(phone(), email(), null, null);
            assertThat(c.contactPersonFirstName()).isNull();
            assertThat(c.contactPersonLastName()).isNull();
        }
    }

    @Nested
    @DisplayName("sub-VO invariant violations")
    class SubVoViolations {

        @Test
        @DisplayName("a present but blank first name → InvalidNameException(fieldName=\"contactPersonFirstName\")")
        void blankFirstName_rejected() {
            assertThatThrownBy(() -> Contact.create(
                    phone(), email(),
                    new ContactPersonFirstName(""),
                    lastName()))
                    .isInstanceOf(InvalidNameException.class)
                    .satisfies(ex -> assertThat(((InvalidNameException) ex).fieldName())
                            .isEqualTo("contactPersonFirstName"));
        }

        @Test
        @DisplayName("a present but null first name → InvalidNameException(fieldName=\"contactPersonFirstName\")")
        void nullValuedFirstName_rejected() {
            assertThatThrownBy(() -> Contact.create(
                    phone(), email(),
                    new ContactPersonFirstName(null),
                    lastName()))
                    .isInstanceOf(InvalidNameException.class)
                    .satisfies(ex -> assertThat(((InvalidNameException) ex).fieldName())
                            .isEqualTo("contactPersonFirstName"));
        }

        @Test
        @DisplayName("a present but blank last name → InvalidNameException(fieldName=\"contactPersonLastName\")")
        void blankLastName_rejected() {
            assertThatThrownBy(() -> Contact.create(
                    phone(), email(), firstName(),
                    new ContactPersonLastName("")))
                    .isInstanceOf(InvalidNameException.class)
                    .satisfies(ex -> assertThat(((InvalidNameException) ex).fieldName())
                            .isEqualTo("contactPersonLastName"));
        }

        @Test
        @DisplayName("a present but null last name → InvalidNameException(fieldName=\"contactPersonLastName\")")
        void nullValuedLastName_rejected() {
            assertThatThrownBy(() -> Contact.create(
                    phone(), email(), firstName(),
                    new ContactPersonLastName(null)))
                    .isInstanceOf(InvalidNameException.class)
                    .satisfies(ex -> assertThat(((InvalidNameException) ex).fieldName())
                            .isEqualTo("contactPersonLastName"));
        }

        @Test
        @DisplayName("invalid email format → InvalidEmailException(reason=\"format\")")
        void invalidEmail_rejected() {
            assertThatThrownBy(() -> new Contact(
                    phone(), Email.create("not-an-email"), firstName(), lastName()))
                    .isInstanceOf(InvalidEmailException.class)
                    .satisfies(ex -> assertThat(((InvalidEmailException) ex).reason())
                            .isEqualTo("format"));
        }

        @Test
        @DisplayName("invalid phone prefix → InvalidPhoneNumberException(field=\"subscriberNumber\") or InvalidPhonePrefixException")
        void invalidPhonePrefix_rejected() {
            assertThatThrownBy(() -> new Contact(
                    PhoneNumber.create("abc", "981123456"),
                    email(), firstName(), lastName()))
                    .isInstanceOfAny(InvalidPhoneNumberException.class,
                            com.digalco.erp.shared.domain.valueobjects.contact.InvalidPhonePrefixException.class);
        }

        @Test
        @DisplayName("blank phone number → InvalidPhoneNumberException(field=\"subscriberNumber\")")
        void blankPhoneNumber_rejected() {
            assertThatThrownBy(() -> new Contact(
                    PhoneNumber.create("+34", ""),
                    email(), firstName(), lastName()))
                    .isInstanceOf(InvalidPhoneNumberException.class)
                    .hasFieldOrPropertyWithValue("field", "subscriberNumber");
        }
    }

    @Nested
    @DisplayName("equality (record semantics)")
    class Equality {

        @Test
        @DisplayName("two Contacts with the same components are equal")
        void equality_byComponents() {
            Contact a = new Contact(phone(), email(), firstName(), lastName());
            Contact b = new Contact(phone(), email(), firstName(), lastName());
            assertThat(a).isEqualTo(b);
            assertThat(a.hashCode()).isEqualTo(b.hashCode());
        }
    }

    @Nested
    @DisplayName("bypass construction (new Contact(...))")
    class BypassConstruction {

        @Test
        @DisplayName("new Contact accepts null sub-VOs verbatim — Entity → Domain bypass")
        void acceptsNullSubVOs() {
            Contact c = new Contact(null, null, null, null);
            assertThat(c.phone()).isNull();
            assertThat(c.email()).isNull();
            assertThat(c.contactPersonFirstName()).isNull();
            assertThat(c.contactPersonLastName()).isNull();
        }

        @Test
        @DisplayName("new Contact preserves bypass sub-VOs verbatim — null email/blank firstName")
        void preservesVerbatim() {
            Email nullEmail = new Email(null);
            ContactPersonFirstName blankFirst = new ContactPersonFirstName("");
            Contact c = new Contact(phone(), nullEmail, blankFirst, lastName());
            assertThat(c.email().value()).isNull();
            assertThat(c.contactPersonFirstName().value()).isEqualTo("");
        }
    }
}
