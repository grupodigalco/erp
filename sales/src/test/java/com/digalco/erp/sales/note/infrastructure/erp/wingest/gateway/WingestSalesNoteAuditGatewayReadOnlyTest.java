package com.digalco.erp.sales.note.infrastructure.erp.wingest.gateway;

import static org.assertj.core.api.Assertions.assertThat;

import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.annotation.Transactional;

@DisplayName("WingestSalesNoteAuditGateway — the audit never writes in the external ERP")
class WingestSalesNoteAuditGatewayReadOnlyTest {

    @Test
    @DisplayName("Every public method of the audit gateway runs in a read only transaction")
    void every_public_method_of_the_audit_gateway_runs_in_a_read_only_transaction() {
        List<Method> publicMethods = Stream.of(WingestSalesNoteAuditGateway.class.getDeclaredMethods())
                .filter(method -> Modifier.isPublic(method.getModifiers()) && !method.isSynthetic())
                .toList();

        assertThat(publicMethods)
                .as("the audit gateway has public methods to guard")
                .isNotEmpty();
        for (Method method : publicMethods) {
            Transactional transactional = method.getAnnotation(Transactional.class);

            assertThat(transactional)
                    .as("the method %s of the audit gateway declares its transaction", method.getName())
                    .isNotNull();
            assertThat(transactional.readOnly())
                    .as("the method %s of the audit gateway is read only", method.getName())
                    .isTrue();
        }
    }
}
