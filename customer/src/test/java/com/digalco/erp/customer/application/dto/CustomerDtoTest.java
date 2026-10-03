package com.digalco.erp.customer.application.dto;

import jakarta.validation.constraints.NotNull;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Shape tests for {@link CustomerDto}.
 *
 * <p>Asserts the Jakarta Bean Validation annotations that the controller
 * boundary relies on as defence in depth: {@code @NotNull} on the
 * mandatory fields. The {@link #registrationDate_carries_NotNull()} test
 * pins the
 * {@code customer-registrationdate-required-and-ts-stamping}
 * change — {@code registrationDate} is required by the domain invariant
 * and the DTO must reject {@code null} at the controller boundary so the
 * bridge never receives a payload missing the field.
 *
 * <p>Reflection is used on purpose: a single missing annotation does not
 * show up in a happy-path integration test (the validation only fires
 * when the DTO is null in that field, which a happy-path payload never is).
 * A reflection assertion catches the regression immediately.
 */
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