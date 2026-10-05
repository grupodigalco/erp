package com.digalco.erp.customer.domain.valueobjects;

import com.digalco.erp.shared.domain.valueobjects.identity.IdentificationType;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("IdentificationType enum")
class IdentificationTypeTest {

    @Test
    @DisplayName("declares exactly seven values in declaration order")
    void declaresSevenValues() {
        assertThat(IdentificationType.values())
                .containsExactly(
                        IdentificationType.NIF_CIF_NIE,
                        IdentificationType.NIF_IVA,
                        IdentificationType.PASSPORT,
                        IdentificationType.OFFICIAL_DOCUMENT,
                        IdentificationType.RESIDENCE_CERTIFICATE,
                        IdentificationType.OTHER_DOCUMENT,
                        IdentificationType.NOT_CENSUSED);
    }

}
