package com.digalco.erp.purchase.infrastructure.http.controller;

import org.springframework.boot.autoconfigure.SpringBootApplication;

// Test bootstrap for the purchase web slice. The scanned base packages
// deliberately exclude the controller package and the controller is registered
// explicitly by the test's own configuration: a manually registered @Bean is
// not subject to the class-level @ConditionalOnProperty of the controller.
@SpringBootApplication(scanBasePackages = {
        "com.digalco.erp.purchase.application"
})
class PurchaseNoteTestApplication {
}
