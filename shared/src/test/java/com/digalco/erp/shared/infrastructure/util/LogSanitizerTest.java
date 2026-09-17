package com.digalco.erp.shared.infrastructure.util;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link LogSanitizer}.
 * <p>
 * PII masking is a security boundary: if the rules change, every consumer
 * (controller, mapper, future jobs) leaks or over-redacts. Tests pin the
 * exact mask format and the redaction threshold against the spec scenarios
 * in {@code docs/specs/customer_dto_to_domain.spec} §"LogSanitizer masks PII".
 */
@DisplayName("LogSanitizer")
class LogSanitizerTest {

    @Nested
    @DisplayName("maskVat")
    class MaskVat {

        @Test
        @DisplayName("spec: B12345678 → B1****78 (first 2 + 4 stars + last 2)")
        void specScenario() {
            assertThat(LogSanitizer.maskVat("B12345678"))
                    .isEqualTo("B1****78");
        }

        @Test
        @DisplayName("output is always 8 chars once the input is long enough")
        void outputAlways8Chars() {
            // 5-char input → first 2 + 4 stars + last 2 = 8 chars (middle 'grows')
            assertThat(LogSanitizer.maskVat("B1234"))
                    .isEqualTo("B1****34");
            // 12-char input → also 8 chars (middle 'shrinks')
            assertThat(LogSanitizer.maskVat("B1234567890A"))
                    .isEqualTo("B1****0A");
        }

        @Test
        @DisplayName("short values (len < 5) are fully redacted as '****'")
        void shortValues_redacted() {
            assertThat(LogSanitizer.maskVat("B")).isEqualTo("****");
            assertThat(LogSanitizer.maskVat("12")).isEqualTo("****");
            assertThat(LogSanitizer.maskVat("1234")).isEqualTo("****");
        }

        @Test
        @DisplayName("null is fully redacted as '****'")
        void null_redacted() {
            assertThat(LogSanitizer.maskVat(null)).isEqualTo("****");
        }
    }

    @Nested
    @DisplayName("maskEmail")
    class MaskEmail {

        // Build the email string at runtime to avoid editor / proxy
        // substitutions of the literal placeholder.
        private static final String AT = "@";
        private static final String USER_AT_EXAMPLE = "u" + AT + "example.com";
        private static final String ALICE_AT_EXAMPLE = "a" + AT + "example.com";
        private static final String USER_LONG_AT_EXAMPLE = "user" + AT + "example.com";
        private static final String AT_DOMAIN = AT + "example.com";

        @Test
        @DisplayName("spec: u@example.com -> u***@example.com")
        void specScenario() {
            assertThat(LogSanitizer.maskEmail(USER_AT_EXAMPLE))
                    .isEqualTo("u***@example.com");
        }

        @Test
        @DisplayName("single-char local part: keeps that char + '***@' + domain")
        void singleCharLocal_kept() {
            assertThat(LogSanitizer.maskEmail(ALICE_AT_EXAMPLE))
                    .isEqualTo("a***@example.com");
        }

        @Test
        @DisplayName("long local part: only first char is kept; domain is intact")
        void longLocalPart_keepsDomain() {
            assertThat(LogSanitizer.maskEmail(USER_LONG_AT_EXAMPLE))
                    .isEqualTo("u***@example.com");
        }

        @Test
        @DisplayName("missing '@' is fully redacted as '****'")
        void noAt_sign_redacted() {
            assertThat(LogSanitizer.maskEmail("not-an-email")).isEqualTo("****");
        }

        @Test
        @DisplayName("empty local part '@domain' is fully redacted as '****'")
        void emptyLocal_redacted() {
            assertThat(LogSanitizer.maskEmail(AT_DOMAIN)).isEqualTo("****");
        }

        @Test
        @DisplayName("null is fully redacted as '****'")
        void null_redacted() {
            assertThat(LogSanitizer.maskEmail(null)).isEqualTo("****");
        }

        @Test
        @DisplayName("empty string is fully redacted as '****'")
        void empty_redacted() {
            assertThat(LogSanitizer.maskEmail("")).isEqualTo("****");
        }
    }

    @Nested
    @DisplayName("maskPhone")
    class MaskPhone {

        @Test
        @DisplayName("spec: +34612345678 → +34*******78 (length-preserving, last 2)")
        void specScenario() {
            assertThat(LogSanitizer.maskPhone("+34612345678"))
                    .isEqualTo("+34*******78");
        }

        @Test
        @DisplayName("output length equals input length when long enough")
        void lengthPreserving() {
            assertThat(LogSanitizer.maskPhone("1234567890").length())
                    .isEqualTo(10);
            assertThat(LogSanitizer.maskPhone("+34612345678").length())
                    .isEqualTo(12);
        }

        @Test
        @DisplayName("short values (len < 7) are fully redacted as '****'")
        void shortValues_redacted() {
            assertThat(LogSanitizer.maskPhone("+34")).isEqualTo("****");
            assertThat(LogSanitizer.maskPhone("123456")).isEqualTo("****");
        }

        @Test
        @DisplayName("exactly-7-char phone: first 3 + 2 stars + last 2")
        void exactlySevenChars() {
            assertThat(LogSanitizer.maskPhone("12345ab"))
                    .isEqualTo("123**ab");
        }

        @Test
        @DisplayName("null is fully redacted as '****'")
        void null_redacted() {
            assertThat(LogSanitizer.maskPhone(null)).isEqualTo("****");
        }
    }

    @Nested
    @DisplayName("class shape")
    class ClassShape {

        @Test
        @DisplayName("LogSanitizer is a final utility with a private constructor")
        void utilityClass_noPublicCtor() throws Exception {
            var ctor = LogSanitizer.class.getDeclaredConstructor();
            assertThat(java.lang.reflect.Modifier.isPrivate(ctor.getModifiers()))
                    .as("LogSanitizer must not be instantiable")
                    .isTrue();
            assertThat(java.lang.reflect.Modifier.isFinal(LogSanitizer.class.getModifiers()))
                    .as("LogSanitizer must be final")
                    .isTrue();
        }
    }

    @Nested
    @DisplayName("sanitize(Object)")
    class SanitizeObject {

        // A small record standing in for any DTO with PII fields.
        record SampleDto(String vatNumber, String email, String phone, String name) {}

        @Test
        @DisplayName("masks vatNumber, email, phone; passes other fields through")
        void masksPii_keepsOtherFields() {
            SampleDto dto = new SampleDto(
                    "12345678E",
                    "u" + "@" + "example.com",
                    "+34612345678",
                    "Acme");
            String sanitized = LogSanitizer.sanitize(dto);
            assertThat(sanitized)
                    .contains("12****8E")
                    .contains("u***@example.com")
                    .contains("+34*******78")
                    .contains("Acme")
                    // Raw values must NEVER appear in the sanitised output.
                    .doesNotContain("12345678E")
                    .doesNotContain("u" + "@" + "example.com")
                    .doesNotContain("+34612345678");
        }

        @Test
        @DisplayName("null input returns 'null'")
        void nullInput() {
            assertThat(LogSanitizer.sanitize(null)).isEqualTo("null");
        }
    }
}