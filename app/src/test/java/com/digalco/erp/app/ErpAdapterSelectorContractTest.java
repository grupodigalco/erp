package com.digalco.erp.app;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.io.ClassPathResource;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;

class ErpAdapterSelectorContractTest {

    private static final String SELECTOR_PROPERTY = "erp.adapter";
    private static final String WINGEST = "wingest";

    @ParameterizedTest
    @ValueSource(strings = {
            "com.digalco.erp.customer.infrastructure.erp.wingest.adapter.WingestCustomerGateway",
            "com.digalco.erp.customer.infrastructure.erp.wingest.adapter.WingestCifValidator",
            "com.digalco.erp.customer.infrastructure.erp.wingest.adapter.WingestPaymentDaysValidator",
            "com.digalco.erp.provider.infrastructure.erp.wingest.gateway.WingestProviderGateway",
            "com.digalco.erp.provider.infrastructure.erp.wingest.adapter.WingestProviderCifValidator",
            "com.digalco.erp.provider.infrastructure.erp.wingest.adapter.WingestProviderPaymentDaysValidator",
            "com.digalco.erp.shared.infrastructure.erp.wingest.postalcodes.repository.WingestPostalCodeGateway",
            "com.digalco.erp.shared.infrastructure.erp.wingest.postalcodes.config.WingestPostalCodeLookupConfiguration",
            "com.digalco.erp.shared.infrastructure.erp.wingest.paymentmethods.repository.WingestPaymentMethodGateway",
            "com.digalco.erp.shared.infrastructure.erp.wingest.counter.service.WingestCounterService",
            "com.digalco.erp.sales.note.infrastructure.erp.wingest.gateway.WingestSalesNoteGateway",
            "com.digalco.erp.purchase.infrastructure.erp.wingest.gateway.WingestPurchaseNoteGateway",
            "com.digalco.erp.purchase.infrastructure.erp.wingest.gateway.WingestPurchaseNoteAuditGateway"
    })
    void wingest_adapter_binds_to_the_single_global_selector(String className) throws ClassNotFoundException {
        Class<?> adapterClass = Class.forName(className);

        ConditionalOnProperty condition = adapterClass.getAnnotation(ConditionalOnProperty.class);

        assertThat(condition)
                .as("%s must declare @ConditionalOnProperty", className)
                .isNotNull();
        assertThat(condition.name())
                .as("%s must bind to the single selector %s", className, SELECTOR_PROPERTY)
                .containsExactly(SELECTOR_PROPERTY);
        assertThat(condition.havingValue())
                .as("%s must select the wingest vendor", className)
                .isEqualTo(WINGEST);
        assertThat(condition.prefix())
                .as("%s must not use a prefix, the full property name is used", className)
                .isEmpty();
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "com.digalco.erp.purchase.infrastructure.gateway.ProviderReferenceGateway",
            "com.digalco.erp.purchase.infrastructure.gateway.PaymentMethodReferenceGateway",
            "com.digalco.erp.purchase.infrastructure.gateway.ProductReferenceGateway"
    })
    void purchase_reference_adapters_do_not_bind_to_the_vendor_selector(String className) throws ClassNotFoundException {
        Class<?> adapterClass = Class.forName(className);

        ConditionalOnProperty condition = adapterClass.getAnnotation(ConditionalOnProperty.class);

        assertThat(condition)
                .as("%s delegates in the public application API of the owner module, it must not be bound to the vendor selector", className)
                .isNull();
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "com.digalco.erp.catalog.infrastructure.http.controller.ProductController",
            "com.digalco.erp.customer.infrastructure.http.controller.CustomerController",
            "com.digalco.erp.provider.infrastructure.http.controller.ProviderController",
            "com.digalco.erp.sales.note.infrastructure.http.controller.SalesNoteSyncController",
            "com.digalco.erp.sales.note.infrastructure.http.controller.SalesNoteDeleteController",
            "com.digalco.erp.sales.note.infrastructure.http.controller.SalesNoteAuditController",
            "com.digalco.erp.purchase.infrastructure.http.controller.PurchaseNoteSyncController",
            "com.digalco.erp.purchase.infrastructure.http.controller.PurchaseNoteDeleteController",
            "com.digalco.erp.purchase.infrastructure.http.controller.PurchaseNoteAuditController"
    })
    void controllers_are_published_by_the_single_global_selector(String className) throws ClassNotFoundException {
        Class<?> controllerClass = Class.forName(className);

        ConditionalOnProperty condition = controllerClass.getAnnotation(ConditionalOnProperty.class);

        assertThat(condition)
                .as("%s must declare @ConditionalOnProperty", className)
                .isNotNull();
        assertThat(condition.name())
                .as("%s must bind to the single selector %s", className, SELECTOR_PROPERTY)
                .containsExactly(SELECTOR_PROPERTY);
        assertThat(condition.havingValue())
                .as("%s must select the wingest vendor", className)
                .isEqualTo(WINGEST);
        assertThat(condition.prefix())
                .as("%s must not use a prefix, the full property name is used", className)
                .isEmpty();
        assertThat(controllerClass.getAnnotation(ConditionalOnBean.class))
                .as("%s must not be gated by the existence of an internal bean: a missing bean would remove the endpoint in silence",
                        className)
                .isNull();
    }

    @Test
    void application_configuration_declares_only_the_single_global_selector() throws IOException {
        String applicationYaml = new String(
                new ClassPathResource("application.yml").getInputStream().readAllBytes(),
                StandardCharsets.UTF_8);

        assertThat(applicationYaml)
                .as("application.yml must declare the global selector")
                .contains("erp:\n  adapter: wingest");
        assertThat(applicationYaml)
                .as("application.yml must not declare per-module selectors")
                .doesNotContain("customer:", "provider:", "postalCodes:", "paymentMethods:");
    }
}
