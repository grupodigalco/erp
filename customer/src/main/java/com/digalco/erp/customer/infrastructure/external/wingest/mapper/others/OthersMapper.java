package com.digalco.erp.customer.infrastructure.external.wingest.mapper.others;

import com.digalco.erp.customer.domain.entities.Customer;
import com.digalco.erp.customer.domain.valueobjects.Currency;
import com.digalco.erp.customer.domain.valueobjects.RegistrationDate;
import com.digalco.erp.customer.infrastructure.external.wingest.entity.CustomerEntity;
import com.digalco.erp.customer.infrastructure.external.wingest.entity.CustomerEntityOthersFields;
import com.digalco.erp.customer.infrastructure.external.wingest.mapper.CustomerObsintSerializer;
import com.digalco.erp.customer.infrastructure.external.wingest.mapper.MappingUtils;
import com.digalco.erp.shared.domain.valueobjects.DateTime;

import java.time.LocalDateTime;

public final class OthersMapper {

    private static final int LIBRE1_MAX = 50;
    private static final int OBSINT_MAX = 1048576;

    private static final CustomerObsintSerializer OBSINT_SERIALIZER = new CustomerObsintSerializer();

    private OthersMapper() {
    }

    public static void apply(CustomerEntity entity, Customer customer) {
        CustomerEntityOthersFields w = entity.getOthersFields();
        w.setTs(LocalDateTime.now());
        w.setBloquear(customer.active());
        w.setObs(customer.notes() != null ? customer.notes() : "");
        w.setLibre1(MappingUtils.truncate(
                customer.identification().tradeName().value(),
                LIBRE1_MAX));
        w.setCoddiv(resolveCoddiv(customer.commercial().currency()));
        if (customer.registrationDate() != null) {
            w.setFecalt(customer.registrationDate().dateTime().value());
        }
        if (customer.billingAddress() != null) {
            w.setObsint(MappingUtils.truncate(
                    OBSINT_SERIALIZER.serialize(customer.billingAddress(),
                            customer.contact(),
                            customer.identification()),
                    OBSINT_MAX));
        }
    }

    public static RegistrationDate resolveRegistrationDate(CustomerEntityOthersFields others) {
        return new RegistrationDate(DateTime.of(others.getFecalt()));
    }

    public static String resolveNotes(CustomerEntityOthersFields others) {
        String obs = others.getObs();
        return (obs == null || obs.isBlank()) ? null : obs;
    }

    public static String resolveCoddiv(Currency currency) {
        if (currency == null) {
            return "   ";
        }
        return switch (currency) {
            case EUR -> "   ";
            case USD -> "002";
            case GBP -> "003";
        };
    }
}