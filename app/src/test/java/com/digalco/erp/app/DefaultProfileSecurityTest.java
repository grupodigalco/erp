package com.digalco.erp.app;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.config.YamlPropertiesFactoryBean;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.core.io.support.ResourcePatternResolver;

import java.io.IOException;
import java.util.Properties;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Configuration-security contract of the executable.
 *
 * The invariants, all read straight from the YAML on the classpath:
 *
 * 1. The base configuration activates no profile. A default profile would make
 *    {@code java -jar app.jar} connect to a development database nobody chose.
 * 2. Hibernate never mutates a schema: {@code update}, {@code create} and
 *    {@code drop} are forbidden in every configuration.
 * 3. A configuration pointing to a persistent database may only ask Hibernate to
 *    {@code validate} (check the mapping, change nothing) or to do nothing at
 *    all. The external ERP schema is loaded by {@code db-init} and is immutable
 *    from the bridge's point of view.
 * 4. Creating and dropping tables is only allowed against an ephemeral in-memory
 *    H2, where the schema lives and dies with the JVM.
 */
class DefaultProfileSecurityTest {

    private static final String BASE_CONFIGURATION = "application.yml";

    private static final String PROFILES_ACTIVE = "spring.profiles.active";

    private static final String PROFILES_DEFAULT = "spring.profiles.default";

    private static final String PROFILES_INCLUDE = "spring.profiles.include";

    private static final String DDL_AUTO = "spring.jpa.hibernate.ddl-auto";

    private static final String LEGACY_DDL_AUTO = "spring.jpa.properties.hibernate.hbm2ddl.auto";

    private static final String DATASOURCE_URL = "spring.datasource.url";

    private static final String EPHEMERAL_H2_PREFIX = "jdbc:h2:";

    private static final Set<String> SCHEMA_MUTATING_VALUES = Set.of("update", "create", "drop");

    private static final Set<String> READ_ONLY_VALUES = Set.of("validate", "none");

    @Test
    void base_configuration_activates_no_profile_by_default() {
        Properties base = propertiesOf(BASE_CONFIGURATION);

        assertThat(base.getProperty(PROFILES_ACTIVE))
                .as("%s must not activate a profile by default: an implicit profile connects to a database nobody chose",
                        BASE_CONFIGURATION)
                .isNull();
        assertThat(base.getProperty(PROFILES_DEFAULT))
                .as("%s must not declare a default profile", BASE_CONFIGURATION)
                .isNull();
        assertThat(base.getProperty(PROFILES_INCLUDE))
                .as("%s must not include profiles by default", BASE_CONFIGURATION)
                .isNull();
    }

    @Test
    void no_configuration_lets_hibernate_mutate_a_real_schema() {
        for (Resource resource : configurationResources()) {
            String fileName = resource.getFilename();
            Properties properties = propertiesOf(resource);
            String ddlAuto = ddlAutoOf(properties);

            if (ddlAuto == null) {
                continue;
            }

            assertThat(SCHEMA_MUTATING_VALUES)
                    .as("%s must not configure a schema-mutating ddl-auto (%s): the external ERP schema is immutable",
                            fileName, ddlAuto)
                    .doesNotContain(ddlAuto);
        }
    }

    @Test
    void a_configuration_pointing_to_a_real_database_only_validates_the_schema() {
        for (Resource resource : configurationResources()) {
            String fileName = resource.getFilename();
            Properties properties = propertiesOf(resource);
            String datasourceUrl = properties.getProperty(DATASOURCE_URL);

            if (datasourceUrl == null || datasourceUrl.startsWith(EPHEMERAL_H2_PREFIX)) {
                continue;
            }

            String ddlAuto = ddlAutoOf(properties);
            if (ddlAuto == null) {
                continue;
            }

            assertThat(READ_ONLY_VALUES)
                    .as("%s points to a persistent database (%s): ddl-auto must be validate or none, never %s",
                            fileName, datasourceUrl, ddlAuto)
                    .contains(ddlAuto);
        }
    }

    @Test
    void only_an_ephemeral_database_is_allowed_to_create_and_drop_tables() {
        for (Resource resource : configurationResources()) {
            String fileName = resource.getFilename();
            Properties properties = propertiesOf(resource);
            String ddlAuto = ddlAutoOf(properties);

            if (!"create-drop".equals(ddlAuto)) {
                continue;
            }

            assertThat(properties.getProperty(DATASOURCE_URL))
                    .as("%s creates and drops tables, so it must use an ephemeral in-memory database",
                            fileName)
                    .startsWith(EPHEMERAL_H2_PREFIX);
        }
    }

    private static String ddlAutoOf(Properties properties) {
        String ddlAuto = properties.getProperty(DDL_AUTO);
        return ddlAuto != null ? ddlAuto : properties.getProperty(LEGACY_DDL_AUTO);
    }

    private static Resource[] configurationResources() {
        try {
            ResourcePatternResolver resolver = new PathMatchingResourcePatternResolver();
            Resource[] resources = resolver.getResources("classpath*:application*.yml");
            assertThat(resources)
                    .as("the executable must ship its configuration files")
                    .isNotEmpty();
            return resources;
        } catch (IOException exception) {
            throw new IllegalStateException("Could not scan the application configuration files", exception);
        }
    }

    private static Properties propertiesOf(String resourceName) {
        return propertiesOf(new ClassPathResource(resourceName));
    }

    private static Properties propertiesOf(Resource resource) {
        YamlPropertiesFactoryBean factory = new YamlPropertiesFactoryBean();
        factory.setResources(resource);
        factory.afterPropertiesSet();
        Properties properties = factory.getObject();
        return properties == null ? new Properties() : properties;
    }
}
