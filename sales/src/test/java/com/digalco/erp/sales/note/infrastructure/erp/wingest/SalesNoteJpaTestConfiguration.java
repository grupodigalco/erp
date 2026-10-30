package com.digalco.erp.sales.note.infrastructure.erp.wingest;

import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;

// Test bootstrap for the sales note JPA slice. It lives in the same package
// tree as the repositories under test, so @DataJpaTest finds it while walking
// up the package hierarchy, and the web slice bootstrap
// (SalesNoteTestApplication) stays out of the way in its own branch.
@SpringBootConfiguration
@EnableAutoConfiguration
public class SalesNoteJpaTestConfiguration {
}
