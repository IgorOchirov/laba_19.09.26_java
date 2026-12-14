package bank.persistence.jpa;

import bank.persistence.PersistenceException;
import bank.persistence.config.DatabaseConfig;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.Persistence;

import java.util.HashMap;
import java.util.Map;

/**
 * Создаёт EntityManagerFactory по persistence.xml, переопределяя параметры
 * подключения значениями из {@link DatabaseConfig}.
 */
public final class JpaEntityManagerFactory {

    public static final String PERSISTENCE_UNIT = "bankPU";

    private JpaEntityManagerFactory() {
    }

    public static EntityManagerFactory create(DatabaseConfig config) {
        if (config == null) {
            throw new IllegalArgumentException("Database config must not be null");
        }

        // Hibernate 6.6 проверяет версию JVM через Byte Buddy. На новых JDK
        // (в том числе JDK 26 в этой среде) включаем экспериментальный режим,
        // чтобы EMF работал, хотя целевая версия проекта — Java 21.
        if (System.getProperty("net.bytebuddy.experimental") == null) {
            System.setProperty("net.bytebuddy.experimental", "true");
        }

        Map<String, Object> overrides = new HashMap<>();
        overrides.put("jakarta.persistence.jdbc.url", config.url());
        overrides.put("jakarta.persistence.jdbc.user", config.user());
        overrides.put("jakarta.persistence.jdbc.password", config.password());
        overrides.put("hibernate.hbm2ddl.auto", "validate");
        overrides.put("hibernate.show_sql",
                Boolean.getBoolean("bank.jpa.showSql"));
        overrides.put("hibernate.format_sql", true);
        overrides.put("hibernate.jdbc.time_zone", "UTC");

        try {
            return Persistence.createEntityManagerFactory(PERSISTENCE_UNIT, overrides);
        } catch (RuntimeException failure) {
            throw new PersistenceException(
                    "Failed to create JPA EntityManagerFactory. "
                            + "Check that PostgreSQL is running and schema.sql is applied. "
                            + "Details: " + failure.getMessage(),
                    failure);
        }
    }
}
