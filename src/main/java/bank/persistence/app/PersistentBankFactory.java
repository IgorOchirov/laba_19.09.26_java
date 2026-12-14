package bank.persistence.app;

import bank.BlockedAccountRegistry;
import bank.application.PersistentBank;
import bank.domain.CommissionPolicy;
import bank.domain.NoCommission;
import bank.persistence.config.DataSourceFactory;
import bank.persistence.config.DatabaseConfig;
import bank.persistence.config.DatabaseHealthCheck;
import bank.persistence.jdbc.JdbcPersistentBank;
import bank.persistence.jdbc.JdbcTransferService;
import bank.persistence.jdbc.TransferFailureInjector;
import bank.persistence.jpa.JpaEntityManagerFactory;
import bank.persistence.jpa.JpaPersistentBank;
import bank.ports.NotificationService;
import jakarta.persistence.EntityManagerFactory;

import javax.sql.DataSource;

/**
 * Точка сборки: выбирает JDBC или JPA-реализацию, но не меняет прикладной
 * интерфейс {@link PersistentBank}.
 */
public final class PersistentBankFactory {

    private PersistentBankFactory() {
    }

    public static PersistentBank create(PersistenceMode mode, DatabaseConfig config) {
        return create(
                mode,
                config,
                new NoCommission(),
                new BlockedAccountRegistry(),
                TransferFailureInjector.none(),
                message -> {
                });
    }

    public static PersistentBank create(
            PersistenceMode mode,
            DatabaseConfig config,
            CommissionPolicy commissionPolicy,
            BlockedAccountRegistry blockedAccounts,
            TransferFailureInjector failureInjector,
            NotificationService notificationService) {
        if (mode == null) {
            throw new IllegalArgumentException("Persistence mode must not be null");
        }
        if (config == null) {
            throw new IllegalArgumentException("Database config must not be null");
        }

        DataSource dataSource = DataSourceFactory.create(config);
        DatabaseHealthCheck.requireAvailable(dataSource, config.describe());

        if (mode == PersistenceMode.JPA) {
            EntityManagerFactory entityManagerFactory =
                    JpaEntityManagerFactory.create(config);
            return new JpaPersistentBank(
                    entityManagerFactory,
                    commissionPolicy,
                    blockedAccounts,
                    failureInjector,
                    notificationService);
        }

        return new JdbcPersistentBank(
                dataSource,
                commissionPolicy,
                blockedAccounts,
                failureInjector,
                notificationService);
    }

    public static void initializeSchema(DatabaseConfig config) {
        DataSource dataSource = DataSourceFactory.create(config);
        DatabaseHealthCheck.requireAvailable(dataSource, config.describe());
        bank.persistence.config.DatabaseSchema.initialize(dataSource);
    }

    public static void resetDemoData(DatabaseConfig config) {
        DataSource dataSource = DataSourceFactory.create(config);
        DatabaseHealthCheck.requireAvailable(dataSource, config.describe());
        bank.persistence.config.DatabaseSchema.reset(dataSource);
    }
}
