package ru.otus.java.pro.orm.environment;

import org.junit.jupiter.api.Test;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import java.sql.DriverManager;
import java.sql.SQLException;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

@Testcontainers
class PostgreSqlConnectionIT {
    @Container
    private static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:18.7-alpine").withDatabaseName("orm_test").withUsername("orm_test").withPassword("orm_test");

    @Test
    void shouldConnectAndExecuteParameterizedQuery() throws SQLException {
        try (var connection = DriverManager.getConnection(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword());
             var statement = connection.prepareStatement("SELECT CAST(? AS VARCHAR) AS message, current_database() AS database_name")) {
            statement.setString(1, "Подключение к PostgreSQL работает");
            statement.setQueryTimeout(5);

            try (var result = statement.executeQuery()) {
                assertTrue(result.next());
                assertEquals("Подключение к PostgreSQL работает", result.getString("message"));
                assertEquals("orm_test", result.getString("database_name"));
                assertFalse(result.next());
            }
        }
    }
}