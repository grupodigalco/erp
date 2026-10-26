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

class LayerDependencyScannerTest {

    private static final String APPLICATION_FILE = "com/digalco/erp/customer/application/usecase/Foo.java";

    @TempDir
    Path sourceRoot;

    @Test
    @DisplayName("a plain infrastructure import in an application file is reported")
    void plain_infrastructure_import_in_application_file_is_reported() throws IOException {
        write(APPLICATION_FILE, """
                package com.digalco.erp.customer.application.usecase;

                import com.digalco.erp.shared.infrastructure.erp.mapping.MappingUtils;

                class Foo {
                }
                """);

        List<String> violations = scan();

        assertThat(violations).hasSize(1);
        assertThat(violations.get(0)).startsWith(APPLICATION_FILE + ":3:");
    }

    @Test
    @DisplayName("a static infrastructure import in an application file is reported")
    void static_infrastructure_import_in_application_file_is_reported() throws IOException {
        write(APPLICATION_FILE, """
                package com.digalco.erp.customer.application.usecase;

                import static com.digalco.erp.shared.infrastructure.erp.mapping.MappingUtils.nullIfBlank;

                class Foo {
                }
                """);

        List<String> violations = scan();

        assertThat(violations).hasSize(1);
        assertThat(violations.get(0)).startsWith(APPLICATION_FILE + ":3:");
    }

    @Test
    @DisplayName("a wildcard infrastructure import in an application file is reported")
    void wildcard_infrastructure_import_in_application_file_is_reported() throws IOException {
        write(APPLICATION_FILE, """
                package com.digalco.erp.customer.application.usecase;

                import com.digalco.erp.shared.infrastructure.*;

                class Foo {
                }
                """);

        List<String> violations = scan();

        assertThat(violations).hasSize(1);
        assertThat(violations.get(0)).startsWith(APPLICATION_FILE + ":3:");
    }

    @Test
    @DisplayName("a wildcard nested infrastructure import in an application file is reported")
    void wildcard_nested_infrastructure_import_in_application_file_is_reported() throws IOException {
        write(APPLICATION_FILE, """
                package com.digalco.erp.customer.application.usecase;

                import com.digalco.erp.shared.infrastructure.erp.*;

                class Foo {
                }
                """);

        List<String> violations = scan();

        assertThat(violations).hasSize(1);
        assertThat(violations.get(0)).startsWith(APPLICATION_FILE + ":3:");
    }

    @Test
    @DisplayName("an infrastructure import with a trailing comment is reported")
    void infrastructure_import_with_trailing_comment_is_reported() throws IOException {
        write(APPLICATION_FILE, """
                package com.digalco.erp.customer.application.usecase;

                import com.digalco.erp.shared.infrastructure.erp.mapping.MappingUtils; // ADR-021

                class Foo {
                }
                """);

        List<String> violations = scan();

        assertThat(violations).hasSize(1);
        assertThat(violations.get(0)).startsWith(APPLICATION_FILE + ":3:");
    }

    @Test
    @DisplayName("a fully qualified infrastructure usage in an application file is reported")
    void fully_qualified_infrastructure_usage_in_application_file_is_reported() throws IOException {
        write(APPLICATION_FILE, """
                package com.digalco.erp.customer.application.usecase;

                class Foo {
                    String value(String raw) {
                        return com.digalco.erp.shared.infrastructure.erp.mapping.MappingUtils.nullIfBlank(raw);
                    }
                }
                """);

        List<String> violations = scan();

        assertThat(violations).hasSize(1);
        assertThat(violations.get(0)).startsWith(APPLICATION_FILE + ":5:");
    }

    @Test
    @DisplayName("an infrastructure import in a deeper module package is reported")
    void infrastructure_import_in_deeper_module_package_is_reported() throws IOException {
        write(APPLICATION_FILE, """
                package com.digalco.erp.customer.application.usecase;

                import com.digalco.erp.a.b.infrastructure.Foo;

                class Foo {
                }
                """);

        List<String> violations = scan();

        assertThat(violations).hasSize(1);
        assertThat(violations.get(0)).startsWith(APPLICATION_FILE + ":3:");
    }

    @Test
    @DisplayName("a clean application file reports nothing")
    void clean_application_file_reports_nothing() throws IOException {
        write(APPLICATION_FILE, """
                package com.digalco.erp.customer.application.usecase;

                import com.digalco.erp.customer.domain.valueobjects.Nif;

                class Foo {
                    Nif nif() {
                        return Nif.create("B12345678");
                    }
                }
                """);

        assertThat(scan()).isEmpty();
    }

    @Test
    @DisplayName("an infrastructure import outside the application layer reports nothing")
    void infrastructure_import_outside_application_layer_is_not_reported() throws IOException {
        write("com/digalco/erp/shared/infrastructure/erp/mapping/MappingUtils.java", """
                package com.digalco.erp.shared.infrastructure.erp.mapping;

                import com.digalco.erp.customer.domain.valueobjects.Nif;

                class MappingUtils {
                }
                """);
        write(APPLICATION_FILE, """
                package com.digalco.erp.customer.application.usecase;

                import com.digalco.erp.customer.domain.valueobjects.Nif;

                class Foo {
                }
                """);

        assertThat(scan()).isEmpty();
    }

    @Test
    @DisplayName("a comment mentioning the infrastructure package reports nothing")
    void comment_mentioning_infrastructure_package_is_not_reported() throws IOException {
        write(APPLICATION_FILE, """
                package com.digalco.erp.customer.application.usecase;

                // see com.digalco.erp.shared.infrastructure for details
                /* the com.digalco.erp.shared.infrastructure package is an adapter concern */

                class Foo {
                }
                """);

        assertThat(scan()).isEmpty();
    }

    @Test
    @DisplayName("a non existent source root fails loudly")
    void non_existent_source_root_fails_loudly() {
        assertThatIllegalStateException()
                .isThrownBy(() -> LayerDependencyScanner.applicationReferencesToInfrastructure(sourceRoot.resolve("missing")))
                .withMessageContaining(sourceRoot.resolve("missing").toAbsolutePath().toString());
    }

    @Test
    @DisplayName("a source root without an application layer fails loudly")
    void source_root_without_application_layer_fails_loudly() throws IOException {
        write("com/digalco/erp/customer/domain/valueobjects/Nif.java", """
                package com.digalco.erp.customer.domain.valueobjects;

                record Nif(String value) {
                }
                """);

        assertThatIllegalStateException()
                .isThrownBy(() -> LayerDependencyScanner.applicationReferencesToInfrastructure(sourceRoot))
                .withMessageContaining(sourceRoot.toAbsolutePath().toString());
    }

    @Test
    @DisplayName("multiple violations are sorted by path and then by line number")
    void multiple_violations_are_sorted_by_path_then_line() throws IOException {
        write("com/digalco/erp/zeta/application/Two.java", """
                package com.digalco.erp.zeta.application;

                import com.digalco.erp.shared.infrastructure.erp.mapping.MappingUtils;

                class Two {
                }
                """);
        write("com/digalco/erp/alpha/application/One.java", """
                package com.digalco.erp.alpha.application;

                import com.digalco.erp.shared.infrastructure.erp.mapping.MappingUtils;

                import com.digalco.erp.shared.infrastructure.erp.mapping.Other;

                class One {
                }
                """);

        List<String> violations = scan();

        assertThat(violations).containsExactly(
                "com/digalco/erp/alpha/application/One.java:3: import com.digalco.erp.shared.infrastructure.erp.mapping.MappingUtils;",
                "com/digalco/erp/alpha/application/One.java:5: import com.digalco.erp.shared.infrastructure.erp.mapping.Other;",
                "com/digalco/erp/zeta/application/Two.java:3: import com.digalco.erp.shared.infrastructure.erp.mapping.MappingUtils;");
    }

    private void write(String relativePath, String content) throws IOException {
        Path target = sourceRoot.resolve(relativePath);
        Files.createDirectories(target.getParent());
        Files.writeString(target, content, StandardCharsets.UTF_8);
    }

    private List<String> scan() {
        return LayerDependencyScanner.applicationReferencesToInfrastructure(sourceRoot);
    }
}
