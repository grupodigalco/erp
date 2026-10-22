package com.digalco.erp.testsupport.mssql;

import java.sql.SQLException;

public interface MssqlAdminGateway {

    boolean databaseExists(String databaseName) throws SQLException;

    void execute(String sql) throws SQLException;
}
