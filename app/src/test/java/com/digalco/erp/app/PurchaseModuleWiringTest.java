package com.digalco.erp.app;

import com.digalco.erp.purchase.application.ports.ErpPaymentMethodReferenceGateway;
import com.digalco.erp.purchase.application.ports.ErpProductReferenceGateway;
import com.digalco.erp.purchase.application.ports.ErpProviderReferenceGateway;
import com.digalco.erp.purchase.application.ports.ErpPurchaseNoteAuditGateway;
import com.digalco.erp.purchase.application.ports.ErpPurchaseNoteGateway;
import com.digalco.erp.purchase.application.usecase.AuditPurchaseNoteBatchUseCase;
import com.digalco.erp.purchase.application.usecase.AuditPurchaseNoteUseCase;
import com.digalco.erp.purchase.application.usecase.DeletePurchaseNoteUseCase;
import com.digalco.erp.purchase.application.usecase.PurchaseNoteAuditor;
import com.digalco.erp.purchase.application.usecase.SyncPurchaseNoteUseCase;
import com.digalco.erp.purchase.infrastructure.config.PurchaseNoteConfiguration;
import com.digalco.erp.purchase.infrastructure.erp.wingest.gateway.WingestPaymentMethodReferenceGateway;
import com.digalco.erp.purchase.infrastructure.erp.wingest.gateway.WingestProductReferenceGateway;
import com.digalco.erp.purchase.infrastructure.erp.wingest.gateway.WingestProviderReferenceGateway;
import com.digalco.erp.purchase.infrastructure.erp.wingest.gateway.WingestPurchaseNoteAuditGateway;
import com.digalco.erp.purchase.infrastructure.erp.wingest.gateway.WingestPurchaseNoteGateway;
import com.digalco.erp.purchase.infrastructure.erp.wingest.repository.WingestPurchaseNoteJpaRepository;
import com.digalco.erp.purchase.infrastructure.erp.wingest.repository.WingestPurchaseNoteLineJpaRepository;
import com.digalco.erp.purchase.infrastructure.http.controller.PurchaseNoteAuditController;
import com.digalco.erp.purchase.infrastructure.http.controller.PurchaseNoteDeleteController;
import com.digalco.erp.purchase.infrastructure.http.controller.PurchaseNoteSyncController;
import jakarta.persistence.EntityManagerFactory;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.mvc.method.RequestMappingInfo;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@ActiveProfiles("test")
@DisplayName("The purchase module is wired into the application context")
class PurchaseModuleWiringTest {

    @Autowired
    ApplicationContext context;

    @Autowired
    EntityManagerFactory entityManagerFactory;

    @Autowired
    @Qualifier("requestMappingHandlerMapping")
    RequestMappingHandlerMapping handlerMapping;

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

    @Test
    @DisplayName("The purchase reference ports resolve to the wingest reference adapters")
    void thePurchaseReferencePortsResolveToTheWingestReferenceAdapters() {
        assertThat(context.getBean(ErpProviderReferenceGateway.class))
                .isInstanceOf(WingestProviderReferenceGateway.class);
        assertThat(context.getBean(ErpPaymentMethodReferenceGateway.class))
                .isInstanceOf(WingestPaymentMethodReferenceGateway.class);
        assertThat(context.getBean(ErpProductReferenceGateway.class))
                .isInstanceOf(WingestProductReferenceGateway.class);
    }

    @Test
    @DisplayName("The purchase note configuration is a bean")
    void thePurchaseNoteConfigurationIsABean() {
        assertThat(context.getBean(PurchaseNoteConfiguration.class)).isNotNull();
    }

    @Test
    @DisplayName("The purchase note sync use case is published")
    void thePurchaseNoteSyncUseCaseIsPublished() {
        assertThat(context.getBean(SyncPurchaseNoteUseCase.class)).isNotNull();
    }

    @Test
    @DisplayName("The purchase note sync controller is registered")
    void thePurchaseNoteSyncControllerIsRegistered() {
        assertThat(context.getBean(PurchaseNoteSyncController.class)).isNotNull();
    }

    @Test
    @DisplayName("The purchase note sync endpoint is mapped")
    void thePurchaseNoteSyncEndpointIsMapped() {
        List<Map.Entry<RequestMappingInfo, HandlerMethod>> mappings = handlerMapping.getHandlerMethods().entrySet().stream()
                .filter(entry -> PurchaseNoteSyncController.class.equals(entry.getValue().getBeanType()))
                .toList();

        assertThat(mappings).isNotEmpty();
        assertThat(mappings).anySatisfy(entry -> {
            assertThat(pathPatternsOf(entry.getKey())).contains("/api/purchase-notes/sync");
            assertThat(entry.getKey().getMethodsCondition().getMethods()).contains(RequestMethod.POST);
        });
    }

    private static Set<String> pathPatternsOf(RequestMappingInfo mapping) {
        if (mapping.getPathPatternsCondition() == null) {
            return Set.of();
        }
        return mapping.getPathPatternsCondition().getPatternValues();
    }
}
