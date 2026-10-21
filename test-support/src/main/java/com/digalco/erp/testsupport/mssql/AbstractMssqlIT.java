package com.digalco.erp.testsupport.mssql;

import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

public abstract class AbstractMssqlIT {

    @DynamicPropertySource
    static void mssqlDynamicProperties(DynamicPropertyRegistry registry) {
        MssqlTestProperties.register(registry);
    }
}
