package com.digalco.erp.purchase.note.infrastructure.http.controller;

import com.digalco.erp.shared.infrastructure.http.RestDateSerializationConfiguration;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Import;

// Test bootstrap for the purchase web slice. The scanned base packages
// deliberately exclude the controller package and the controller is registered
// explicitly by the test's own configuration: a manually registered @Bean is
// not subject to the class-level @ConditionalOnProperty of the controller.
@SpringBootApplication(scanBasePackages = {
        "com.digalco.erp.purchase.note.application"
})
@Import(RestDateSerializationConfiguration.class)
class PurchaseNoteTestApplication {
}
