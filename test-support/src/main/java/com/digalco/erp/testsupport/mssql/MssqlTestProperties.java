package com.digalco.erp.testsupport.mssql;

import org.springframework.test.context.DynamicPropertyRegistry;

public final class MssqlTestProperties {

    private MssqlTestProperties() {
    }

    public static void register(DynamicPropertyRegistry registry) {
        MssqlTestContainer container = MssqlTestContainer.getInstance();
        registry.add("spring.datasource.url", container::jdbcUrl);
        registry.add("spring.datasource.username", container::username);
        registry.add("spring.datasource.password", container::password);
        registry.add("spring.datasource.driver-class-name", container::driverClassName);
    }
}
