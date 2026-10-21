package com.digalco.erp.provider.infrastructure.erp.wingest;

import com.digalco.erp.testsupport.mssql.AbstractMssqlIT;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.persistence.autoconfigure.EntityScan;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.SQLException;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ActiveProfiles("test")
@EntityScan(basePackages = "com.digalco.erp.provider.infrastructure.erp.wingest.entity")
@Import(ProviderJpaTestConfiguration.class)
class MssqlRuntimeIT extends AbstractMssqlIT {

    @Autowired
    private DataSource dataSource;

    @Test
    @DisplayName("integration tests run against a real Microsoft SQL Server instance")
    void runsAgainstMicrosoftSqlServer() throws SQLException {
        try (Connection connection = dataSource.getConnection()) {
            assertThat(connection.getMetaData().getDatabaseProductName())
                    .isEqualTo("Microsoft SQL Server");
        }
    }
}
