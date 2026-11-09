package com.digalco.erp.provider.architecture;

import static org.assertj.core.api.Assertions.assertThat;

import com.digalco.erp.testsupport.architecture.LayerDependencyScanner;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;

class DomainFrameworkPurityTest {

    @Test
    void domain_layer_does_not_reference_framework_packages() {
        List<String> violations = LayerDependencyScanner.domainFrameworkReferences(Path.of("src/main/java"));
        assertThat(violations).isEmpty();
    }
}
