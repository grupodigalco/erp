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

    private static final Pattern INFRASTRUCTURE_REFERENCE =
            Pattern.compile("(?<![\\w.])com\\.digalco\\.erp\\.(?:[A-Za-z0-9_]+\\.)+infrastructure\\b");

    private static final String APPLICATION_SEGMENT = "application";

    private LayerDependencyScanner() {
    }

    public static List<String> applicationReferencesToInfrastructure(Path sourceRoot) {
        if (sourceRoot == null || !Files.isDirectory(sourceRoot)) {
            throw new IllegalStateException(
                    "Source root is not an existing directory: " + (sourceRoot == null ? "null" : sourceRoot.toAbsolutePath()));
        }
        Path root = sourceRoot.toAbsolutePath().normalize();
        List<String> violations = new ArrayList<>();
        int applicationFiles = 0;
        for (Path javaFile : javaFilesUnder(root)) {
            if (!isInApplicationLayer(root, javaFile)) {
                continue;
            }
            applicationFiles++;
            collectViolations(root, javaFile, violations);
        }
        if (applicationFiles == 0) {
            throw new IllegalStateException("No application-layer source file found under source root: " + root);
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
        List<String> strippedLines = strippedLines(lines);
        for (int i = 0; i < lines.size(); i++) {
            if (INFRASTRUCTURE_REFERENCE.matcher(strippedLines.get(i)).find()) {
                violations.add(relativePath + ":" + (i + 1) + ": " + lines.get(i).trim());
            }
        }
    }

    private static List<String> strippedLines(List<String> lines) {
        String[] parts = stripComments(String.join("\n", lines)).split("\n", -1);
        List<String> result = new ArrayList<>(parts.length);
        for (String part : parts) {
            result.add(part);
        }
        return result;
    }

    private static String stripComments(String content) {
        StringBuilder result = new StringBuilder(content.length());
        int index = 0;
        int length = content.length();
        while (index < length) {
            char current = content.charAt(index);
            if (current == '/' && index + 1 < length && content.charAt(index + 1) == '/') {
                index = appendBlanks(result, content, index, length);
            } else if (current == '/' && index + 1 < length && content.charAt(index + 1) == '*') {
                index = appendBlockComment(result, content, index, length);
            } else if (current == '"') {
                index = appendQuoted(result, content, index, length, '"', true);
            } else if (current == '\'') {
                index = appendQuoted(result, content, index, length, '\'', false);
            } else {
                result.append(current);
                index++;
            }
        }
        return result.toString();
    }

    private static int appendBlanks(StringBuilder result, String content, int index, int length) {
        while (index < length && content.charAt(index) != '\n') {
            result.append(' ');
            index++;
        }
        return index;
    }

    private static int appendBlockComment(StringBuilder result, String content, int index, int length) {
        result.append("  ");
        index += 2;
        while (index < length) {
            if (content.charAt(index) == '*' && index + 1 < length && content.charAt(index + 1) == '/') {
                result.append("  ");
                return index + 2;
            }
            result.append(content.charAt(index) == '\n' ? '\n' : ' ');
            index++;
        }
        return index;
    }

    private static int appendQuoted(StringBuilder result, String content, int index, int length, char quote, boolean textBlockAllowed) {
        if (textBlockAllowed && content.startsWith("\"\"\"", index)) {
            result.append("\"\"\"");
            index += 3;
            while (index < length) {
                if (content.charAt(index) == '\\' && index + 1 < length) {
                    result.append(content.charAt(index + 1));
                    index += 2;
                    continue;
                }
                if (content.startsWith("\"\"\"", index)) {
                    result.append("\"\"\"");
                    return index + 3;
                }
                result.append(content.charAt(index));
                index++;
            }
            return index;
        }
        result.append(quote);
        index++;
        while (index < length) {
            char current = content.charAt(index);
            result.append(current);
            index++;
            if (current == '\\' && index < length) {
                result.append(content.charAt(index));
                index++;
                continue;
            }
            if (current == quote) {
                break;
            }
        }
        return index;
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
