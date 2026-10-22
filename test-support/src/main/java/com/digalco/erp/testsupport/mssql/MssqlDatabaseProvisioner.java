package com.digalco.erp.testsupport.mssql;

import java.sql.SQLException;

public final class MssqlDatabaseProvisioner {

    private MssqlDatabaseProvisioner() {
    }

    public static void reset(MssqlAdminGateway admin, String databaseName) throws SQLException {
        if (admin.databaseExists(databaseName)) {
            admin.execute("ALTER DATABASE [" + databaseName + "] SET SINGLE_USER WITH ROLLBACK IMMEDIATE");
            admin.execute("DROP DATABASE [" + databaseName + "]");
        }
        admin.execute("CREATE DATABASE [" + databaseName + "]");
    }
}
