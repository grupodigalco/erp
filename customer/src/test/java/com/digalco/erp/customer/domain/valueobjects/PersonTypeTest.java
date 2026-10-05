package com.digalco.erp.customer.domain.valueobjects;

import com.digalco.erp.shared.domain.valueobjects.person.PersonType;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("PersonType enum")
class PersonTypeTest {

    @Test
    @DisplayName("declares exactly two values: PHYSICAL, LEGAL")
    void declaresTwoValues() {
        assertThat(PersonType.values())
                .containsExactly(
                        PersonType.PHYSICAL,
                        PersonType.LEGAL);
    }

}
