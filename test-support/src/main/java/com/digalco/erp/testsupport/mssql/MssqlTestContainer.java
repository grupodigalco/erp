package com.digalco.erp.testsupport.mssql;

import org.testcontainers.containers.MSSQLServerContainer;
import org.testcontainers.utility.DockerImageName;
import org.testcontainers.utility.TestcontainersConfiguration;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Duration;

// Holder of the single MSSQL instance used by the integration test suite.
// Started lazily, once per test JVM, and shared by every IT extending AbstractMssqlIT.
// An external instance (ERP_TEST_MSSQL_URL) takes precedence over a local container.
public final class MssqlTestContainer {

    public static final String DEFAULT_DATABASE = "erp_bridge_it";
    public static final String DRIVER_CLASS_NAME = "com.microsoft.sqlserver.jdbc.SQLServerDriver";

    private static final String IMAGE = "mcr.microsoft.com/mssql/server:2022-latest";
    private static final String SA_USER = "sa";
    private static final String SA_PASSWORD = "Bridge!Test2026#Erp";
    private static final String EXTERNAL_URL_ENV = "ERP_TEST_MSSQL_URL";
    private static final String EXTERNAL_URL_PROPERTY = "erp.test.mssql.url";
    private static final String EXTERNAL_USERNAME_PROPERTY = "erp.test.mssql.username";
    private static final String EXTERNAL_PASSWORD_PROPERTY = "erp.test.mssql.password";

    private static volatile MssqlTestContainer instance;

    private final String jdbcUrl;
    private final String username;
    private final String password;

    private MssqlTestContainer(String jdbcUrl, String username, String password) {
        this.jdbcUrl = jdbcUrl;
        this.username = username;
        this.password = password;
    }

    public static MssqlTestContainer getInstance() {
        MssqlTestContainer local = instance;
        if (local == null) {
            synchronized (MssqlTestContainer.class) {
                local = instance;
                if (local == null) {
                    local = start();
                    instance = local;
                }
            }
        }
        return local;
    }

    public String jdbcUrl() {
        return jdbcUrl;
    }

    public String username() {
        return username;
    }

    public String password() {
        return password;
    }

    public String driverClassName() {
        return DRIVER_CLASS_NAME;
    }

    private static MssqlTestContainer start() {
        applyDockerApiVersionIfNeeded();

        String externalUrl = externalUrl();
        if (externalUrl != null) {
            return new MssqlTestContainer(
                    externalUrl,
                    externalValue(EXTERNAL_USERNAME_PROPERTY, "ERP_TEST_MSSQL_USERNAME", SA_USER),
                    externalValue(EXTERNAL_PASSWORD_PROPERTY, "ERP_TEST_MSSQL_PASSWORD", SA_PASSWORD));
        }

        MSSQLServerContainer<?> container = new MSSQLServerContainer<>(DockerImageName.parse(IMAGE))
                .acceptLicense()
                .withPassword(SA_PASSWORD)
                .withStartupTimeout(Duration.ofMinutes(5));

        if (TestcontainersConfiguration.getInstance().environmentSupportsReuse()) {
            container.withReuse(true);
        }

        container.start();

        String host = container.getHost();
        int port = container.getMappedPort(1433);
        createDatabaseIfAbsent(jdbcUrl(host, port, "master"), DEFAULT_DATABASE);

        return new MssqlTestContainer(jdbcUrl(host, port, DEFAULT_DATABASE), SA_USER, SA_PASSWORD);
    }

    private static void applyDockerApiVersionIfNeeded() {
        // The docker-java client bundled with Testcontainers 1.20.4 negotiates API 1.32,
        // which Docker Engine 29+ rejects ("client version 1.32 is too old"). 1.40 is the
        // lowest version accepted by those daemons and still supported by the older ones.
        if (System.getProperty("api.version") == null && System.getenv("DOCKER_API_VERSION") == null) {
            System.setProperty("api.version", "1.40");
        }
    }

    private static String externalUrl() {
        String fromProperty = System.getProperty(EXTERNAL_URL_PROPERTY);
        if (fromProperty != null && !fromProperty.isBlank()) {
            return fromProperty.trim();
        }
        String fromEnv = System.getenv(EXTERNAL_URL_ENV);
        if (fromEnv != null && !fromEnv.isBlank()) {
            return fromEnv.trim();
        }
        return null;
    }

    private static String externalValue(String propertyName, String envName, String fallback) {
        String fromProperty = System.getProperty(propertyName);
        if (fromProperty != null && !fromProperty.isBlank()) {
            return fromProperty.trim();
        }
        String fromEnv = System.getenv(envName);
        if (fromEnv != null && !fromEnv.isBlank()) {
            return fromEnv.trim();
        }
        return fallback;
    }

    private static String jdbcUrl(String host, int port, String database) {
        return "jdbc:sqlserver://" + host + ":" + port
                + ";databaseName=" + database
                + ";encrypt=false;trustServerCertificate=true";
    }

    private static void createDatabaseIfAbsent(String masterJdbcUrl, String database) {
        try (Connection connection = DriverManager.getConnection(masterJdbcUrl, SA_USER, SA_PASSWORD);
             Statement statement = connection.createStatement()) {

            try (ResultSet resultSet = statement.executeQuery(
                    "SELECT name FROM sys.databases WHERE name = '" + database + "'")) {
                if (resultSet.next()) {
                    return;
                }
            }

            // CREATE DATABASE cannot run inside a transaction, hence the plain statement.
            statement.execute("CREATE DATABASE [" + database + "]");
        } catch (SQLException ex) {
            throw new IllegalStateException("Could not create the dedicated database " + database, ex);
        }
    }
}
