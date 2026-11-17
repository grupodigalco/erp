package com.digalco.erp.app;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.web.servlet.mvc.method.RequestMappingInfo;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@ActiveProfiles("test")
@DisplayName("The nine REST controllers are published in the real application context")
class ControllerPublicationInApplicationContextTest {

    @Autowired
    ApplicationContext context;

    @Autowired
    @Qualifier("requestMappingHandlerMapping")
    RequestMappingHandlerMapping handlerMapping;

    static Stream<Arguments> controllers() throws ClassNotFoundException {
        return Stream.of(
                Arguments.of("com.digalco.erp.catalog.infrastructure.http.controller.ProductController",
                        Class.forName("com.digalco.erp.catalog.infrastructure.http.controller.ProductController")),
                Arguments.of("com.digalco.erp.customer.infrastructure.http.controller.CustomerController",
                        Class.forName("com.digalco.erp.customer.infrastructure.http.controller.CustomerController")),
                Arguments.of("com.digalco.erp.provider.infrastructure.http.controller.ProviderController",
                        Class.forName("com.digalco.erp.provider.infrastructure.http.controller.ProviderController")),
                Arguments.of("com.digalco.erp.sales.note.infrastructure.http.controller.SalesNoteSyncController",
                        Class.forName("com.digalco.erp.sales.note.infrastructure.http.controller.SalesNoteSyncController")),
                Arguments.of("com.digalco.erp.sales.note.infrastructure.http.controller.SalesNoteDeleteController",
                        Class.forName("com.digalco.erp.sales.note.infrastructure.http.controller.SalesNoteDeleteController")),
                Arguments.of("com.digalco.erp.sales.note.infrastructure.http.controller.SalesNoteAuditController",
                        Class.forName("com.digalco.erp.sales.note.infrastructure.http.controller.SalesNoteAuditController")),
                Arguments.of("com.digalco.erp.purchase.note.infrastructure.http.controller.PurchaseNoteSyncController",
                        Class.forName("com.digalco.erp.purchase.note.infrastructure.http.controller.PurchaseNoteSyncController")),
                Arguments.of("com.digalco.erp.purchase.note.infrastructure.http.controller.PurchaseNoteDeleteController",
                        Class.forName("com.digalco.erp.purchase.note.infrastructure.http.controller.PurchaseNoteDeleteController")),
                Arguments.of("com.digalco.erp.purchase.note.infrastructure.http.controller.PurchaseNoteAuditController",
                        Class.forName("com.digalco.erp.purchase.note.infrastructure.http.controller.PurchaseNoteAuditController")));
    }

    @Test
    @DisplayName("The wingest selector is the active one in the application context")
    void theWingestSelectorIsTheActiveOneInTheApplicationContext() {
        assertThat(context.getEnvironment().getProperty("erp.adapter"))
                .as("the base application.yml activates the wingest adapter; the selector chooses the adapter, "
                        + "not the publication of the endpoints, which is vendor agnostic (ADR-064)")
                .isEqualTo("wingest");
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("controllers")
    @DisplayName("The controller is a bean of the application context")
    void theControllerIsABeanOfTheApplicationContext(String className, Class<?> controllerType) {
        assertThat(context.getBean(controllerType))
                .as("%s must be a bean of the running application, its use case is resolved at startup "
                        + "and the controller is published regardless of the active adapter (ADR-064)", className)
                .isNotNull();
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("controllers")
    @DisplayName("The controller exposes at least one endpoint mapping")
    void theControllerExposesAtLeastOneEndpointMapping(String className, Class<?> controllerType) {
        List<RequestMappingInfo> mappings = handlerMapping.getHandlerMethods().entrySet().stream()
                .filter(entry -> controllerType.equals(entry.getValue().getBeanType()))
                .map(Map.Entry::getKey)
                .toList();

        assertThat(mappings)
                .as("%s must expose its endpoint, otherwise Datom loses the route in silence; the endpoint "
                        + "publication does not depend on the active adapter (ADR-064)", className)
                .isNotEmpty();
    }
}
