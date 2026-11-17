package com.digalco.erp.purchase.note.infrastructure.erp.wingest;

import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;

// Test bootstrap for the purchase note JPA slice. It lives in the same package
// tree as the repositories under test, so @DataJpaTest finds it while walking
// up the package hierarchy.
@SpringBootConfiguration
@EnableAutoConfiguration
public class PurchaseNoteJpaTestConfiguration {
}
