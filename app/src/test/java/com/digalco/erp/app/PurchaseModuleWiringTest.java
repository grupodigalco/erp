package com.digalco.erp.app;

import com.digalco.erp.purchase.application.ports.ErpPurchaseNoteAuditGateway;
import com.digalco.erp.purchase.application.ports.ErpPurchaseNoteGateway;
import com.digalco.erp.purchase.application.usecase.AuditPurchaseNoteBatchUseCase;
import com.digalco.erp.purchase.application.usecase.AuditPurchaseNoteUseCase;
import com.digalco.erp.purchase.application.usecase.DeletePurchaseNoteUseCase;
import com.digalco.erp.purchase.application.usecase.PurchaseNoteAuditor;
import com.digalco.erp.purchase.infrastructure.erp.wingest.gateway.WingestPurchaseNoteAuditGateway;
import com.digalco.erp.purchase.infrastructure.erp.wingest.gateway.WingestPurchaseNoteGateway;
import com.digalco.erp.purchase.infrastructure.erp.wingest.repository.WingestPurchaseNoteJpaRepository;
import com.digalco.erp.purchase.infrastructure.erp.wingest.repository.WingestPurchaseNoteLineJpaRepository;
import com.digalco.erp.purchase.infrastructure.http.controller.PurchaseNoteAuditController;
import com.digalco.erp.purchase.infrastructure.http.controller.PurchaseNoteDeleteController;
import jakarta.persistence.EntityManagerFactory;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.test.context.ActiveProfiles;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@ActiveProfiles("test")
@DisplayName("The purchase module is wired into the application context")
class PurchaseModuleWiringTest {

    @Autowired
    ApplicationContext context;

    @Autowired
    EntityManagerFactory entityManagerFactory;

    @Test
    @DisplayName("The purchase JPA repositories are registered")
    void thePurchaseJpaRepositoriesAreRegistered() {
        assertThat(context.getBean(WingestPurchaseNoteJpaRepository.class)).isNotNull();
        assertThat(context.getBean(WingestPurchaseNoteLineJpaRepository.class)).isNotNull();
    }

    @Test
    @DisplayName("The purchase entities are mapped")
    void thePurchaseEntitiesAreMapped() {
        assertThat(entityManagerFactory.getMetamodel().getEntities())
                .extracting(entity -> entity.getJavaType().getSimpleName())
                .contains("PurchaseNoteEntity", "PurchaseNoteLineEntity");
    }

    @Test
    @DisplayName("The wingest purchase adapters are beans")
    void theWingestPurchaseAdaptersAreBeans() {
        assertThat(context.getBean(ErpPurchaseNoteGateway.class)).isInstanceOf(WingestPurchaseNoteGateway.class);
        assertThat(context.getBean(ErpPurchaseNoteAuditGateway.class))
                .isInstanceOf(WingestPurchaseNoteAuditGateway.class);
    }

    @Test
    @DisplayName("The purchase delete and audit use cases are published")
    void thePurchaseDeleteAndAuditUseCasesArePublished() {
        assertThat(context.getBean(DeletePurchaseNoteUseCase.class)).isNotNull();
        assertThat(context.getBean(PurchaseNoteAuditor.class)).isNotNull();
        assertThat(context.getBean(AuditPurchaseNoteUseCase.class)).isNotNull();
        assertThat(context.getBean(AuditPurchaseNoteBatchUseCase.class)).isNotNull();
    }

    @Test
    @DisplayName("The purchase controllers are registered")
    void thePurchaseControllersAreRegistered() {
        assertThat(context.getBean(PurchaseNoteDeleteController.class)).isNotNull();
        assertThat(context.getBean(PurchaseNoteAuditController.class)).isNotNull();
    }
}
