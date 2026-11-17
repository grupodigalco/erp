package com.digalco.erp.purchase.architecture;

import static org.assertj.core.api.Assertions.assertThat;

import com.digalco.erp.testsupport.architecture.LayerDependencyScanner;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("Purchase precision guard")
class PrecisionGuardTest {

    private static final Path DOMAIN_ROOT = Path.of("src/main/java/com/digalco/erp/purchase/note/domain");

    @Test
    @DisplayName("the purchase domain does not construct a decimal value with a loss of precision")
    void the_purchase_domain_does_not_construct_a_decimal_value_with_a_loss_of_precision() {
        List<String> violations = LayerDependencyScanner.precisionLosingConstructors(DOMAIN_ROOT);

        assertThat(violations).isEmpty();
    }
}
