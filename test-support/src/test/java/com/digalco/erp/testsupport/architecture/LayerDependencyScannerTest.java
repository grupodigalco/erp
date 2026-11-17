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

    private static final String CONTROLLER_FILE =
            "com/digalco/erp/sales/note/infrastructure/http/controller/SalesNoteSyncController.java";

    private static final String ADAPTER_FILE =
            "com/digalco/erp/sales/note/infrastructure/erp/wingest/gateway/WingestSalesNoteGateway.java";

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

    @Test
    @DisplayName("a controller conditioned by the ERP selector is reported")
    void controller_conditioned_by_the_erp_selector_is_reported() throws IOException {
        write(CONTROLLER_FILE, """
                package com.digalco.erp.sales.note.infrastructure.http.controller;

                import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;

                @ConditionalOnProperty(name = "erp.adapter", havingValue = "wingest")
                class SalesNoteSyncController {
                }
                """);

        List<String> violations = scanControllers();

        assertThat(violations).hasSize(1);
        assertThat(violations.get(0)).startsWith(CONTROLLER_FILE + ":5:");
        assertThat(violations.get(0)).contains("@ConditionalOnProperty", "erp.adapter");
    }

    @Test
    @DisplayName("a controller conditioned by bean presence is reported")
    void controller_conditioned_by_bean_presence_is_reported() throws IOException {
        write(CONTROLLER_FILE, """
                package com.digalco.erp.sales.note.infrastructure.http.controller;

                import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;

                @ConditionalOnBean(SalesNoteSyncUseCase.class)
                class SalesNoteSyncController {
                }
                """);

        List<String> violations = scanControllers();

        assertThat(violations).hasSize(1);
        assertThat(violations.get(0)).contains("@ConditionalOnBean");
    }

    @Test
    @DisplayName("a controller that injects the ERP selector is reported")
    void controller_that_injects_the_erp_selector_is_reported() throws IOException {
        write(CONTROLLER_FILE, """
                package com.digalco.erp.sales.note.infrastructure.http.controller;

                import org.springframework.beans.factory.annotation.Value;

                class SalesNoteSyncController {

                    @Value("${erp.adapter}")
                    private String activeAdapter;
                }
                """);

        List<String> violations = scanControllers();

        assertThat(violations).hasSize(1);
        assertThat(violations.get(0)).contains("erp.adapter");
    }

    @Test
    @DisplayName("a controller that depends on the ERP adapter infrastructure is reported")
    void controller_that_depends_on_the_erp_adapter_infrastructure_is_reported() throws IOException {
        write(CONTROLLER_FILE, """
                package com.digalco.erp.sales.note.infrastructure.http.controller;

                import com.digalco.erp.sales.note.infrastructure.erp.wingest.gateway.WingestSalesNoteGateway;

                class SalesNoteSyncController {

                    private WingestSalesNoteGateway gateway;
                }
                """);

        List<String> violations = scanControllers();

        assertThat(violations).hasSize(1);
        assertThat(violations.get(0)).contains("infrastructure.erp");
    }

    @Test
    @DisplayName("a vendor agnostic controller is not reported")
    void vendor_agnostic_controller_is_not_reported() throws IOException {
        write(CONTROLLER_FILE, """
                package com.digalco.erp.sales.note.infrastructure.http.controller;

                import com.digalco.erp.sales.note.application.usecase.SyncSalesNoteUseCase;

                class SalesNoteSyncController {

                    private final SyncSalesNoteUseCase useCase;

                    SalesNoteSyncController(SyncSalesNoteUseCase useCase) {
                        this.useCase = useCase;
                    }
                }
                """);

        assertThat(scanControllers()).isEmpty();
    }

    @Test
    @DisplayName("a controller that only mentions the selector in a comment is not reported")
    void controller_that_only_mentions_the_selector_in_a_comment_is_not_reported() throws IOException {
        write(CONTROLLER_FILE, """
                package com.digalco.erp.sales.note.infrastructure.http.controller;

                // This controller is not bound to erp.adapter (ADR-064).
                class SalesNoteSyncController {
                }
                """);

        assertThat(scanControllers()).isEmpty();
    }

    @Test
    @DisplayName("an adapter conditioned by the ERP selector is not reported")
    void adapter_conditioned_by_the_erp_selector_is_not_reported() throws IOException {
        write(ADAPTER_FILE, """
                package com.digalco.erp.sales.note.infrastructure.erp.wingest.gateway;

                import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;

                @ConditionalOnProperty(name = "erp.adapter", havingValue = "wingest")
                class WingestSalesNoteGateway {
                }
                """);

        assertThat(scanControllers()).isEmpty();
    }

    @Test
    @DisplayName("a source root without controllers yields no violations")
    void source_root_without_controllers_yields_no_violations() throws IOException {
        write(ADAPTER_FILE, """
                package com.digalco.erp.sales.note.infrastructure.erp.wingest.gateway;

                class WingestSalesNoteGateway {
                }
                """);

        assertThat(scanControllers()).isEmpty();
    }

    @Test
    @DisplayName("a missing source root fails loudly")
    void missing_source_root_fails_loudly() {
        assertThatIllegalStateException()
                .isThrownBy(() -> LayerDependencyScanner.controllerVendorConditioning(sourceRoot.resolve("missing")))
                .withMessageContaining(sourceRoot.resolve("missing").toAbsolutePath().toString());
    }

    private void write(String relativePath, String content) throws IOException {
        Path target = sourceRoot.resolve(relativePath);
        Files.createDirectories(target.getParent());
        Files.writeString(target, content, StandardCharsets.UTF_8);
    }

    private List<String> scan() {
        return LayerDependencyScanner.applicationReferencesToInfrastructure(sourceRoot);
    }

    private List<String> scanControllers() {
        return LayerDependencyScanner.controllerVendorConditioning(sourceRoot);
    }
}
