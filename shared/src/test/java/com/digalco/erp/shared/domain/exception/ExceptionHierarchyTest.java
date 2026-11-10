package com.digalco.erp.shared.domain.exception;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class ExceptionHierarchyTest {

    @Test
    void malformed_payload_exception_is_a_domain_exception() {
        assertThat(new TestMalformedPayloadException("malformed")).isInstanceOf(DomainException.class);
    }

    @Test
    void not_found_exception_is_a_domain_exception() {
        assertThat(new TestNotFoundException("absent")).isInstanceOf(DomainException.class);
    }

    @Test
    void missing_reference_exception_is_a_domain_exception() {
        assertThat(new TestMissingReferenceException("customer_not_found", "absent")).isInstanceOf(DomainException.class);
    }

    @Test
    void conflict_exception_is_a_domain_exception() {
        assertThat(new TestConflictException("already_invoiced", "conflicting")).isInstanceOf(DomainException.class);
    }

    @Test
    void technical_failure_exception_is_not_a_domain_exception() {
        // The guarantee that a technical failure is never degraded to 422 by a catch of DomainException.
        assertThat(new TechnicalFailureException("db down")).isNotInstanceOf(DomainException.class);
    }

    @Test
    void not_found_exception_carries_the_not_found_error_code() {
        assertThat(new TestNotFoundException("absent").errorCode()).isEqualTo("not_found");
    }

    @Test
    void missing_reference_exception_carries_the_error_code_of_its_constructor() {
        assertThat(new TestMissingReferenceException("customer_not_found", "absent").errorCode())
                .isEqualTo("customer_not_found");
    }

    @Test
    void conflict_exception_carries_the_error_code_of_its_constructor() {
        assertThat(new TestConflictException("already_invoiced", "conflicting").errorCode())
                .isEqualTo("already_invoiced");
    }

    @Test
    void domain_exception_carries_the_message_it_was_built_with() {
        assertThat(new TestNotFoundException("the note is absent").getMessage()).isEqualTo("the note is absent");
    }

    @Test
    void error_code_aware_exposes_the_error_code_of_the_exception() {
        assertThat((ErrorCodeAware) new TestConflictException("already_invoiced", "conflicting"))
                .extracting(ErrorCodeAware::errorCode)
                .isEqualTo("already_invoiced");
    }

    private static final class TestMalformedPayloadException extends MalformedPayloadException {
        TestMalformedPayloadException(String message) {
            super(message);
        }
    }

    private static final class TestNotFoundException extends NotFoundException {
        TestNotFoundException(String message) {
            super(message);
        }
    }

    private static final class TestMissingReferenceException extends MissingReferenceException {
        TestMissingReferenceException(String errorCode, String message) {
            super(errorCode, message);
        }
    }

    private static final class TestConflictException extends ConflictException {
        TestConflictException(String errorCode, String message) {
            super(errorCode, message);
        }
    }
}
