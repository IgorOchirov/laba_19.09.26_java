package bank.persistence.jdbc;

import bank.domain.AccountNotFoundException;
import bank.domain.AccountNumber;
import bank.domain.BankAccount;
import bank.domain.Transaction;
import bank.domain.TransactionStatus;
import bank.domain.TransactionType;
import bank.persistence.PersistenceException;
import bank.persistence.SqlMoney;
import bank.ports.NotificationService;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.SQLException;

/**
 * Пополнение и списание счёта одной транзакцией: блокировка строки, проверка
 * бизнес-правил, изменение баланса и запись в журнал.
 */
public class JdbcAccountOperations {

    private final DataSource dataSource;
    private final JdbcTransactionRepository journal;
    private final NotificationService notificationService;

    public JdbcAccountOperations(
            DataSource dataSource,
            JdbcTransactionRepository journal,
            NotificationService notificationService) {
        if (dataSource == null) {
            throw new IllegalArgumentException("Data source must not be null");
        }
        if (journal == null) {
            throw new IllegalArgumentException("Journal must not be null");
        }
        if (notificationService == null) {
            throw new IllegalArgumentException("Notification service must not be null");
        }
        this.dataSource = dataSource;
        this.journal = journal;
        this.notificationService = notificationService;
    }

    public JdbcAccountOperations(
            DataSource dataSource,
            JdbcTransactionRepository journal) {
        this(dataSource, journal, message -> {
        });
    }

    public Transaction deposit(AccountNumber number, double requestedAmount) {
        return mutate(number, requestedAmount, TransactionType.DEPOSIT);
    }

    public Transaction withdraw(AccountNumber number, double requestedAmount) {
        return mutate(number, requestedAmount, TransactionType.WITHDRAWAL);
    }

    private Transaction mutate(
            AccountNumber number,
            double requestedAmount,
            TransactionType type) {
        if (number == null) {
            throw new IllegalArgumentException("Account number must not be null");
        }
        double amount = SqlMoney.toDecimal(requestedAmount).doubleValue();
        if (amount <= 0) {
            throw new IllegalArgumentException("Amount must be positive");
        }

        try (Connection connection = dataSource.getConnection()) {
            connection.setAutoCommit(false);
            try {
                BankAccount account = JdbcAccountLocks.lockOne(connection, number)
                        .orElseThrow(() -> new AccountNotFoundException(number));

                if (type == TransactionType.DEPOSIT) {
                    account.deposit(amount);
                } else {
                    account.withdraw(amount);
                }
                AccountSqlMapper.requireSingleRow(
                        AccountSqlMapper.updateBalance(connection, account), number);

                Transaction transaction = journal.insert(
                        connection,
                        type,
                        number,
                        null,
                        amount,
                        TransactionStatus.SUCCESS,
                        type == TransactionType.DEPOSIT ? "Deposit" : "Withdrawal");

                connection.commit();
                notificationService.notify(
                        type + " " + amount + " completed for " + number.value());
                return transaction;
            } catch (Exception failure) {
                rollback(connection, failure);
                throw translate(failure);
            } finally {
                restoreAutoCommit(connection);
            }
        } catch (SQLException failure) {
            throw new PersistenceException(
                    "Failed to start an account operation transaction: "
                            + failure.getMessage(),
                    failure);
        }
    }

    private static RuntimeException translate(Exception failure) {
        if (failure instanceof RuntimeException runtime) {
            return runtime;
        }
        return new PersistenceException(
                "Account operation failed: " + failure.getMessage(), failure);
    }

    private static void rollback(Connection connection, Exception failure) {
        try {
            connection.rollback();
        } catch (SQLException rollbackFailure) {
            failure.addSuppressed(rollbackFailure);
        }
    }

    private static void restoreAutoCommit(Connection connection) {
        try {
            connection.setAutoCommit(true);
        } catch (SQLException ignored) {
            // Соединение всё равно закрывается.
        }
    }
}
