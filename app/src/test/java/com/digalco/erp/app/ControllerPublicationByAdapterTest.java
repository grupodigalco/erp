package com.digalco.erp.app;

import com.digalco.erp.catalog.application.usecase.SyncProductUseCase;
import com.digalco.erp.customer.application.usecase.SyncCustomerUseCase;
import com.digalco.erp.provider.application.usecase.SyncProviderUseCase;
import com.digalco.erp.purchase.application.usecase.AuditPurchaseNoteBatchUseCase;
import com.digalco.erp.purchase.application.usecase.AuditPurchaseNoteUseCase;
import com.digalco.erp.purchase.application.usecase.DeletePurchaseNoteUseCase;
import com.digalco.erp.purchase.application.usecase.SyncPurchaseNoteUseCase;
import com.digalco.erp.sales.note.application.usecase.AuditSalesNoteBatchUseCase;
import com.digalco.erp.sales.note.application.usecase.AuditSalesNoteUseCase;
import com.digalco.erp.sales.note.application.usecase.DeleteSalesNoteUseCase;
import com.digalco.erp.sales.note.application.usecase.SyncSalesNoteUseCase;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

@DisplayName("The REST controllers are published by the erp.adapter selector")
class ControllerPublicationByAdapterTest {

    private static final String SELECTOR_PROPERTY = "erp.adapter";

    private static final String WINGEST = "wingest";

    private static final String SQLPYME = "sqlpyme";

    private static final String PRODUCT_CONTROLLER =
            "com.digalco.erp.catalog.infrastructure.http.controller.ProductController";

    private static final String CUSTOMER_CONTROLLER =
            "com.digalco.erp.customer.infrastructure.http.controller.CustomerController";

    private static final String PROVIDER_CONTROLLER =
            "com.digalco.erp.provider.infrastructure.http.controller.ProviderController";

    private static final String SALES_NOTE_SYNC_CONTROLLER =
            "com.digalco.erp.sales.note.infrastructure.http.controller.SalesNoteSyncController";

    private static final String SALES_NOTE_DELETE_CONTROLLER =
            "com.digalco.erp.sales.note.infrastructure.http.controller.SalesNoteDeleteController";

    private static final String SALES_NOTE_AUDIT_CONTROLLER =
            "com.digalco.erp.sales.note.infrastructure.http.controller.SalesNoteAuditController";

    private static final String PURCHASE_NOTE_SYNC_CONTROLLER =
            "com.digalco.erp.purchase.infrastructure.http.controller.PurchaseNoteSyncController";

    private static final String PURCHASE_NOTE_DELETE_CONTROLLER =
            "com.digalco.erp.purchase.infrastructure.http.controller.PurchaseNoteDeleteController";

    private static final String PURCHASE_NOTE_AUDIT_CONTROLLER =
            "com.digalco.erp.purchase.infrastructure.http.controller.PurchaseNoteAuditController";

    // The controller under test is registered as a user configuration, so the
    // class level condition is evaluated by the condition evaluator. The use cases
    // are its collaborators and are replaced by mocks, so the test only exercises
    // the publication rule and never the behaviour of the use cases.
    private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
            .withBean(SyncProductUseCase.class, () -> mock(SyncProductUseCase.class))
            .withBean(SyncCustomerUseCase.class, () -> mock(SyncCustomerUseCase.class))
            .withBean(SyncProviderUseCase.class, () -> mock(SyncProviderUseCase.class))
            .withBean(SyncSalesNoteUseCase.class, () -> mock(SyncSalesNoteUseCase.class))
            .withBean(DeleteSalesNoteUseCase.class, () -> mock(DeleteSalesNoteUseCase.class))
            .withBean(AuditSalesNoteUseCase.class, () -> mock(AuditSalesNoteUseCase.class))
            .withBean(AuditSalesNoteBatchUseCase.class, () -> mock(AuditSalesNoteBatchUseCase.class))
            .withBean(SyncPurchaseNoteUseCase.class, () -> mock(SyncPurchaseNoteUseCase.class))
            .withBean(DeletePurchaseNoteUseCase.class, () -> mock(DeletePurchaseNoteUseCase.class))
            .withBean(AuditPurchaseNoteUseCase.class, () -> mock(AuditPurchaseNoteUseCase.class))
            .withBean(AuditPurchaseNoteBatchUseCase.class, () -> mock(AuditPurchaseNoteBatchUseCase.class));

    static Stream<Arguments> controllers() throws ClassNotFoundException {
        return Stream.of(
                Arguments.of(PRODUCT_CONTROLLER, Class.forName(PRODUCT_CONTROLLER)),
                Arguments.of(CUSTOMER_CONTROLLER, Class.forName(CUSTOMER_CONTROLLER)),
                Arguments.of(PROVIDER_CONTROLLER, Class.forName(PROVIDER_CONTROLLER)),
                Arguments.of(SALES_NOTE_SYNC_CONTROLLER, Class.forName(SALES_NOTE_SYNC_CONTROLLER)),
                Arguments.of(SALES_NOTE_DELETE_CONTROLLER, Class.forName(SALES_NOTE_DELETE_CONTROLLER)),
                Arguments.of(SALES_NOTE_AUDIT_CONTROLLER, Class.forName(SALES_NOTE_AUDIT_CONTROLLER)),
                Arguments.of(PURCHASE_NOTE_SYNC_CONTROLLER, Class.forName(PURCHASE_NOTE_SYNC_CONTROLLER)),
                Arguments.of(PURCHASE_NOTE_DELETE_CONTROLLER, Class.forName(PURCHASE_NOTE_DELETE_CONTROLLER)),
                Arguments.of(PURCHASE_NOTE_AUDIT_CONTROLLER, Class.forName(PURCHASE_NOTE_AUDIT_CONTROLLER)));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("controllers")
    @DisplayName("The controller is registered when the wingest selector is active")
    void theControllerIsRegisteredWhenTheWingestSelectorIsActive(String className, Class<?> controllerType) {
        contextRunner
                .withUserConfiguration(controllerType)
                .withPropertyValues(SELECTOR_PROPERTY + "=" + WINGEST)
                .run(context -> {
                    assertThat(context).hasNotFailed();
                    assertThat(context)
                            .as("%s must be published when %s=%s", className, SELECTOR_PROPERTY, WINGEST)
                            .hasSingleBean(controllerType);
                });
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("controllers")
    @DisplayName("The controller is not registered when another vendor is selected")
    void theControllerIsNotRegisteredWhenAnotherVendorIsSelected(String className, Class<?> controllerType) {
        contextRunner
                .withUserConfiguration(controllerType)
                .withPropertyValues(SELECTOR_PROPERTY + "=" + SQLPYME)
                .run(context -> {
                    assertThat(context).hasNotFailed();
                    assertThat(context)
                            .as("%s must not be published when %s=%s", className, SELECTOR_PROPERTY, SQLPYME)
                            .doesNotHaveBean(controllerType);
                });
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("controllers")
    @DisplayName("The controller is not registered when the selector is absent")
    void theControllerIsNotRegisteredWhenTheSelectorIsAbsent(String className, Class<?> controllerType) {
        contextRunner
                .withUserConfiguration(controllerType)
                .run(context -> {
                    assertThat(context).hasNotFailed();
                    assertThat(context)
                            .as("%s must not be published when %s is absent", className, SELECTOR_PROPERTY)
                            .doesNotHaveBean(controllerType);
                });
    }
}
