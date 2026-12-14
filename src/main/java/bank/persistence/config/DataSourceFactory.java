package bank.persistence.config;

import org.postgresql.ds.PGSimpleDataSource;

import javax.sql.DataSource;

/**
 * Создаёт DataSource для PostgreSQL.
 *
 * <p>DataSource не является пулом соединений: каждый вызов
 * {@code getConnection()} открывает отдельное соединение. Один общий
 * {@code Connection} между потоками не используется — это важно для
 * конкурентных переводов и корректных транзакций.</p>
 */
public final class DataSourceFactory {

    private DataSourceFactory() {
    }

    public static DataSource create(DatabaseConfig config) {
        if (config == null) {
            throw new IllegalArgumentException("Database config must not be null");
        }
        PGSimpleDataSource dataSource = new PGSimpleDataSource();
        dataSource.setURL(config.url());
        dataSource.setUser(config.user());
        dataSource.setPassword(config.password());
        return dataSource;
    }
}
