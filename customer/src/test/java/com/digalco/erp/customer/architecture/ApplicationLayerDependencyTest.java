package com.digalco.erp.customer.architecture;

import static org.assertj.core.api.Assertions.assertThat;

import com.digalco.erp.testsupport.architecture.LayerDependencyScanner;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;

class ApplicationLayerDependencyTest {

    @Test
    void application_layer_does_not_import_infrastructure_packages() {
        List<String> violations = LayerDependencyScanner.applicationImportsOfInfrastructure(Path.of("src/main/java"));
        assertThat(violations).isEmpty();
    }
}
