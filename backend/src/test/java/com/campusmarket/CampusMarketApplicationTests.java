package com.campusmarket;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.SQLException;
import javax.sql.DataSource;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

@SpringBootTest
@ActiveProfiles("test")
class CampusMarketApplicationTests {

    @Test
    void connectsToExpectedDatabase(@Autowired DataSource dataSource) throws SQLException {
        try (Connection connection = dataSource.getConnection()) {
            DatabaseMetaData database = connection.getMetaData();
            String expected = System.getProperty("expected.database", "H2");
            System.out.println("Test database: " + database.getDatabaseProductName() + " " + database.getDatabaseProductVersion());
            assertEquals(expected, database.getDatabaseProductName());
            if ("MySQL".equals(expected)) {
                assertEquals(8, database.getDatabaseMajorVersion());
                assertEquals(4, database.getDatabaseMinorVersion());
            }
        }
    }
}
