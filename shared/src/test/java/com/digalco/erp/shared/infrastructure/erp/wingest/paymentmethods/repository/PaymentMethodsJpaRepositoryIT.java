package com.digalco.erp.shared.infrastructure.erp.wingest.paymentmethods.repository;

import com.digalco.erp.shared.infrastructure.erp.wingest.SharedJpaTestConfiguration;
import com.digalco.erp.shared.infrastructure.erp.wingest.paymentmethods.entity.PaymentMethodsEntity;
import com.digalco.erp.shared.infrastructure.erp.wingest.paymentmethods.entity.PaymentMethodsEntityMother;
import com.digalco.erp.testsupport.mssql.AbstractMssqlIT;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.boot.persistence.autoconfigure.EntityScan;
import org.springframework.context.annotation.Import;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.test.context.ActiveProfiles;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ActiveProfiles("test")
@EntityScan(basePackages = "com.digalco.erp.shared.infrastructure.erp.wingest.paymentmethods.entity")
@EnableJpaRepositories(basePackages = "com.digalco.erp.shared.infrastructure.erp.wingest.paymentmethods.repository")
@Import(SharedJpaTestConfiguration.class)
class PaymentMethodsJpaRepositoryIT extends AbstractMssqlIT {

    private static final String PADDED_DESCRIPTION = "Recibo a la Vista" + " ".repeat(21);

    @Autowired
    private PaymentMethodsJpaRepository repository;

    @Autowired
    private TestEntityManager em;

    @Test
    @DisplayName("a description padded like the Wingest dump is found by its trimmed value")
    void findsThePaddedDescriptionOfTheWingestDump() {
        persistRow("G0", PADDED_DESCRIPTION);

        List<PaymentMethodsEntity> found = repository.findAllByTrimmedDesIgnoreCase("Recibo a la Vista");

        assertThat(found).hasSize(1);
        assertThat(found.get(0).getForpag()).isEqualTo("G0");
    }

    @Test
    @DisplayName("the lookup ignores the case of the requested description")
    void ignoresTheCaseOfTheRequestedDescription() {
        persistRow("G1", PADDED_DESCRIPTION);

        List<PaymentMethodsEntity> found = repository.findAllByTrimmedDesIgnoreCase("recibo a la vista");

        assertThat(found).hasSize(1);
        assertThat(found.get(0).getForpag()).isEqualTo("G1");
    }

    @Test
    @DisplayName("a description that is not in the catalogue returns no rows")
    void returnsNoRowsForAnUnknownDescription() {
        persistRow("G2", PADDED_DESCRIPTION);

        List<PaymentMethodsEntity> found = repository.findAllByTrimmedDesIgnoreCase("Una forma de pago inexistente");

        assertThat(found).isEmpty();
    }

    @Test
    @DisplayName("the found row keeps its description exactly as stored, padding included")
    void returnsTheDescriptionExactlyAsStored() {
        persistRow("G3", PADDED_DESCRIPTION);

        List<PaymentMethodsEntity> found = repository.findAllByTrimmedDesIgnoreCase("Recibo a la Vista");

        assertThat(found).hasSize(1);
        assertThat(found.get(0).getDes()).isEqualTo(PADDED_DESCRIPTION);
    }

    private void persistRow(String forpag, String des) {
        PaymentMethodsEntity row = PaymentMethodsEntityMother.aValidPaymentMethodRow()
                .withForpag(forpag)
                .withDes(des)
                .withRecimp(true)
                .build();
        em.persistAndFlush(row);
        em.clear();
    }
}
