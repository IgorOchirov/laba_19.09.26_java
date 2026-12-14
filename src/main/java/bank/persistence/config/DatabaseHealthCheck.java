package bank.persistence.config;

import bank.persistence.PersistenceException;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

/**
 * Диагностическая проверка доступности PostgreSQL.
 *
 * <p>Если БД недоступна, приложение обязано явно сообщить об ошибке
 * подключения, а не молча переключиться на пустой Map.</p>
 */
public final class DatabaseHealthCheck {

    private DatabaseHealthCheck() {
    }

    public static void requireAvailable(DataSource dataSource, String description) {
        if (dataSource == null) {
            throw new IllegalArgumentException("Data source must not be null");
        }
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement("SELECT 1");
             ResultSet resultSet = statement.executeQuery()) {
            if (!resultSet.next() || resultSet.getInt(1) != 1) {
                throw new PersistenceException(
                        "PostgreSQL did not return 1 for SELECT 1: " + description);
            }
        } catch (SQLException failure) {
            throw new PersistenceException(
                    "PostgreSQL is unavailable at " + description
                            + ". Start it with `docker compose up -d` and apply schema.sql. "
                            + "Details: " + failure.getMessage(),
                    failure);
        }
    }

    public static void requireAvailable(DataSource dataSource) {
        requireAvailable(dataSource, "configured PostgreSQL");
    }
}
