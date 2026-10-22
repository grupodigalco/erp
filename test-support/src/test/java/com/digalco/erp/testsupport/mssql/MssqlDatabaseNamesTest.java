package com.digalco.erp.testsupport.mssql;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class MssqlDatabaseNamesTest {

    @Test
    void explicit_name_wins_over_the_module_directory() {
        String resolved = MssqlDatabaseNames.resolve("shared_db", "/Users/dev/erp/customer");

        assertThat(resolved).isEqualTo("shared_db");
    }

    @Test
    void explicit_name_with_invalid_characters_is_sanitized() {
        String resolved = MssqlDatabaseNames.resolve("ERP Bridge IT!", "/Users/dev/erp/customer");

        assertThat(resolved).isEqualTo("erp_bridge_it");
    }

    @Test
    void blank_explicit_name_falls_back_to_the_module_directory() {
        String resolved = MssqlDatabaseNames.resolve("   ", "/Users/dev/erp/customer");

        assertThat(resolved).isEqualTo("erp_bridge_it_customer");
    }

    @Test
    void directory_without_a_usable_segment_falls_back_to_the_default() {
        String resolved = MssqlDatabaseNames.resolve(null, "/");

        assertThat(resolved).isEqualTo(MssqlDatabaseNames.DEFAULT_DATABASE);
    }

    @Test
    void module_directory_with_a_hyphen_is_sanitized_to_underscore() {
        String resolved = MssqlDatabaseNames.resolve(null, "/Users/dev/erp/test-support");

        assertThat(resolved).isEqualTo("erp_bridge_it_test_support");
    }
}
