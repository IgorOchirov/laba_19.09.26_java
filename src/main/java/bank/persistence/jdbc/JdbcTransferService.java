package bank.persistence.jdbc;

import bank.BlockedAccountRegistry;
import bank.domain.AccountNotFoundException;
import bank.domain.AccountNumber;
import bank.domain.BankAccount;
import bank.domain.CommissionPolicy;
import bank.domain.InsufficientFundsException;
import bank.domain.Transaction;
import bank.domain.TransactionStatus;
import bank.domain.TransactionType;
import bank.domain.TransferLimitExceededException;
import bank.persistence.PersistenceException;
import bank.persistence.SqlMoney;
import bank.ports.NotificationService;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.Map;

/**
 * Транзакционный перевод через JDBC.
 *
 * <p>Граница транзакции — весь сценарий перевода: блокировка двух счетов,
 * списание, зачисление и запись журнала. Оба счёта блокируются через
 * {@code SELECT ... FOR UPDATE} в одном порядке, поэтому встречные переводы не
 * образуют deadlock. При сбое выполняется rollback, а попытка отдельно
 * фиксируется в {@code transfer_attempts}.</p>
 */
public class JdbcTransferService {

    public static final double DEFAULT_TRANSFER_LIMIT = 50_000;

    private final DataSource dataSource;
    private final CommissionPolicy commissionPolicy;
    private final BlockedAccountRegistry blockedAccounts;
    private final TransferFailureInjector failureInjector;
    private final JdbcTransactionRepository journal;
    private final JdbcTransferAttemptRepository attempts;
    private final NotificationService notificationService;
    private final double transferLimit;

    public JdbcTransferService(
            DataSource dataSource,
            CommissionPolicy commissionPolicy,
            BlockedAccountRegistry blockedAccounts,
            TransferFailureInjector failureInjector,
            JdbcTransactionRepository journal,
            JdbcTransferAttemptRepository attempts,
            NotificationService notificationService,
            double transferLimit) {
        if (dataSource == null) {
            throw new IllegalArgumentException("Data source must not be null");
        }
        if (commissionPolicy == null) {
            throw new IllegalArgumentException("Commission policy must not be null");
        }
        if (blockedAccounts == null) {
            throw new IllegalArgumentException("Blocked account registry must not be null");
        }
        if (failureInjector == null) {
            throw new IllegalArgumentException("Failure injector must not be null");
        }
        if (journal == null) {
            throw new IllegalArgumentException("Journal must not be null");
        }
        if (attempts == null) {
            throw new IllegalArgumentException("Attempts repository must not be null");
        }
        if (notificationService == null) {
            throw new IllegalArgumentException("Notification service must not be null");
        }
        if (transferLimit <= 0) {
            throw new IllegalArgumentException("Transfer limit must be positive");
        }
        this.dataSource = dataSource;
        this.commissionPolicy = commissionPolicy;
        this.blockedAccounts = blockedAccounts;
        this.failureInjector = failureInjector;
        this.journal = journal;
        this.attempts = attempts;
        this.notificationService = notificationService;
        this.transferLimit = transferLimit;
    }

    public JdbcTransferService(
            DataSource dataSource,
            CommissionPolicy commissionPolicy,
            JdbcTransactionRepository journal) {
        this(
                dataSource,
                commissionPolicy,
                new BlockedAccountRegistry(),
                TransferFailureInjector.none(),
                journal,
                new JdbcTransferAttemptRepository(dataSource),
                message -> {
                },
                DEFAULT_TRANSFER_LIMIT);
    }

    public Transaction transfer(
            AccountNumber fromNumber,
            AccountNumber toNumber,
            double requestedAmount) {
        validateRequest(fromNumber, toNumber, requestedAmount);

        double amount = SqlMoney.toDecimal(requestedAmount).doubleValue();
        if (amount <= 0) {
            throw new IllegalArgumentException("Amount must be positive after rounding to 2 decimals");
        }
        if (amount > transferLimit) {
            throw new TransferLimitExceededException("Transfer limit exceeded");
        }

        double commission = SqlMoney.toDecimal(
                commissionPolicy.calculate(amount)).doubleValue();
        if (commission < 0) {
            throw new IllegalArgumentException("Commission must not be negative");
        }

        try (Connection connection = dataSource.getConnection()) {
            connection.setAutoCommit(false);
            try {
                Map<AccountNumber, BankAccount> locked =
                        JdbcAccountLocks.lockTwo(connection, fromNumber, toNumber);

                BankAccount from = requireAccount(locked, fromNumber);
                BankAccount to = requireAccount(locked, toNumber);
                ensureOpen(from);
                ensureOpen(to);

                from.withdraw(amount + commission);
                AccountSqlMapper.requireSingleRow(
                        AccountSqlMapper.updateBalance(connection, from), fromNumber);

                // Управляемая точка сбоя: списание уже выполнено, зачисление — нет.
                failureInjector.afterDebit(fromNumber, toNumber, amount);

                to.deposit(amount);
                AccountSqlMapper.requireSingleRow(
                        AccountSqlMapper.updateBalance(connection, to), toNumber);

                Transaction transaction = journal.insert(
                        connection,
                        TransactionType.TRANSFER,
                        fromNumber,
                        toNumber,
                        amount,
                        TransactionStatus.SUCCESS,
                        commission == 0
                                ? "Transfer"
                                : "Transfer with commission " + commission);

                connection.commit();
                notificationService.notify("Transfer " + amount + " completed");
                return transaction;
            } catch (Exception failure) {
                rollback(connection, failure);
                recordAttempt(fromNumber, toNumber, amount, failure);
                throw translate(failure);
            } finally {
                restoreAutoCommit(connection);
            }
        } catch (SQLException failure) {
            throw new PersistenceException(
                    "Failed to start a transfer transaction: " + failure.getMessage(),
                    failure);
        }
    }

    private void validateRequest(
            AccountNumber fromNumber,
            AccountNumber toNumber,
            double amount) {
        if (fromNumber == null || toNumber == null) {
            throw new IllegalArgumentException("Accounts must not be null");
        }
        if (fromNumber.equals(toNumber)) {
            throw new IllegalArgumentException("Cannot transfer to the same account");
        }
        if (!Double.isFinite(amount) || amount <= 0) {
            throw new IllegalArgumentException("Amount must be positive");
        }
        if (blockedAccounts.isBlocked(fromNumber)) {
            throw new IllegalStateException("Source account is blocked");
        }
    }

    private static BankAccount requireAccount(
            Map<AccountNumber, BankAccount> accounts,
            AccountNumber number) {
        BankAccount account = accounts.get(number);
        if (account == null) {
            throw new AccountNotFoundException(number);
        }
        return account;
    }

    private static void ensureOpen(BankAccount account) {
        if (account.isClosed()) {
            throw new IllegalStateException(
                    "Account is closed: " + account.getNumber().value());
        }
    }

    private void recordAttempt(
            AccountNumber from,
            AccountNumber to,
            double amount,
            Exception failure) {
        try {
            attempts.record(
                    from,
                    to,
                    amount,
                    isBusinessFailure(failure)
                            ? TransactionStatus.REJECTED
                            : TransactionStatus.ERROR,
                    failure.getClass().getSimpleName() + ": " + failure.getMessage());
        } catch (RuntimeException recordingFailure) {
            // Ошибка аудита не должна скрывать исходную причину rollback.
            failure.addSuppressed(recordingFailure);
        }
    }

    private static boolean isBusinessFailure(Throwable failure) {
        return failure instanceof AccountNotFoundException
                || failure instanceof InsufficientFundsException
                || failure instanceof TransferLimitExceededException
                || failure instanceof IllegalStateException
                || failure instanceof IllegalArgumentException;
    }

    private static RuntimeException translate(Exception failure) {
        if (failure instanceof RuntimeException runtime) {
            return runtime;
        }
        return new PersistenceException(
                "Transfer failed: " + failure.getMessage(), failure);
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
            // Соединение закрывается в try-with-resources; ошибка уже не важна.
        }
    }
}
