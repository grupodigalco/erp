package com.digalco.erp.shared.application.audit;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("AuditColumnKey — the vendor-neutral vocabulary of the comparable columns")
class AuditColumnKeyTest {

    @Test
    @DisplayName("The vocabulary declares the delivery postal code of the header")
    void the_vocabulary_declares_the_delivery_postal_code_of_the_header() {
        assertThat(AuditColumnKey.values()).contains(AuditColumnKey.DELIVERY_POSTAL_CODE);
    }

    @Test
    @DisplayName("The vocabulary declares the payment method, the column the purchase audit already compares")
    void the_vocabulary_declares_the_payment_method_the_column_the_purchase_audit_already_compares() {
        assertThat(AuditColumnKey.values()).contains(AuditColumnKey.PAYMENT_METHOD);
    }

    @Test
    @DisplayName("The vocabulary names no physical column of the external ERP")
    void the_vocabulary_names_no_physical_column_of_the_external_erp() {
        // The field of a discrepancy is a semantic key, never the name of the column that the
        // external ERP uses: the physical name is the business of the adapter of each module.
        assertThat(namesOfTheVocabulary())
                .doesNotContain("CODPOSENV")
                .doesNotContain("FORPAG");
    }

    private static List<String> namesOfTheVocabulary() {
        return Arrays.stream(AuditColumnKey.values()).map(Enum::name).toList();
    }
}
