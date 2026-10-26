package com.digalco.erp.testsupport.architecture;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Stream;

public final class LayerDependencyScanner {

    private static final Pattern INFRASTRUCTURE_IMPORT =
            Pattern.compile("^import\\s+(static\\s+)?com\\.digalco\\.erp\\.[A-Za-z0-9_]+\\.infrastructure(\\.[A-Za-z0-9_.]+)?\\s*;");

    private static final String APPLICATION_SEGMENT = "application";

    private LayerDependencyScanner() {
    }

    public static List<String> applicationImportsOfInfrastructure(Path sourceRoot) {
        if (sourceRoot == null || !Files.isDirectory(sourceRoot)) {
            throw new IllegalStateException(
                    "Source root is not an existing directory: " + (sourceRoot == null ? "null" : sourceRoot.toAbsolutePath()));
        }
        Path root = sourceRoot.toAbsolutePath().normalize();
        List<String> violations = new ArrayList<>();
        for (Path javaFile : javaFilesUnder(root)) {
            if (!isInApplicationLayer(root, javaFile)) {
                continue;
            }
            collectViolations(root, javaFile, violations);
        }
        violations.sort(Comparator.comparing((String entry) -> pathPart(entry)).thenComparingInt(LayerDependencyScanner::linePart));
        return List.copyOf(violations);
    }

    private static List<Path> javaFilesUnder(Path root) {
        try (Stream<Path> stream = Files.walk(root)) {
            return stream.filter(path -> path.getFileName().toString().endsWith(".java")).toList();
        } catch (IOException e) {
            throw new UncheckedIOException("Failed to scan source root: " + root, e);
        }
    }

    private static boolean isInApplicationLayer(Path root, Path file) {
        for (Path segment : root.relativize(file)) {
            if (APPLICATION_SEGMENT.equals(segment.toString())) {
                return true;
            }
        }
        return false;
    }

    private static void collectViolations(Path root, Path javaFile, List<String> violations) {
        List<String> lines;
        try {
            lines = Files.readAllLines(javaFile, StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException("Failed to read source file: " + javaFile, e);
        }
        String relativePath = root.relativize(javaFile).toString().replace('\\', '/');
        for (int i = 0; i < lines.size(); i++) {
            String line = lines.get(i).trim();
            if (INFRASTRUCTURE_IMPORT.matcher(line).matches()) {
                violations.add(relativePath + ":" + (i + 1) + ": " + line);
            }
        }
    }

    private static String pathPart(String entry) {
        return entry.substring(0, entry.indexOf(':'));
    }

    private static int linePart(String entry) {
        int firstColon = entry.indexOf(':');
        int secondColon = entry.indexOf(':', firstColon + 1);
        return Integer.parseInt(entry.substring(firstColon + 1, secondColon));
    }
}
