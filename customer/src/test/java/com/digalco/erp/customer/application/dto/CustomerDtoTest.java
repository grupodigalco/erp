package com.digalco.erp.customer.application.dto;

import jakarta.validation.constraints.NotNull;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("CustomerDto shape (Bean Validation annotations)")
class CustomerDtoTest {

    @Test
    @DisplayName("registrationDate carries @NotNull (required by the domain invariant)")
    void registrationDate_carries_NotNull() throws Exception {
        Field registrationDate = CustomerDto.class.getDeclaredField("registrationDate");

        NotNull notNull = registrationDate.getAnnotation(NotNull.class);

        assertThat(notNull)
                .as("CustomerDto.registrationDate must carry @NotNull — "
                        + "the domain invariant is required ('todo cliente tiene "
                        + "fecha de alta en Datom'), so the controller boundary "
                        + "must reject null payloads as defence in depth")
                .isNotNull();
    }
}