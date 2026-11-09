package com.digalco.erp.shared.domain.exception;

import com.digalco.erp.shared.domain.valueobjects.fiscal.InvalidExerciseException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("MalformedPayloadException hierarchy")
class MalformedPayloadExceptionTest {

    @Test
    @DisplayName("is a DomainException")
    void malformedPayload_isDomainException() {
        assertThat(DomainException.class).isAssignableFrom(MalformedPayloadException.class);
    }

    @Test
    @DisplayName("carries the message it was built with")
    void malformedPayload_carriesMessage() {
        var ex = new InvalidExerciseException(3, "must have 2 or 4 digits");

        assertThat(ex).isInstanceOf(MalformedPayloadException.class);
        assertThat(ex.getMessage()).isEqualTo("Invalid exercise '3': must have 2 or 4 digits");
    }

    @Test
    @DisplayName("a concrete re-parented exception is a MalformedPayloadException")
    void malformedPayload_concreteSubclassIsAssignable() {
        var ex = new InvalidExerciseException(25, "must have 2 or 4 digits");

        MalformedPayloadException typed = ex;

        assertThat(typed).isInstanceOf(DomainException.class);
        assertThat(ex.value()).isEqualTo(25);
        assertThat(ex.reason()).isEqualTo("must have 2 or 4 digits");
    }
}
