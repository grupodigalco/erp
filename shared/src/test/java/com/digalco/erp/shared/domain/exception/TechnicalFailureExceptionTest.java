package com.digalco.erp.shared.domain.exception;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("TechnicalFailureException — the marker of a technical failure of the bridge")
class TechnicalFailureExceptionTest {

    @Test
    @DisplayName("It is a RuntimeException and not a DomainException: a technical failure is not a business rule")
    void technicalFailure_isNotADomainException() {
        var ex = new TechnicalFailureException("connectivity: db down");

        assertThat(ex).isInstanceOf(RuntimeException.class);
        assertThat(ex).isNotInstanceOf(DomainException.class);
    }

    @Test
    @DisplayName("It carries the classified message")
    void technicalFailure_carriesTheClassifiedMessage() {
        var ex = new TechnicalFailureException("connectivity: db down");

        assertThat(ex.message()).isEqualTo("connectivity: db down");
        assertThat(ex.getMessage()).isEqualTo("connectivity: db down");
    }
}
