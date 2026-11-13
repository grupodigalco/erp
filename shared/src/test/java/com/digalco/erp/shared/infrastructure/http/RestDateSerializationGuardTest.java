package com.digalco.erp.shared.infrastructure.http;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.jackson.autoconfigure.JacksonAutoConfiguration;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import tools.jackson.databind.json.JsonMapper;

@DisplayName("The REST date contract")
class RestDateSerializationGuardTest {

    private static final List<String> MODULES = List.of(
            "shared", "customer", "provider", "catalog", "sales", "purchase");

    // Assembled at runtime so that this guard file itself carries no occurrence of the
    // forbidden annotation name: a repository-wide grep for it must come back empty.
    private static final Pattern DATE_FORMAT_ANNOTATION = Pattern.compile("@Json" + "Format");

    private static final Pattern BLOCK_COMMENT = Pattern.compile("/\\*.*?\\*/", Pattern.DOTALL);

    private static final Pattern LINE_COMMENT = Pattern.compile("//[^\\n]*");

    private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(JacksonAutoConfiguration.class))
            .withUserConfiguration(RestDateSerializationConfiguration.class);

    @Test
    @DisplayName("no production source carries a per-field date format annotation")
    void no_production_source_carries_a_per_field_date_format() {
        List<String> violations = new ArrayList<>();

        Path repoRoot = repoRoot();
        for (String module : MODULES) {
            Path sourceRoot = moduleSourceRoot(module);
            for (Path javaFile : javaFilesUnder(sourceRoot)) {
                String relativePath = repoRoot.relativize(javaFile).toString().replace('\\', '/');
                List<String> lines = readLines(javaFile);
                for (int i = 0; i < lines.size(); i++) {
                    if (DATE_FORMAT_ANNOTATION.matcher(codeOnly(lines.get(i))).find()) {
                        violations.add(relativePath + ":" + (i + 1) + ": " + lines.get(i).trim());
                    }
                }
            }
        }

        assertThat(violations)
                .as("the REST date format lives in one global policy, never in a DTO field")
                .isEmpty();
    }

    @Test
    @DisplayName("the configured mapper serializes a LocalDate as dd-MM-yyyy")
    void the_configured_mapper_serializes_a_local_date_as_the_spanish_format() {
        contextRunner.run(context -> {
            JsonMapper mapper = context.getBean(JsonMapper.class);
            assertThat(mapper.writeValueAsString(LocalDate.of(2024, 12, 31)))
                    .isEqualTo("\"31-12-2024\"");
        });
    }

    @Test
    @DisplayName("the configured mapper serializes a LocalDateTime as dd-MM-yyyy HH:mm:ss")
    void the_configured_mapper_serializes_a_local_date_time_as_the_spanish_format() {
        contextRunner.run(context -> {
            JsonMapper mapper = context.getBean(JsonMapper.class);
            assertThat(mapper.writeValueAsString(LocalDateTime.of(2024, 12, 31, 15, 30, 0)))
                    .isEqualTo("\"31-12-2024 15:30:00\"");
        });
    }

    @Test
    @DisplayName("the configured mapper truncates the sub-second part of a LocalDateTime")
    void the_configured_mapper_truncates_the_sub_second_part() {
        contextRunner.run(context -> {
            JsonMapper mapper = context.getBean(JsonMapper.class);
            assertThat(mapper.writeValueAsString(LocalDateTime.of(2024, 12, 31, 15, 30, 0, 500_000_000)))
                    .isEqualTo("\"31-12-2024 15:30:00\"");
        });
    }

    @Test
    @DisplayName("the configured mapper reads the Spanish date formats")
    void the_configured_mapper_reads_the_spanish_date_formats() {
        contextRunner.run(context -> {
            JsonMapper mapper = context.getBean(JsonMapper.class);
            assertThat(mapper.readValue("\"31-12-2024\"", LocalDate.class))
                    .isEqualTo(LocalDate.of(2024, 12, 31));
            assertThat(mapper.readValue("\"31-12-2024 15:30:00\"", LocalDateTime.class))
                    .isEqualTo(LocalDateTime.of(2024, 12, 31, 15, 30, 0));
        });
    }

    @Test
    @DisplayName("the configured mapper rejects the ISO date formats")
    void the_configured_mapper_rejects_the_iso_date_formats() {
        contextRunner.run(context -> {
            JsonMapper mapper = context.getBean(JsonMapper.class);
            assertThat(readingFails(mapper, "2024-12-31", LocalDate.class)).isTrue();
            assertThat(readingFails(mapper, "2024-12-31T15:30:00", LocalDateTime.class)).isTrue();
            assertThat(readingFails(mapper, "2024-12-31 15:30:00", LocalDateTime.class)).isTrue();
        });
    }

    private static boolean readingFails(JsonMapper mapper, String text, Class<?> type) {
        try {
            mapper.readValue("\"" + text + "\"", type);
            return false;
        } catch (RuntimeException e) {
            return true;
        }
    }

    private static Path moduleSourceRoot(String module) {
        Path sourceRoot = repoRoot().resolve(module).resolve("src/main/java");
        if (!Files.isDirectory(sourceRoot)) {
            throw new IllegalStateException("Module source root is not a directory: " + sourceRoot);
        }
        return sourceRoot;
    }

    // The reactor root is the ancestor directory that holds every module of the build.
    private static Path repoRoot() {
        Path candidate = Path.of("").toAbsolutePath();
        while (candidate != null) {
            Path current = candidate;
            if (MODULES.stream().allMatch(module -> Files.isDirectory(current.resolve(module)))) {
                return current;
            }
            candidate = candidate.getParent();
        }
        throw new IllegalStateException("Reactor root not found from " + Path.of("").toAbsolutePath());
    }

    private static List<Path> javaFilesUnder(Path root) {
        try (Stream<Path> stream = Files.walk(root)) {
            return stream.filter(path -> path.getFileName().toString().endsWith(".java")).toList();
        } catch (IOException e) {
            throw new UncheckedIOException("Failed to scan source root: " + root, e);
        }
    }

    private static List<String> readLines(Path javaFile) {
        try {
            return Files.readAllLines(javaFile, StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException("Failed to read source file: " + javaFile, e);
        }
    }

    // A package or annotation name mentioned in a comment is not a reference to it.
    private static String codeOnly(String line) {
        String withoutBlockComments = BLOCK_COMMENT.matcher(line).replaceAll(" ");
        return LINE_COMMENT.matcher(withoutBlockComments).replaceAll(" ");
    }
}
