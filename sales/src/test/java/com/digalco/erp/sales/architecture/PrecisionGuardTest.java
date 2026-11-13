package com.digalco.erp.sales.architecture;

import static org.assertj.core.api.Assertions.assertThat;

import com.digalco.erp.testsupport.architecture.LayerDependencyScanner;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("Sales precision guard")
class PrecisionGuardTest {

    private static final Path DOMAIN_ROOT = Path.of("src/main/java/com/digalco/erp/sales/note/domain");

    @Test
    @DisplayName("the sales domain does not construct a decimal value with a loss of precision")
    void the_sales_domain_does_not_construct_a_decimal_value_with_a_loss_of_precision() {
        List<String> violations = LayerDependencyScanner.precisionLosingConstructors(DOMAIN_ROOT);

        assertThat(violations).isEmpty();
    }
}
