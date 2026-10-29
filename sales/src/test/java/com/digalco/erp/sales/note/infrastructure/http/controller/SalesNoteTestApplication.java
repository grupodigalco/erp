package com.digalco.erp.sales.note.infrastructure.http.controller;

import org.springframework.boot.autoconfigure.SpringBootApplication;

// Test bootstrap for the sales web slice. The scanned base packages
// deliberately exclude the controller package: the controller carries
// @ConditionalOnBean(ErpSalesNoteGateway.class), which cannot be satisfied in
// the slice, so it is registered explicitly by the test's own configuration.
@SpringBootApplication(scanBasePackages = {
        "com.digalco.erp.sales.note.application"
})
class SalesNoteTestApplication {
}
