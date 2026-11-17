package com.digalco.erp.app;

import static org.assertj.core.api.Assertions.assertThat;

import com.digalco.erp.testsupport.architecture.LayerDependencyScanner;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("No REST controller of the bridge is conditioned by the ERP vendor selector")
class ControllerVendorNeutralityTest {

    private static final Pattern MODULES_BLOCK = Pattern.compile("<modules>(.*?)</modules>", Pattern.DOTALL);

    private static final Pattern MODULE_ENTRY = Pattern.compile("<module>(.*?)</module>", Pattern.DOTALL);

    private static final String MODULE_SOURCE_PATH = "src/main/java";

    @Test
    @DisplayName("no module declares a controller conditioned by the ERP vendor")
    void no_module_declares_a_controller_conditioned_by_the_erp_vendor() {
        Path reactorRoot = reactorRoot();
        List<Path> moduleSourceRoots = moduleSourceRoots(reactorRoot);

        assertThat(moduleSourceRoots)
                .as("the sweep must reach the source of every module declared in the reactor")
                .isNotEmpty();

        List<String> violations = new ArrayList<>();
        for (Path moduleSourceRoot : moduleSourceRoots) {
            violations.addAll(LayerDependencyScanner.controllerVendorConditioning(moduleSourceRoot));
        }

        assertThat(violations)
                .as("the HTTP layer must not know any vendor: the selector chooses the adapter, not the endpoint "
                        + "(ADR-064). A controller conditioned by erp.adapter disappears from the OpenAPI contract "
                        + "the moment the vendor changes.")
                .isEmpty();
    }

    // The reactor root is the directory of the aggregator pom, found by walking up from
    // the working directory of the test run. Only the aggregator declares the modules,
    // so the walk stops there and not on the pom of a module that inherits from it.
    private static Path reactorRoot() {
        Path current = Path.of("").toAbsolutePath().normalize();
        while (current != null) {
            Path pom = current.resolve("pom.xml");
            if (Files.isRegularFile(pom) && declaresTheModules(pom)) {
                return current;
            }
            current = current.getParent();
        }
        throw new IllegalStateException("The reactor root was not found from the working directory: "
                + Path.of("").toAbsolutePath());
    }

    private static boolean declaresTheModules(Path pom) {
        return MODULES_BLOCK.matcher(read(pom)).find();
    }

    // The source root of every module declared in the aggregator pom.
    private static List<Path> moduleSourceRoots(Path reactorRoot) {
        Matcher modulesBlock = MODULES_BLOCK.matcher(read(reactorRoot.resolve("pom.xml")));
        if (!modulesBlock.find()) {
            throw new IllegalStateException("The reactor pom declares no modules: " + reactorRoot.resolve("pom.xml"));
        }
        List<Path> moduleSourceRoots = new ArrayList<>();
        Matcher moduleEntry = MODULE_ENTRY.matcher(modulesBlock.group(1));
        while (moduleEntry.find()) {
            Path moduleSourceRoot = reactorRoot.resolve(moduleEntry.group(1).trim()).resolve(MODULE_SOURCE_PATH);
            if (Files.isDirectory(moduleSourceRoot)) {
                moduleSourceRoots.add(moduleSourceRoot);
            }
        }
        return List.copyOf(moduleSourceRoots);
    }

    private static String read(Path file) {
        try {
            return Files.readString(file, StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException("Failed to read: " + file, e);
        }
    }
}
