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

    private static final String DOMAIN_SEGMENT = "domain";

    // The framework families the domain layer must not reference at all: the domain kernel
    // is plain Java (ADR-002 §5).
    public static final List<String> DOMAIN_FRAMEWORK_PACKAGES = List.of(
            "org.springframework.",
            "jakarta.persistence.",
            "jakarta.validation.",
            "javax.validation.",
            "com.fasterxml.jackson.",
            "org.hibernate.",
            "lombok.");

    // The framework families the application layer must not reference. The vocabulary is
    // deliberately narrow: the application DTOs carry the Jakarta Bean Validation annotations.
    public static final List<String> APPLICATION_FRAMEWORK_PACKAGES = List.of(
            "org.springframework.",
            "jakarta.persistence.");

    // The construction of a BigDecimal from something that is not a String literal loses the
    // precision of the value before the scale is applied (ADR-054).
    private static final Pattern BIG_DECIMAL_CONSTRUCTION = Pattern.compile("new\\s+BigDecimal\\s*\\(");

    // A numeric literal in the argument of a BigDecimal construction.
    private static final Pattern NUMERIC_LITERAL = Pattern.compile("\\b\\d[\\d_]*(\\.[\\d_]*)?([eE][+-]?\\d+)?[dDfFlL]?\\b");

    // The types that carry a binary approximation of a decimal value.
    private static final Pattern PRECISION_LOSSING_TYPE = Pattern.compile("\\b(double|float|Double|Float)\\b");

    // The names that turn a declaration into a monetary or a quantity signature.
    private static final Pattern MONETARY_OR_QUANTITY_NAME = Pattern.compile(
            "(?i)\\b(amount|money|price|cost|total|subtotal|quantity|qty|taxable)\\w*");

    // The HTTP layer must not know any vendor (ADR-064). A controller declares no
    // conditional annotation of any kind, so the endpoint can never disappear from the
    // OpenAPI contract because of a configuration value.
    private static final Pattern CONTROLLER_CONDITION_ANNOTATION =
            Pattern.compile("@(Conditional[A-Za-z]*|Profile)\\b");

    // The single global ERP selector (ADR-018). The vendorization lives in the secondary
    // adapters, never in the controller.
    private static final String ERP_SELECTOR = "erp.adapter";

    // A controller that reaches into the ERP adapter infrastructure couples the HTTP
    // boundary to a vendor.
    private static final Pattern ERP_ADAPTER_INFRASTRUCTURE_REFERENCE =
            Pattern.compile("com\\.digalco\\.erp\\.(?:[A-Za-z0-9_]+\\.)+infrastructure\\.erp\\b");

    private static final String CONTROLLER_SEGMENT = "controller";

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

    // The framework references of the domain layer: the domain kernel is plain Java and
    // references no framework at all (ADR-002 §5).
    public static List<String> domainFrameworkReferences(Path sourceRoot) {
        return layerFrameworkReferences(sourceRoot, DOMAIN_SEGMENT, DOMAIN_FRAMEWORK_PACKAGES);
    }

    // The framework references of the application layer: the vocabulary is narrow because
    // the application DTOs carry the Jakarta Bean Validation annotations.
    public static List<String> applicationFrameworkReferences(Path sourceRoot) {
        return layerFrameworkReferences(sourceRoot, APPLICATION_SEGMENT, APPLICATION_FRAMEWORK_PACKAGES);
    }

    // The references to any of the forbidden packages inside the files of the given layer.
    // The layer is detected by path segment, so a nested domain package is found too.
    public static List<String> layerFrameworkReferences(Path sourceRoot, String layerSegment, List<String> forbiddenPackages) {
        if (sourceRoot == null || !Files.isDirectory(sourceRoot)) {
            throw new IllegalStateException(
                    "Source root is not an existing directory: " + (sourceRoot == null ? "null" : sourceRoot.toAbsolutePath()));
        }
        if (layerSegment == null || layerSegment.isBlank()) {
            throw new IllegalStateException("Layer segment is not defined");
        }
        if (forbiddenPackages == null || forbiddenPackages.isEmpty()) {
            throw new IllegalStateException("Forbidden package vocabulary is empty");
        }
        Path root = sourceRoot.toAbsolutePath().normalize();
        List<String> violations = new ArrayList<>();
        int layerFiles = 0;
        for (Path javaFile : javaFilesUnder(root)) {
            if (!isInLayer(root, javaFile, layerSegment)) {
                continue;
            }
            layerFiles++;
            collectFrameworkViolations(root, javaFile, forbiddenPackages, violations);
        }
        if (layerFiles == 0) {
            throw new IllegalStateException(
                    "No " + layerSegment + "-layer source file found under source root: " + root);
        }
        violations.sort(Comparator.comparing((String entry) -> pathPart(entry)).thenComparingInt(LayerDependencyScanner::linePart));
        return List.copyOf(violations);
    }

    // The vendor conditioning of the HTTP layer (ADR-064): a controller declares no
    // conditional annotation, mentions no ERP selector and depends on no ERP adapter.
    public static List<String> controllerVendorConditioning(Path sourceRoot) {
        if (sourceRoot == null || !Files.isDirectory(sourceRoot)) {
            throw new IllegalStateException(
                    "Source root is not an existing directory: " + (sourceRoot == null ? "null" : sourceRoot.toAbsolutePath()));
        }
        Path root = sourceRoot.toAbsolutePath().normalize();
        List<String> violations = new ArrayList<>();
        for (Path javaFile : javaFilesUnder(root)) {
            if (!isInLayer(root, javaFile, CONTROLLER_SEGMENT)) {
                continue;
            }
            collectControllerViolations(root, javaFile, violations);
        }
        violations.sort(Comparator.comparing((String entry) -> pathPart(entry)).thenComparingInt(LayerDependencyScanner::linePart));
        return List.copyOf(violations);
    }

    // The constructions that lose the precision of a decimal value before it is scaled (ADR-054):
    // a BigDecimal built from something that is not a String literal, and a monetary or a quantity
    // declared with a binary floating point type.
    public static List<String> precisionLosingConstructors(Path sourceRoot) {
        if (sourceRoot == null || !Files.isDirectory(sourceRoot)) {
            throw new IllegalStateException(
                    "Source root is not an existing directory: " + (sourceRoot == null ? "null" : sourceRoot.toAbsolutePath()));
        }
        Path root = sourceRoot.toAbsolutePath().normalize();
        List<Path> sourceFiles = javaFilesUnder(root);
        if (sourceFiles.isEmpty()) {
            throw new IllegalStateException("No source file found under source root: " + root);
        }
        List<String> violations = new ArrayList<>();
        for (Path javaFile : sourceFiles) {
            collectPrecisionViolations(root, javaFile, violations);
        }
        violations.sort(Comparator.comparing((String entry) -> pathPart(entry)).thenComparingInt(LayerDependencyScanner::linePart));
        return List.copyOf(violations);
    }

    private static void collectControllerViolations(Path root, Path javaFile, List<String> violations) {
        List<String> lines;
        try {
            lines = Files.readAllLines(javaFile, StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException("Failed to read source file: " + javaFile, e);
        }
        String relativePath = root.relativize(javaFile).toString().replace('\\', '/');
        List<String> strippedLines = strippedLines(lines);
        for (int i = 0; i < lines.size(); i++) {
            String stripped = strippedLines.get(i);
            List<String> reasons = new ArrayList<>();
            var condition = CONTROLLER_CONDITION_ANNOTATION.matcher(stripped);
            if (condition.find()) {
                reasons.add("declares the conditional annotation @" + condition.group(1));
            }
            if (stripped.contains(ERP_SELECTOR)) {
                reasons.add("references the ERP selector '" + ERP_SELECTOR + "'");
            }
            if (ERP_ADAPTER_INFRASTRUCTURE_REFERENCE.matcher(stripped).find()) {
                reasons.add("depends on the ERP adapter infrastructure package");
            }
            if (!reasons.isEmpty()) {
                violations.add(relativePath + ":" + (i + 1) + ": " + String.join("; ", reasons) + " -> " + lines.get(i).trim());
            }
        }
    }

    private static void collectPrecisionViolations(Path root, Path javaFile, List<String> violations) {
        List<String> lines;
        try {
            lines = Files.readAllLines(javaFile, StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException("Failed to read source file: " + javaFile, e);
        }
        String relativePath = root.relativize(javaFile).toString().replace('\\', '/');
        List<String> strippedLines = strippedLines(lines);
        for (int i = 0; i < lines.size(); i++) {
            String stripped = strippedLines.get(i);
            if (losesPrecisionInConstruction(stripped)) {
                violations.add(relativePath + ":" + (i + 1) + ": " + lines.get(i).trim());
            }
            if (losesPrecisionInSignature(stripped)) {
                violations.add(relativePath + ":" + (i + 1) + ": " + lines.get(i).trim());
            }
        }
    }

    private static boolean losesPrecisionInConstruction(String strippedLine) {
        var matcher = BIG_DECIMAL_CONSTRUCTION.matcher(strippedLine);
        while (matcher.find()) {
            String argument = argumentOf(strippedLine, matcher.end());
            if (argument.isEmpty()) {
                continue;
            }
            if (argument.startsWith("\"") || argument.startsWith("BigDecimal.valueOf(")) {
                continue;
            }
            if (NUMERIC_LITERAL.matcher(argument).find()) {
                return true;
            }
        }
        return false;
    }

    private static boolean losesPrecisionInSignature(String strippedLine) {
        return PRECISION_LOSSING_TYPE.matcher(strippedLine).find()
                && MONETARY_OR_QUANTITY_NAME.matcher(strippedLine).find();
    }

    // The argument of a construction, up to the parenthesis that closes it.
    private static String argumentOf(String strippedLine, int fromIndex) {
        int depth = 1;
        int index = fromIndex;
        while (index < strippedLine.length() && depth > 0) {
            char current = strippedLine.charAt(index);
            if (current == '(') {
                depth++;
            } else if (current == ')') {
                depth--;
                if (depth == 0) {
                    break;
                }
            }
            index++;
        }
        return strippedLine.substring(fromIndex, Math.min(index, strippedLine.length())).trim();
    }

    private static List<Path> javaFilesUnder(Path root) {
        try (Stream<Path> stream = Files.walk(root)) {
            return stream.filter(path -> path.getFileName().toString().endsWith(".java")).toList();
        } catch (IOException e) {
            throw new UncheckedIOException("Failed to scan source root: " + root, e);
        }
    }

    private static boolean isInApplicationLayer(Path root, Path file) {
        return isInLayer(root, file, APPLICATION_SEGMENT);
    }

    private static boolean isInLayer(Path root, Path file, String layerSegment) {
        for (Path segment : root.relativize(file)) {
            if (layerSegment.equals(segment.toString())) {
                return true;
            }
        }
        return false;
    }

    private static void collectFrameworkViolations(Path root, Path javaFile, List<String> forbiddenPackages, List<String> violations) {
        List<String> lines;
        try {
            lines = Files.readAllLines(javaFile, StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException("Failed to read source file: " + javaFile, e);
        }
        String relativePath = root.relativize(javaFile).toString().replace('\\', '/');
        List<String> codeLines = codeOnlyLines(lines);
        for (int i = 0; i < lines.size(); i++) {
            if (referencesForbiddenPackage(codeLines.get(i), forbiddenPackages)) {
                violations.add(relativePath + ":" + (i + 1) + ": " + lines.get(i).trim());
            }
        }
    }

    // The source lines with the comments and the string literals blanked: a package name
    // mentioned in a comment or in a literal is not a reference to that package.
    private static List<String> codeOnlyLines(List<String> lines) {
        String code = blankQuotedLiterals(stripComments(String.join("\n", lines)));
        String[] parts = code.split("\n", -1);
        List<String> result = new ArrayList<>(parts.length);
        for (String part : parts) {
            result.add(part);
        }
        return result;
    }

    private static boolean referencesForbiddenPackage(String codeLine, List<String> forbiddenPackages) {
        for (String forbiddenPackage : forbiddenPackages) {
            if (codeLine.contains(forbiddenPackage)) {
                return true;
            }
        }
        return false;
    }

    private static String blankQuotedLiterals(String content) {
        StringBuilder result = new StringBuilder(content.length());
        int index = 0;
        int length = content.length();
        while (index < length) {
            char current = content.charAt(index);
            if (current == '"') {
                if (content.startsWith("\"\"\"", index)) {
                    index = appendBlankedTextBlock(result, content, index, length);
                } else {
                    index = appendBlankedQuoted(result, content, index, length, '"');
                }
            } else if (current == '\'') {
                index = appendBlankedQuoted(result, content, index, length, '\'');
            } else {
                result.append(current);
                index++;
            }
        }
        return result.toString();
    }

    private static int appendBlankedQuoted(StringBuilder result, String content, int index, int length, char quote) {
        result.append(' ');
        index++;
        while (index < length) {
            char current = content.charAt(index);
            index++;
            if (current == '\\' && index < length) {
                result.append(' ');
                index++;
                continue;
            }
            result.append(' ');
            if (current == quote) {
                break;
            }
        }
        return index;
    }

    private static int appendBlankedTextBlock(StringBuilder result, String content, int index, int length) {
        result.append("   ");
        index += 3;
        while (index < length) {
            if (content.startsWith("\"\"\"", index)) {
                result.append("   ");
                return index + 3;
            }
            result.append(content.charAt(index) == '\n' ? '\n' : ' ');
            index++;
        }
        return index;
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
