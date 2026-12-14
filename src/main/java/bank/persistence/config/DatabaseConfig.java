package bank.persistence.config;

import java.util.Objects;

/**
 * Параметры подключения к PostgreSQL.
 *
 * <p>Значения читаются из системных свойств {@code bank.db.*} или переменных
 * окружения {@code BANK_DB_*}. Пароли в репозиторий не коммитятся: значения по
 * умолчанию предназначены только для локального учебного docker-compose.</p>
 */
public record DatabaseConfig(String url, String user, String password) {

    public static final String DEFAULT_URL = "jdbc:postgresql://localhost:55432/bank";
    public static final String DEFAULT_USER = "bank";
    public static final String DEFAULT_PASSWORD = "bank";

    public DatabaseConfig {
        if (url == null || url.isBlank()) {
            throw new IllegalArgumentException("Database URL must not be blank");
        }
        if (user == null || user.isBlank()) {
            throw new IllegalArgumentException("Database user must not be blank");
        }
        if (password == null) {
            throw new IllegalArgumentException("Database password must not be null");
        }
    }

    public static DatabaseConfig fromEnvironment() {
        return new DatabaseConfig(
                firstNonBlank(
                        System.getProperty("bank.db.url"),
                        System.getenv("BANK_DB_URL"),
                        DEFAULT_URL),
                firstNonBlank(
                        System.getProperty("bank.db.user"),
                        System.getenv("BANK_DB_USER"),
                        DEFAULT_USER),
                firstNonNull(
                        System.getProperty("bank.db.password"),
                        System.getenv("BANK_DB_PASSWORD"),
                        DEFAULT_PASSWORD)
        );
    }

    /**
     * Безопасное описание для логов: пароль не раскрывается.
     */
    public String describe() {
        return url + " (user=" + user + ", password=***)";
    }

    private static String firstNonBlank(String... values) {
        for (String value : values) {
            if (value != null && !value.isBlank()) {
                return value;
            }
        }
        throw new IllegalArgumentException("No database configuration value found");
    }

    private static String firstNonNull(String... values) {
        for (String value : values) {
            if (value != null) {
                return value;
            }
        }
        return "";
    }

    @Override
    public String toString() {
        return "DatabaseConfig[" + describe() + "]";
    }

    public DatabaseConfig withUrl(String newUrl) {
        return new DatabaseConfig(
                Objects.requireNonNull(newUrl, "URL must not be null"), user, password);
    }
}
