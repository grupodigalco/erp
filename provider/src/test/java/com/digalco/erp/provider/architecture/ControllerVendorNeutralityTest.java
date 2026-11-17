package com.digalco.erp.provider.architecture;

import static org.assertj.core.api.Assertions.assertThat;

import com.digalco.erp.testsupport.architecture.LayerDependencyScanner;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("The REST controllers of provider are agnostic to the active ERP adapter")
class ControllerVendorNeutralityTest {

    private static final Path MODULE_SOURCE_ROOT = Path.of("src/main/java");

    @Test
    @DisplayName("no controller declares a vendor condition nor depends on the ERP adapter")
    void no_controller_declares_a_vendor_condition() {
        List<String> violations = LayerDependencyScanner.controllerVendorConditioning(MODULE_SOURCE_ROOT);

        assertThat(violations).isEmpty();
    }
}
