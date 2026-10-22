package com.digalco.erp.testsupport.mssql;

import org.junit.jupiter.api.Test;

import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class MssqlDatabaseProvisionerTest {

    @Test
    void reset_creates_the_database_when_it_does_not_exist() throws SQLException {
        RecordingAdminGateway admin = new RecordingAdminGateway(false);

        MssqlDatabaseProvisioner.reset(admin, "erp_bridge_it_shared");

        assertThat(admin.executedSql).containsExactly("CREATE DATABASE [erp_bridge_it_shared]");
    }

    @Test
    void reset_drops_the_existing_database_before_creating_it() throws SQLException {
        RecordingAdminGateway admin = new RecordingAdminGateway(true);

        MssqlDatabaseProvisioner.reset(admin, "erp_bridge_it_shared");

        assertThat(admin.executedSql).containsExactly(
                "ALTER DATABASE [erp_bridge_it_shared] SET SINGLE_USER WITH ROLLBACK IMMEDIATE",
                "DROP DATABASE [erp_bridge_it_shared]",
                "CREATE DATABASE [erp_bridge_it_shared]");
    }

    @Test
    void reset_propagates_the_failure_when_the_admin_gateway_fails() {
        RecordingAdminGateway admin = new RecordingAdminGateway(false);
        admin.failure = new SQLException("admin gateway down");

        assertThatThrownBy(() -> MssqlDatabaseProvisioner.reset(admin, "erp_bridge_it_shared"))
                .isInstanceOf(SQLException.class)
                .hasMessage("admin gateway down");
    }

    private static final class RecordingAdminGateway implements MssqlAdminGateway {

        private final boolean exists;
        private final List<String> executedSql = new ArrayList<>();
        private SQLException failure;

        private RecordingAdminGateway(boolean exists) {
            this.exists = exists;
        }

        @Override
        public boolean databaseExists(String databaseName) throws SQLException {
            return exists;
        }

        @Override
        public void execute(String sql) throws SQLException {
            if (failure != null) {
                throw failure;
            }
            executedSql.add(sql);
        }
    }
}
