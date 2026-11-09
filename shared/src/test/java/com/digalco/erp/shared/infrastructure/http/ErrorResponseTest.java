package com.digalco.erp.shared.infrastructure.http;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("ErrorResponse")
class ErrorResponseTest {

    @Test
    @DisplayName("exposes the error code and the message")
    void errorResponse_exposesComponents() {
        var response = new ErrorResponse("validation", "Invalid exercise '3'");

        assertThat(response.error()).isEqualTo("validation");
        assertThat(response.message()).isEqualTo("Invalid exercise '3'");
    }

    @Test
    @DisplayName("two instances with the same components are equal")
    void errorResponse_equalityByComponents() {
        var first = new ErrorResponse("validation", "Invalid exercise '3'");
        var second = new ErrorResponse("validation", "Invalid exercise '3'");
        var different = new ErrorResponse("technical_error", "Invalid exercise '3'");

        assertThat(first).isEqualTo(second);
        assertThat(first).isNotEqualTo(different);
        assertThat(first).hasSameHashCodeAs(second);
    }
}
