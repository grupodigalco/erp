package com.digalco.erp.purchase.infrastructure.http.controller;

import org.springframework.boot.autoconfigure.SpringBootApplication;

// Test bootstrap for the purchase web slice. The scanned base packages
// deliberately exclude the controller package: the controller carries
// @ConditionalOnBean on the four ERP ports, which cannot be satisfied in
// the slice, so it is registered explicitly by the test's own configuration.
@SpringBootApplication(scanBasePackages = {
        "com.digalco.erp.purchase.application"
})
class PurchaseNoteTestApplication {
}
