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

class FrameworkReferenceScannerTest {

    private static final String DOMAIN_FILE = "com/digalco/erp/customer/domain/valueobjects/Nif.java";

    private static final String APPLICATION_FILE = "com/digalco/erp/customer/application/dto/CustomerDto.java";

    @TempDir
    Path sourceRoot;

    @Test
    @DisplayName("a Jackson import in a domain file is reported")
    void jackson_import_in_domain_file_is_reported() throws IOException {
        write(DOMAIN_FILE, """
                package com.digalco.erp.customer.domain.valueobjects;

                import com.fasterxml.jackson.annotation.JsonProperty;

                record Nif(String value) {
                }
                """);

        List<String> violations = scanDomain();

        assertThat(violations).containsExactly(
                "com/digalco/erp/customer/domain/valueobjects/Nif.java:3: import com.fasterxml.jackson.annotation.JsonProperty;");
    }

    @Test
    @DisplayName("a Jakarta Validation import in a domain file is reported")
    void jakarta_validation_import_in_domain_file_is_reported() throws IOException {
        write(DOMAIN_FILE, """
                package com.digalco.erp.customer.domain.valueobjects;

                import jakarta.validation.constraints.NotBlank;

                record Nif(String value) {
                }
                """);

        List<String> violations = scanDomain();

        assertThat(violations).containsExactly(
                "com/digalco/erp/customer/domain/valueobjects/Nif.java:3: import jakarta.validation.constraints.NotBlank;");
    }

    @Test
    @DisplayName("a static framework import in a domain file is reported")
    void static_framework_import_in_domain_file_is_reported() throws IOException {
        write(DOMAIN_FILE, """
                package com.digalco.erp.customer.domain.valueobjects;

                import static org.springframework.util.StringUtils.trimWhitespace;

                record Nif(String value) {
                }
                """);

        List<String> violations = scanDomain();

        assertThat(violations).containsExactly(
                "com/digalco/erp/customer/domain/valueobjects/Nif.java:3: import static org.springframework.util.StringUtils.trimWhitespace;");
    }

    @Test
    @DisplayName("a fully qualified framework usage in a domain file is reported")
    void fully_qualified_framework_usage_in_domain_file_is_reported() throws IOException {
        write(DOMAIN_FILE, """
                package com.digalco.erp.customer.domain.valueobjects;

                record Nif(String value) {
                    String label() {
                        return org.springframework.util.StringUtils.capitalize(value);
                    }
                }
                """);

        List<String> violations = scanDomain();

        assertThat(violations).containsExactly(
                "com/digalco/erp/customer/domain/valueobjects/Nif.java:5: return org.springframework.util.StringUtils.capitalize(value);");
    }

    @Test
    @DisplayName("a clean domain file reports nothing")
    void clean_domain_file_reports_nothing() throws IOException {
        write(DOMAIN_FILE, """
                package com.digalco.erp.customer.domain.valueobjects;

                import java.util.Optional;

                record Nif(String value) {
                    Optional<String> normalized() {
                        return Optional.of(value.trim());
                    }
                }
                """);

        assertThat(scanDomain()).isEmpty();
    }

    @Test
    @DisplayName("a framework package mentioned in a comment or in a literal reports nothing")
    void framework_package_mentioned_in_comment_or_literal_reports_nothing() throws IOException {
        write(DOMAIN_FILE, """
                package com.digalco.erp.customer.domain.valueobjects;

                // the domain never imports org.springframework.stereotype.Component
                /* jakarta.validation.constraints.NotBlank belongs to the application DTOs */

                record Nif(String value) {
                    String label() {
                        return "lombok.Getter is not here";
                    }
                }
                """);

        assertThat(scanDomain()).isEmpty();
    }

    @Test
    @DisplayName("an application DTO with Jakarta Validation annotations is not reported")
    void application_dto_with_jakarta_validation_is_not_reported() throws IOException {
        write(APPLICATION_FILE, """
                package com.digalco.erp.customer.application.dto;

                import jakarta.validation.constraints.NotBlank;

                record CustomerDto(@NotBlank String legalName) {
                }
                """);

        assertThat(LayerDependencyScanner.applicationFrameworkReferences(sourceRoot)).isEmpty();
    }

    @Test
    @DisplayName("a Spring reference in an application file is reported")
    void spring_reference_in_application_file_is_reported() throws IOException {
        write(APPLICATION_FILE, """
                package com.digalco.erp.customer.application.dto;

                import org.springframework.stereotype.Component;

                record CustomerDto(String legalName) {
                }
                """);

        List<String> violations = LayerDependencyScanner.applicationFrameworkReferences(sourceRoot);

        assertThat(violations).containsExactly(
                "com/digalco/erp/customer/application/dto/CustomerDto.java:3: import org.springframework.stereotype.Component;");
    }

    @Test
    @DisplayName("a source root without a domain layer fails loudly")
    void source_root_without_domain_layer_fails_loudly() throws IOException {
        write(APPLICATION_FILE, """
                package com.digalco.erp.customer.application.dto;

                record CustomerDto(String legalName) {
                }
                """);

        assertThatIllegalStateException()
                .isThrownBy(() -> LayerDependencyScanner.domainFrameworkReferences(sourceRoot))
                .withMessageContaining(sourceRoot.toAbsolutePath().toString());
    }

    @Test
    @DisplayName("a domain file nested under a subdomain package is found")
    void domain_file_nested_under_a_subdomain_package_is_found() throws IOException {
        write("com/digalco/erp/sales/note/domain/valueobjects/SalesNoteId.java", """
                package com.digalco.erp.sales.note.domain.valueobjects;

                import lombok.Getter;

                record SalesNoteId(String number) {
                }
                """);

        List<String> violations = scanDomain();

        assertThat(violations).containsExactly(
                "com/digalco/erp/sales/note/domain/valueobjects/SalesNoteId.java:3: import lombok.Getter;");
    }

    private void write(String relativePath, String content) throws IOException {
        Path target = sourceRoot.resolve(relativePath);
        Files.createDirectories(target.getParent());
        Files.writeString(target, content, StandardCharsets.UTF_8);
    }

    private List<String> scanDomain() {
        return LayerDependencyScanner.domainFrameworkReferences(sourceRoot);
    }
}
