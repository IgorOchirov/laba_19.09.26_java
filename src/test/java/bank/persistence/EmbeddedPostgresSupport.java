package bank.persistence;

import bank.persistence.config.DatabaseConfig;
import bank.persistence.config.DatabaseSchema;
import io.zonky.test.db.postgres.embedded.EmbeddedPostgres;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;

/**
 * Один настоящий PostgreSQL-процесс на весь тестовый JVM.
 *
 * <p>Это не mock и не H2: интеграционные тесты выполняют SQL, проверяют
 * ограничения схемы, транзакции и блокировки на реальном PostgreSQL.
 * Бинарник PostgreSQL поднимается библиотекой embedded-postgres, поэтому Docker
 * для тестов не требуется.</p>
 */
public final class EmbeddedPostgresSupport {

    private static final String TEST_DATABASE = "bank_test";

    private static EmbeddedPostgres postgres;
    private static DataSource dataSource;
    private static DatabaseConfig config;

    private EmbeddedPostgresSupport() {
    }

    public static synchronized void start() {
        if (postgres != null) {
            return;
        }
        try {
            postgres = EmbeddedPostgres.builder().start();
            try (Connection connection = postgres.getPostgresDatabase().getConnection();
                 Statement statement = connection.createStatement()) {
                statement.execute("CREATE DATABASE " + TEST_DATABASE);
            }
            dataSource = postgres.getDatabase("postgres", TEST_DATABASE);
            config = new DatabaseConfig(
                    postgres.getJdbcUrl("postgres", TEST_DATABASE),
                    "postgres",
                    "");
            DatabaseSchema.initialize(dataSource);
            Runtime.getRuntime().addShutdownHook(new Thread(
                    EmbeddedPostgresSupport::stop,
                    "embedded-postgres-shutdown"));
        } catch (Exception failure) {
            throw new IllegalStateException(
                    "Failed to start embedded PostgreSQL for integration tests", failure);
        }
    }

    public static DataSource dataSource() {
        start();
        return dataSource;
    }

    public static DatabaseConfig config() {
        start();
        return config;
    }

    /**
     * Детерминированное начальное состояние перед каждым тестом.
     */
    public static void reset() {
        start();
        DatabaseSchema.reset(dataSource);
    }

    public static synchronized void stop() {
        if (postgres == null) {
            return;
        }
        try {
            postgres.close();
        } catch (Exception ignored) {
            // JVM уже завершается.
        } finally {
            postgres = null;
            dataSource = null;
            config = null;
        }
    }
}
