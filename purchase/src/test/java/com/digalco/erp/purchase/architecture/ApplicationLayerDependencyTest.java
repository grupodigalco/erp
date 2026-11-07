package com.digalco.erp.purchase.architecture;

import static org.assertj.core.api.Assertions.assertThat;

import com.digalco.erp.testsupport.architecture.LayerDependencyScanner;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

class ApplicationLayerDependencyTest {

    private static final Path MODULE_SOURCE_ROOT = Path.of("src/main/java");

    private static final Path PURCHASE_ROOT = MODULE_SOURCE_ROOT.resolve(Path.of("com/digalco/erp/purchase"));

    private static final Path PORTS_ROOT = PURCHASE_ROOT.resolve(Path.of("application/ports"));

    private static final List<String> INNER_LAYER_PREFIXES = List.of(
            "com.digalco.erp.purchase.domain",
            "com.digalco.erp.purchase.application");

    private static final Pattern FRAMEWORK_IMPORT = Pattern.compile(
            "(?m)^\\s*import\\s+(?:static\\s+)?(org\\.springframework\\.[\\w.]+|jakarta\\.persistence\\.[\\w.]+)\\s*;");

    private static final Pattern PACKAGE_DECLARATION = Pattern.compile("(?m)^package\\s+([\\w.]+);");

    private static final String PORT_PREFIX = "Erp";

    private static final String PORT_SUFFIX = "Gateway";

    // The capability slot of a port names a domain concept, never a technical role (ADR-008).
    private static final Pattern TECHNICAL_ROLE = Pattern.compile(
            "Repository|Query|Adapter|Service|Port|Validator|Helper|Dao|Facade", Pattern.CASE_INSENSITIVE);

    @Test
    void application_layer_does_not_reference_infrastructure_packages() {
        List<String> violations = LayerDependencyScanner.applicationReferencesToInfrastructure(MODULE_SOURCE_ROOT);
        assertThat(violations).isEmpty();
    }

    @Test
    void domain_and_application_layers_do_not_import_framework_packages() {
        List<String> violations = new ArrayList<>();
        for (Path source : javaSourcesIn(PURCHASE_ROOT)) {
            if (!belongsToInnerLayer(source)) {
                continue;
            }
            String content = read(source);
            var matcher = FRAMEWORK_IMPORT.matcher(content);
            while (matcher.find()) {
                violations.add(PURCHASE_ROOT.relativize(source) + ": imports " + matcher.group(1));
            }
        }
        assertThat(violations).isEmpty();
    }

    @Test
    void every_port_follows_the_erp_gateway_naming_convention() {
        List<String> violations = new ArrayList<>();
        for (Path source : javaSourcesIn(PORTS_ROOT)) {
            String typeName = source.getFileName().toString().replaceFirst("\\.java$", "");
            if (!typeName.startsWith(PORT_PREFIX) || !typeName.endsWith(PORT_SUFFIX)) {
                violations.add(source + ": port " + typeName + " does not follow the "
                        + PORT_PREFIX + "<Capability>" + PORT_SUFFIX + " convention (ADR-008)");
                continue;
            }
            String capability = typeName.substring(PORT_PREFIX.length(), typeName.length() - PORT_SUFFIX.length());
            if (capability.isEmpty() || TECHNICAL_ROLE.matcher(capability).find()) {
                violations.add(source + ": capability " + capability + " is not a domain concept (ADR-008)");
            }
        }
        assertThat(violations).isEmpty();
    }

    @Test
    void every_port_declares_the_package_of_its_location() {
        List<String> violations = new ArrayList<>();
        for (Path source : javaSourcesIn(PORTS_ROOT)) {
            String expected = "com.digalco.erp.purchase.application.ports";
            var matcher = PACKAGE_DECLARATION.matcher(read(source));
            if (!matcher.find() || !expected.equals(matcher.group(1))) {
                violations.add(source + ": package does not match its location " + expected);
            }
        }
        assertThat(violations).isEmpty();
    }

    private static boolean belongsToInnerLayer(Path source) {
        String packageName = packageOf(source);
        return INNER_LAYER_PREFIXES.stream().anyMatch(prefix -> packageName.startsWith(prefix));
    }

    private static String packageOf(Path source) {
        String content = read(source);
        var matcher = PACKAGE_DECLARATION.matcher(content);
        if (!matcher.find()) {
            throw new IllegalStateException("Source declares no package: " + source);
        }
        return matcher.group(1);
    }

    private static List<Path> javaSourcesIn(Path directory) {
        if (!Files.isDirectory(directory)) {
            return List.of();
        }
        try (Stream<Path> sources = Files.walk(directory)) {
            return sources.filter(path -> path.getFileName().toString().endsWith(".java")).sorted().toList();
        } catch (IOException e) {
            throw new UncheckedIOException("Failed to scan sources under: " + directory, e);
        }
    }

    private static String read(Path source) {
        try {
            return Files.readString(source, StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException("Failed to read source: " + source, e);
        }
    }
}
