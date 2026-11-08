package com.digalco.erp.testsupport.mssql;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Arrays;
import java.util.List;

public final class MssqlSeedScripts {

    private static final String WINGEST_FAMILY_SCRIPT = "seed/wingest-familia.sql";

    private static final String WINGEST_ARTICLE_SCRIPT = "seed/wingest-articulo.sql";

    private static final String WINGEST_PROVIDER_SCRIPT = "seed/wingest-proveedo.sql";

    private MssqlSeedScripts() {
    }

    public static void seedWingestFamilies() {
        executeScript(WINGEST_FAMILY_SCRIPT);
    }

    public static void seedWingestArticles() {
        executeScript(WINGEST_ARTICLE_SCRIPT);
    }

    public static void seedWingestProvider() {
        executeScript(WINGEST_PROVIDER_SCRIPT);
    }

    private static void executeScript(String resourcePath) {
        MssqlTestContainer container = MssqlTestContainer.getInstance();
        List<String> statements = splitStatements(readScript(resourcePath));
        try (Connection connection = DriverManager.getConnection(
                container.jdbcUrl(), container.username(), container.password())) {
            connection.setAutoCommit(true);
            try (Statement statement = connection.createStatement()) {
                for (String sql : statements) {
                    statement.execute(sql);
                }
            }
        } catch (SQLException ex) {
            throw new IllegalStateException("Could not execute the seed script " + resourcePath, ex);
        }
    }

    private static String readScript(String resourcePath) {
        try (InputStream stream = MssqlSeedScripts.class.getClassLoader().getResourceAsStream(resourcePath)) {
            if (stream == null) {
                throw new IllegalStateException("Seed script not found on the classpath: " + resourcePath);
            }
            return new String(stream.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException ex) {
            throw new IllegalStateException("Could not read the seed script " + resourcePath, ex);
        }
    }

    // The scripts are hand-written for this module only, so a minimal
    // splitter (strip '--' comments, split on ';') is enough; spring-jdbc is
    // not a dependency of test-support.
    private static List<String> splitStatements(String script) {
        String withoutComments = script.lines()
                .filter(line -> !line.stripLeading().startsWith("--"))
                .reduce(new StringBuilder(), (acc, line) -> acc.append(line).append('\n'), StringBuilder::append)
                .toString();
        return Arrays.stream(withoutComments.split(";"))
                .map(String::strip)
                .filter(sql -> !sql.isEmpty())
                .toList();
    }
}
