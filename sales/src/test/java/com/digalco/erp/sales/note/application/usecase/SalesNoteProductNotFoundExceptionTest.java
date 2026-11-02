package com.digalco.erp.sales.note.application.usecase;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("SalesNoteProductNotFoundException")
class SalesNoteProductNotFoundExceptionTest {

    @Test
    @DisplayName("the message names every missing sku")
    void theMessageNamesEveryMissingSku() {
        SalesNoteProductNotFoundException exception =
                new SalesNoteProductNotFoundException(List.of("INEXISTENTE_999"));

        assertThat(exception.getMessage()).contains("INEXISTENTE_999");
    }

    @Test
    @DisplayName("the exception exposes the missing skus")
    void theExceptionExposesTheMissingSkus() {
        SalesNoteProductNotFoundException exception =
                new SalesNoteProductNotFoundException(List.of("INEXISTENTE_999", "INEXISTENTE_1000"));

        assertThat(exception.skus()).containsExactly("INEXISTENTE_999", "INEXISTENTE_1000");
    }
}
