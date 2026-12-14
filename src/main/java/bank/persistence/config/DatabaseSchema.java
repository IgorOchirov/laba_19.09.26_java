package bank.persistence.config;

import bank.persistence.PersistenceException;

import javax.sql.DataSource;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;

/**
 * Применяет {@code db/schema.sql} из classpath. Скрипт идемпотентен
 * ({@code CREATE TABLE IF NOT EXISTS}), поэтому команду можно вызывать повторно.
 */
public final class DatabaseSchema {

    public static final String SCHEMA_RESOURCE = "db/schema.sql";

    private DatabaseSchema() {
    }

    public static void initialize(DataSource dataSource) {
        if (dataSource == null) {
            throw new IllegalArgumentException("Data source must not be null");
        }
        String sql = readSchema();
        try (Connection connection = dataSource.getConnection();
             Statement statement = connection.createStatement()) {
            statement.execute(sql);
        } catch (SQLException failure) {
            throw new PersistenceException(
                    "Failed to apply " + SCHEMA_RESOURCE + ": " + failure.getMessage(),
                    failure);
        }
    }

    /**
     * Очищает учебные таблицы. Используется тестами и командой {@code reset}
     * демонстрационного приложения; для боевой БД не предназначено.
     */
    public static void reset(DataSource dataSource) {
        if (dataSource == null) {
            throw new IllegalArgumentException("Data source must not be null");
        }
        String sql = "TRUNCATE TABLE transfer_attempts, transactions, accounts "
                + "RESTART IDENTITY CASCADE";
        try (Connection connection = dataSource.getConnection();
             Statement statement = connection.createStatement()) {
            statement.execute(sql);
        } catch (SQLException failure) {
            throw new PersistenceException(
                    "Failed to reset tables: " + failure.getMessage(), failure);
        }
    }

    public static String readSchema() {
        try (InputStream stream = DatabaseSchema.class
                .getClassLoader()
                .getResourceAsStream(SCHEMA_RESOURCE)) {
            if (stream == null) {
                throw new PersistenceException(
                        "Classpath resource not found: " + SCHEMA_RESOURCE);
            }
            return new String(stream.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException failure) {
            throw new PersistenceException(
                    "Failed to read " + SCHEMA_RESOURCE + ": " + failure.getMessage(),
                    failure);
        }
    }
}
