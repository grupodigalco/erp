package com.digalco.erp.sales.architecture;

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

    private static final Path MODULE_TEST_SOURCE_ROOT = Path.of("src/test/java");

    private static final Path SALES_ROOT = MODULE_SOURCE_ROOT.resolve(Path.of("com/digalco/erp/sales"));

    private static final Path SALES_TEST_ROOT = MODULE_TEST_SOURCE_ROOT.resolve(Path.of("com/digalco/erp/sales"));

    private static final List<String> REQUIRED_SUBDOMAINS = List.of("note", "invoice");

    private static final List<String> EXPECTED_LEAVES = List.of(
            "domain/entities",
            "domain/exception",
            "domain/valueobjects",
            "application/dto",
            "application/mapper",
            "application/ports",
            "application/usecase",
            "infrastructure/config",
            "infrastructure/erp/wingest/adapter",
            "infrastructure/erp/wingest/entity",
            "infrastructure/erp/wingest/gateway",
            "infrastructure/erp/wingest/mapper",
            "infrastructure/erp/wingest/repository",
            "infrastructure/http/controller");

    private static final String SALES_PACKAGE_PREFIX = "com.digalco.erp.sales";

    private static final Pattern PACKAGE_DECLARATION = Pattern.compile("(?m)^package\\s+([\\w.]+);");

    private static final Pattern PUBLIC_INTERFACE_DECLARATION =
            Pattern.compile("(?m)^(?:@\\w+(?:\\([^)]*\\))?\\s*)*public\\s+(?:abstract\\s+|sealed\\s+|non-sealed\\s+)?interface\\s+(\\w+)\\b");

    private static final Pattern SALES_PACKAGE_REFERENCE =
            Pattern.compile(Pattern.quote(SALES_PACKAGE_PREFIX) + "\\.(\\w+)");

    private static final String GATEWAY_PREFIX = "Erp";

    private static final String GATEWAY_SUFFIX = "Gateway";

    @Test
    void module_source_roots_are_present() {
        List<String> missingRoots = new ArrayList<>();
        for (Path sourceRoot : List.of(SALES_ROOT, SALES_TEST_ROOT)) {
            if (!Files.isDirectory(sourceRoot)) {
                missingRoots.add(sourceRoot.toString());
            }
        }
        assertThat(missingRoots).isEmpty();
    }

    @Test
    void application_layer_does_not_reference_infrastructure_packages() {
        List<String> violations = LayerDependencyScanner.applicationReferencesToInfrastructure(MODULE_SOURCE_ROOT);
        assertThat(violations).isEmpty();
    }

    @Test
    void required_sales_subdomains_expose_the_mirrored_leaf_tree() {
        List<String> violations = new ArrayList<>();
        for (String subdomain : REQUIRED_SUBDOMAINS) {
            Path subdomainRoot = SALES_ROOT.resolve(subdomain);
            if (!Files.isDirectory(subdomainRoot)) {
                violations.add(subdomain + ": missing subdomain directory");
                continue;
            }
            for (String leaf : EXPECTED_LEAVES) {
                Path leafRoot = subdomainRoot.resolve(Path.of(leaf));
                if (!Files.isDirectory(leafRoot)) {
                    violations.add(subdomain + ": missing " + leaf + "/ package");
                } else if (javaSourcesIn(leafRoot).isEmpty() && !Files.exists(leafRoot.resolve(".gitkeep"))) {
                    violations.add(subdomain + ": empty " + leaf + "/ package without .gitkeep");
                }
            }
        }
        assertThat(violations).isEmpty();
    }

    @Test
    void every_sales_subdomain_exposes_erp_gateway_ports() {
        List<String> violations = new ArrayList<>();
        for (String subdomain : salesSubdomains(SALES_ROOT)) {
            Path portsDirectory = SALES_ROOT.resolve(Path.of(subdomain, "application", "ports"));
            if (!Files.isDirectory(portsDirectory)) {
                violations.add(subdomain + ": missing application/ports directory");
                continue;
            }
            List<Path> portSources = javaSourcesIn(portsDirectory);
            if (portSources.isEmpty()) {
                violations.add(subdomain + ": application/ports declares no port source");
                continue;
            }
            for (Path portSource : portSources) {
                if (portSource.getFileName().toString().equals("package-info.java")) {
                    continue;
                }
                violations.addAll(portViolations(portSource));
            }
        }
        assertThat(violations).isEmpty();
    }

    @Test
    void sales_subdomains_do_not_reference_each_other() {
        List<String> violations = new ArrayList<>();
        for (Path salesRoot : List.of(SALES_ROOT, SALES_TEST_ROOT)) {
            List<String> subdomains = salesSubdomains(salesRoot);
            for (Path source : javaSourcesIn(salesRoot)) {
                String owner = subdomainOf(salesRoot, source, subdomains);
                if (owner == null) {
                    continue;
                }
                var matcher = SALES_PACKAGE_REFERENCE.matcher(withoutComments(read(source)));
                while (matcher.find()) {
                    String referenced = matcher.group(1);
                    if (subdomains.contains(referenced) && !referenced.equals(owner)) {
                        violations.add(source + ": references package of subdomain " + referenced);
                    }
                }
            }
        }
        assertThat(violations).isEmpty();
    }

    @Test
    void module_level_flat_layer_packages_are_absent() {
        List<String> presentFlatLayers = new ArrayList<>();
        for (Path salesRoot : List.of(SALES_ROOT, SALES_TEST_ROOT)) {
            for (String layer : List.of("domain", "application", "infrastructure")) {
                if (Files.exists(salesRoot.resolve(layer))) {
                    presentFlatLayers.add(salesRoot.resolve(layer).toString());
                }
            }
        }
        assertThat(presentFlatLayers).isEmpty();
    }

    private static List<String> salesSubdomains(Path salesRoot) {
        if (!Files.isDirectory(salesRoot)) {
            return List.of();
        }
        try (Stream<Path> children = Files.list(salesRoot)) {
            return children.filter(Files::isDirectory)
                    .filter(child -> Files.isDirectory(child.resolve("application")))
                    .map(path -> path.getFileName().toString())
                    .sorted()
                    .toList();
        } catch (IOException e) {
            throw new UncheckedIOException("Failed to list sales subdomains under: " + salesRoot, e);
        }
    }

    private static String subdomainOf(Path salesRoot, Path source, List<String> subdomains) {
        Path relative = salesRoot.relativize(source);
        if (relative.getNameCount() == 0) {
            return null;
        }
        String candidate = relative.getName(0).toString();
        return subdomains.contains(candidate) ? candidate : null;
    }

    private static List<String> portViolations(Path portSource) {
        List<String> violations = new ArrayList<>();
        String content = read(portSource);
        String expectedPackage = expectedPackageOf(portSource);
        var packageMatcher = PACKAGE_DECLARATION.matcher(content);
        if (!packageMatcher.find()) {
            violations.add(portSource + ": declares no package");
        } else if (!expectedPackage.equals(packageMatcher.group(1))) {
            violations.add(portSource + ": package " + packageMatcher.group(1) + " does not match its location " + expectedPackage);
        }
        String expectedTypeName = portSource.getFileName().toString().replaceFirst("\\.java$", "");
        var interfaceMatcher = PUBLIC_INTERFACE_DECLARATION.matcher(withoutComments(content));
        boolean declaresPublicPort = false;
        while (interfaceMatcher.find()) {
            if (expectedTypeName.equals(interfaceMatcher.group(1))) {
                declaresPublicPort = true;
                break;
            }
        }
        if (!declaresPublicPort) {
            violations.add(portSource + ": declares no public interface named " + expectedTypeName);
            return violations;
        }
        if (!expectedTypeName.startsWith(GATEWAY_PREFIX) || !expectedTypeName.endsWith(GATEWAY_SUFFIX)) {
            violations.add(portSource + ": " + expectedTypeName + " does not follow the "
                    + GATEWAY_PREFIX + "*" + GATEWAY_SUFFIX + " port naming convention");
        }
        return violations;
    }

    private static String expectedPackageOf(Path portSource) {
        Path relativeDirectory = MODULE_SOURCE_ROOT.relativize(portSource).getParent();
        StringBuilder packageName = new StringBuilder();
        for (Path segment : relativeDirectory) {
            if (packageName.length() > 0) {
                packageName.append('.');
            }
            packageName.append(segment.toString());
        }
        return packageName.toString();
    }

    private static String withoutComments(String content) {
        StringBuilder result = new StringBuilder(content.length());
        int index = 0;
        int length = content.length();
        while (index < length) {
            char current = content.charAt(index);
            char next = index + 1 < length ? content.charAt(index + 1) : 0;
            if (current == '/' && next == '/') {
                while (index < length && content.charAt(index) != '\n') {
                    index++;
                }
                continue;
            }
            if (current == '/' && next == '*') {
                index += 2;
                while (index + 1 < length && !(content.charAt(index) == '*' && content.charAt(index + 1) == '/')) {
                    index++;
                }
                index = Math.min(index + 2, length);
                result.append(' ');
                continue;
            }
            if (current == '"' || current == '\'') {
                char quote = current;
                index++;
                while (index < length) {
                    char literalChar = content.charAt(index);
                    if (literalChar == '\\') {
                        index += 2;
                        continue;
                    }
                    index++;
                    if (literalChar == quote) {
                        break;
                    }
                }
                result.append(' ');
                continue;
            }
            result.append(current);
            index++;
        }
        return result.toString();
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
