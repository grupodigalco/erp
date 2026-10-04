package com.digalco.erp.customer.domain.valueobjects;

import com.digalco.erp.shared.domain.exception.InvalidRegistrationDateException;
import com.digalco.erp.shared.domain.valueobjects.DateTime;

import java.time.LocalDateTime;

public record RegistrationDate(DateTime dateTime) {

    public static RegistrationDate of(DateTime dateTime) {
        if (dateTime == null) {
            throw new InvalidRegistrationDateException(null, "required");
        }
        if (dateTime.value().isAfter(LocalDateTime.now())) {
            throw new InvalidRegistrationDateException(dateTime.value(),
                    "in the future");
        }
        return new RegistrationDate(dateTime);
    }
}