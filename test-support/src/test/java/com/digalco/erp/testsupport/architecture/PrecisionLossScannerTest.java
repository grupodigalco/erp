package com.digalco.erp.testsupport.architecture;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

@DisplayName("Precision loss scanner")
class PrecisionLossScannerTest {

    private static final String DOMAIN_FILE = "com/digalco/erp/shared/domain/valueobjects/money/Amount.java";

    @TempDir
    Path sourceRoot;

    @Test
    @DisplayName("a BigDecimal built from a double literal is reported")
    void a_big_decimal_built_from_a_double_literal_is_reported() throws IOException {
        write(DOMAIN_FILE, """
                package com.digalco.erp.shared.domain.valueobjects.money;

                import java.math.BigDecimal;

                class Amount {
                    BigDecimal value() {
                        return new BigDecimal(0.1);
                    }
                }
                """);

        List<String> violations = scan();

        assertThat(violations).hasSize(1);
        assertThat(violations.get(0)).startsWith(DOMAIN_FILE + ":7:");
    }

    @Test
    @DisplayName("a BigDecimal built from a string literal is not reported")
    void a_big_decimal_built_from_a_string_literal_is_not_reported() throws IOException {
        write(DOMAIN_FILE, """
                package com.digalco.erp.shared.domain.valueobjects.money;

                import java.math.BigDecimal;

                class Amount {
                    BigDecimal value() {
                        return new BigDecimal("0.10");
                    }
                }
                """);

        assertThat(scan()).isEmpty();
    }

    @Test
    @DisplayName("a BigDecimal built through valueOf is not reported")
    void a_big_decimal_built_through_value_of_is_not_reported() throws IOException {
        write(DOMAIN_FILE, """
                package com.digalco.erp.shared.domain.valueobjects.money;

                import java.math.BigDecimal;

                class Amount {
                    BigDecimal value() {
                        return BigDecimal.valueOf(10L);
                    }
                }
                """);

        assertThat(scan()).isEmpty();
    }

    @Test
    @DisplayName("a double in a monetary signature is reported")
    void a_double_in_a_monetary_signature_is_reported() throws IOException {
        write(DOMAIN_FILE, """
                package com.digalco.erp.shared.domain.valueobjects.money;

                class Amount {
                    double totalAmount() {
                        return 0.1d;
                    }
                }
                """);

        List<String> violations = scan();

        assertThat(violations).hasSize(1);
        assertThat(violations.get(0)).startsWith(DOMAIN_FILE + ":4:");
    }

    @Test
    @DisplayName("a float in a quantity signature is reported")
    void a_float_in_a_quantity_signature_is_reported() throws IOException {
        write(DOMAIN_FILE, """
                package com.digalco.erp.shared.domain.valueobjects.money;

                class Amount {
                    Float quantity() {
                        return 1.0f;
                    }
                }
                """);

        assertThat(scan()).hasSize(1);
    }

    @Test
    @DisplayName("a double outside a monetary signature is not reported")
    void a_double_outside_a_monetary_signature_is_not_reported() throws IOException {
        write(DOMAIN_FILE, """
                package com.digalco.erp.shared.domain.valueobjects.money;

                class Amount {
                    double ratio() {
                        return 0.1d;
                    }
                }
                """);

        assertThat(scan()).isEmpty();
    }

    @Test
    @DisplayName("a comment mentioning a double construction is not reported")
    void a_comment_mentioning_a_double_construction_is_not_reported() throws IOException {
        write(DOMAIN_FILE, """
                package com.digalco.erp.shared.domain.valueobjects.money;

                class Amount {
                    // never write new BigDecimal(0.1)
                    Object value() {
                        return null;
                    }
                }
                """);

        assertThat(scan()).isEmpty();
    }

    @Test
    @DisplayName("a non existent source root fails loudly")
    void non_existent_source_root_fails_loudly() {
        assertThatIllegalStateException()
                .isThrownBy(() -> LayerDependencyScanner.precisionLosingConstructors(sourceRoot.resolve("missing")))
                .withMessageContaining(sourceRoot.resolve("missing").toAbsolutePath().toString());
    }

    @Test
    @DisplayName("a source root without source files fails loudly")
    void source_root_without_source_files_fails_loudly() {
        assertThatIllegalStateException()
                .isThrownBy(() -> LayerDependencyScanner.precisionLosingConstructors(sourceRoot))
                .withMessageContaining(sourceRoot.toAbsolutePath().toString());
    }

    @Test
    @DisplayName("multiple violations are sorted by path and then by line number")
    void multiple_violations_are_sorted_by_path_then_line() throws IOException {
        write("com/digalco/erp/zeta/domain/Two.java", """
                package com.digalco.erp.zeta.domain;

                class Two {
                    BigDecimal value() {
                        return new BigDecimal(0.2);
                    }
                }
                """);
        write("com/digalco/erp/alpha/domain/One.java", """
                package com.digalco.erp.alpha.domain;

                class One {
                    BigDecimal value() {
                        return new BigDecimal(0.1);
                    }
                }
                """);

        List<String> violations = scan();

        assertThat(violations).containsExactly(
                "com/digalco/erp/alpha/domain/One.java:5: return new BigDecimal(0.1);",
                "com/digalco/erp/zeta/domain/Two.java:5: return new BigDecimal(0.2);");
    }

    private void write(String relativePath, String content) throws IOException {
        Path target = sourceRoot.resolve(relativePath);
        Files.createDirectories(target.getParent());
        Files.writeString(target, content, StandardCharsets.UTF_8);
    }

    private List<String> scan() {
        return LayerDependencyScanner.precisionLosingConstructors(sourceRoot);
    }
}
