package com.digalco.erp.purchase.note.application;

import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;

// Test bootstrap for the purchase note use case slice. It lives in the package tree
// of the use cases under test, so @DataJpaTest finds it while walking up the
// package hierarchy, and the JPA slice bootstrap (PurchaseNoteJpaTestConfiguration)
// stays out of the way in its own branch.
@SpringBootConfiguration
@EnableAutoConfiguration
public class PurchaseNoteUseCaseJpaTestConfiguration {
}
