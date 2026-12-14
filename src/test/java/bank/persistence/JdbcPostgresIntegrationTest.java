package bank.persistence;

import bank.BlockedAccountRegistry;
import bank.domain.AccountNotFoundException;
import bank.domain.AccountNumber;
import bank.domain.BankAccount;
import bank.domain.CreditAccount;
import bank.domain.DebitAccount;
import bank.domain.InsufficientFundsException;
import bank.domain.NoCommission;
import bank.domain.SavingsAccount;
import bank.domain.Transaction;
import bank.domain.TransactionStatus;
import bank.persistence.jdbc.JdbcAccountOperations;
import bank.persistence.jdbc.JdbcAccountRepository;
import bank.persistence.jdbc.JdbcTransactionRepository;
import bank.persistence.jdbc.JdbcTransferAttemptRepository;
import bank.persistence.jdbc.JdbcTransferService;
import bank.persistence.jdbc.TransferFailureInjector;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Этап 8: интеграционные тесты JDBC на реальном PostgreSQL.
 */
class JdbcPostgresIntegrationTest {

    private static final double EPSILON = 0.0001;

    private DataSource dataSource;
    private JdbcAccountRepository accounts;
    private JdbcTransactionRepository journal;
    private JdbcTransferAttemptRepository attempts;
    private JdbcTransferService transfers;
    private JdbcAccountOperations operations;

    @BeforeAll
    static void startDatabase() {
        EmbeddedPostgresSupport.start();
    }

    @BeforeEach
    void setUp() {
        EmbeddedPostgresSupport.reset();
        dataSource = EmbeddedPostgresSupport.dataSource();
        accounts = new JdbcAccountRepository(dataSource);
        journal = new JdbcTransactionRepository(dataSource);
        attempts = new JdbcTransferAttemptRepository(dataSource);
        transfers = transfers(TransferFailureInjector.none(), journal);
        operations = new JdbcAccountOperations(dataSource, journal);
    }

    @Test
    void crudAndSoftCloseKeepHistory() {
        AccountNumber debitNumber = number("5000000001");
        AccountNumber creditNumber = number("5000000002");
        AccountNumber savingsNumber = number("5000000003");

        accounts.save(new DebitAccount(debitNumber, "Debit Owner", 1_000));
        accounts.save(new CreditAccount(creditNumber, "Credit Owner", 0, 5_000));
        accounts.save(new SavingsAccount(savingsNumber, "Savings Owner", 2_000, 1_000));

        // Повторное чтение новым репозиторием/соединением.
        JdbcAccountRepository fresh = new JdbcAccountRepository(dataSource);
        assertAll(
                () -> assertEquals(3, fresh.findAll().size()),
                () -> assertTrue(fresh.findById(debitNumber).orElseThrow() instanceof DebitAccount),
                () -> assertTrue(fresh.findById(creditNumber).orElseThrow() instanceof CreditAccount),
                () -> assertTrue(fresh.findById(savingsNumber).orElseThrow() instanceof SavingsAccount),
                () -> assertEquals(0, fresh.findById(creditNumber).orElseThrow().getBalance(), EPSILON)
        );

        operations.deposit(debitNumber, 200);
        operations.withdraw(debitNumber, 300);
        assertEquals(900, fresh.findById(debitNumber).orElseThrow().getBalance(), EPSILON);

        assertTrue(accounts.deleteById(debitNumber));
        BankAccount closed = fresh.findById(debitNumber).orElseThrow();
        assertAll(
                () -> assertTrue(closed.isClosed()),
                () -> assertEquals(900, closed.getBalance(), EPSILON),
                () -> assertFalse(fresh.deleteById(debitNumber)),
                () -> assertThrows(IllegalStateException.class,
                        () -> operations.deposit(debitNumber, 10)),
                () -> assertThrows(IllegalStateException.class,
                        () -> operations.withdraw(debitNumber, 10))
        );
    }

    @Test
    void notFoundIsEmptyOptionalNotInfrastructureError() {
        assertTrue(accounts.findById(number("5999999999")).isEmpty());
    }

    @Test
    void databaseRejectsDuplicateNumberAndInvalidBalances() throws Exception {
        accounts.save(new DebitAccount(number("5000000011"), "Owner", 100));

        assertAll(
                () -> assertThrows(SQLException.class, () -> rawInsert(
                        number("5000000011"), "OWNER2", "DEBIT", "-1")),
                () -> assertThrows(SQLException.class, () -> rawInsert(
                        number("5000000012"), "OWNER3", "DEBIT", "-5")),
                () -> assertThrows(SQLException.class, () -> rawInsert(
                        number("5000000013"), "OWNER4", "CREDIT", "-6000"))
        );
    }

    @Test
    void moneyIsStoredWithTwoDecimalScale() {
        AccountNumber number = number("5000000021");
        accounts.save(new DebitAccount(number, "Rounding Owner", 10.556));
        assertEquals(10.56, accounts.findById(number).orElseThrow().getBalance(), EPSILON);
    }

    @Test
    void successfulTransferChangesBothBalancesAndWritesOneJournalRow() {
        AccountNumber a = number("5000000031");
        AccountNumber b = number("5000000032");
        createDebits(a, 1_000, b, 500);

        Transaction transaction = transfers.transfer(a, b, 100);

        assertAll(
                () -> assertEquals(900, balance(a), EPSILON),
                () -> assertEquals(600, balance(b), EPSILON),
                () -> assertEquals(1_500, accounts.totalBalance(), EPSILON),
                () -> assertEquals(1, journal.count()),
                () -> assertEquals(TransactionStatus.SUCCESS, transaction.status()),
                () -> assertEquals(a, transaction.account()),
                () -> assertEquals(b, transaction.counterparty()),
                () -> assertEquals(0, attempts.countByStatus(TransactionStatus.REJECTED)),
                () -> assertEquals(0, attempts.countByStatus(TransactionStatus.ERROR))
        );
        assertEquals(0, attempts.countByStatus(TransactionStatus.ERROR));
    }

    @Test
    void injectedFailureAfterDebitRollsBackBalancesAndJournal() {
        AccountNumber a = number("5000000041");
        AccountNumber b = number("5000000042");
        createDebits(a, 1_000, b, 500);
        JdbcTransferService failing = transfers(
                (from, to, amount) -> {
                    throw new PersistenceException("simulated crash after debit");
                },
                journal);

        assertThrows(PersistenceException.class, () -> failing.transfer(a, b, 100));

        assertAll(
                () -> assertEquals(1_000, balance(a), EPSILON),
                () -> assertEquals(500, balance(b), EPSILON),
                () -> assertEquals(0, journal.count()),
                () -> assertEquals(1, attempts.countByStatus(TransactionStatus.ERROR))
        );
    }

    @Test
    void journalInsertFailureRollsBackTransfer() {
        AccountNumber a = number("5000000045");
        AccountNumber b = number("5000000046");
        createDebits(a, 1_000, b, 500);
        JdbcTransactionRepository failingJournal = new JdbcTransactionRepository(dataSource) {
            @Override
            public Transaction insert(
                    Connection connection,
                    bank.domain.TransactionType type,
                    AccountNumber account,
                    AccountNumber counterparty,
                    double amount,
                    TransactionStatus status,
                    String description) {
                throw new PersistenceException("simulated journal insert failure");
            }
        };
        JdbcTransferService failing = transfers(TransferFailureInjector.none(), failingJournal);

        assertThrows(PersistenceException.class, () -> failing.transfer(a, b, 100));

        assertAll(
                () -> assertEquals(1_000, balance(a), EPSILON),
                () -> assertEquals(500, balance(b), EPSILON),
                () -> assertEquals(0, journal.count()),
                () -> assertEquals(1, attempts.countByStatus(TransactionStatus.ERROR))
        );
    }

    @Test
    void insufficientFundsAndUnknownRecipientAreRejectedWithoutBalanceChanges() {
        AccountNumber a = number("5000000051");
        AccountNumber b = number("5000000052");
        AccountNumber unknown = number("5999999998");
        createDebits(a, 1_000, b, 500);

        assertAll(
                () -> assertThrows(InsufficientFundsException.class,
                        () -> transfers.transfer(a, b, 1_100)),
                () -> assertThrows(AccountNotFoundException.class,
                        () -> transfers.transfer(a, unknown, 10)),
                () -> assertEquals(1_000, balance(a), EPSILON),
                () -> assertEquals(500, balance(b), EPSILON),
                () -> assertEquals(0, journal.count()),
                () -> assertEquals(2, attempts.countByStatus(TransactionStatus.REJECTED))
        );
    }

    @Test
    void closedAccountCannotSendOrReceive() {
        AccountNumber a = number("5000000061");
        AccountNumber b = number("5000000062");
        createDebits(a, 1_000, b, 500);
        assertTrue(accounts.deleteById(a));

        assertAll(
                () -> assertThrows(IllegalStateException.class,
                        () -> transfers.transfer(a, b, 100)),
                () -> assertEquals(1_000, balance(a), EPSILON),
                () -> assertEquals(500, balance(b), EPSILON),
                () -> assertEquals(0, journal.count())
        );
    }

    @Test
    void journalQueriesAreScopedToTheRequestedAccount() {
        AccountNumber a = number("5000000071");
        AccountNumber b = number("5000000072");
        AccountNumber c = number("5000000073");
        createDebits(a, 1_000, b, 500, c, 700);

        operations.deposit(a, 200);
        operations.withdraw(a, 100);
        transfers.transfer(a, b, 50);
        transfers.transfer(c, b, 25);

        List<Transaction> forA = journal.findByAccount(a);
        assertAll(
                () -> assertEquals(3, forA.size()),
                () -> assertTrue(forA.stream().allMatch(tx ->
                        tx.account().equals(a)
                                || a.equals(tx.counterparty()))),
                () -> assertEquals(1, journal.findByAccount(c).size()),
                () -> assertEquals(2, journal.findByAccount(b).size()),
                () -> assertTrue(journal.totalAmountForAccount(a) > 0)
        );
    }

    @Test
    void concurrentTransfersKeepTotalAndDatabaseConstraints() throws Exception {
        AccountNumber[] numbers = {
                number("5000000081"),
                number("5000000082"),
                number("5000000083"),
                number("5000000084"),
                number("5000000085")
        };
        for (AccountNumber number : numbers) {
            accounts.save(new DebitAccount(number, "Concurrent " + number.value(), 100_000));
        }
        double initialTotal = accounts.totalBalance();

        int totalAttempts = 1_000;
        AtomicInteger successful = new AtomicInteger();
        AtomicInteger rejected = new AtomicInteger();
        AtomicInteger errors = new AtomicInteger();
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService clients = Executors.newFixedThreadPool(5);
        try {
            for (int client = 0; client < 5; client++) {
                int index = client;
                clients.submit(() -> {
                    AccountNumber from = numbers[index];
                    AccountNumber to = numbers[(index + 1) % numbers.length];
                    java.util.Random random = new java.util.Random(100 + index);
                    try {
                        start.await();
                    } catch (InterruptedException interrupted) {
                        Thread.currentThread().interrupt();
                        return;
                    }
                    for (int attempt = index; attempt < totalAttempts; attempt += 5) {
                        try {
                            transfers.transfer(from, to, 1 + random.nextInt(200));
                            successful.incrementAndGet();
                        } catch (RuntimeException failure) {
                            if (failure instanceof bank.domain.AccountNotFoundException
                                    || failure instanceof InsufficientFundsException
                                    || failure instanceof IllegalArgumentException
                                    || failure instanceof IllegalStateException) {
                                rejected.incrementAndGet();
                            } else {
                                errors.incrementAndGet();
                            }
                        }
                    }
                });
            }
            start.countDown();
            clients.shutdown();
            assertTrue(clients.awaitTermination(5, TimeUnit.MINUTES));
        } finally {
            clients.shutdownNow();
        }

        assertAll(
                () -> assertEquals(totalAttempts,
                        successful.get() + rejected.get() + errors.get()),
                () -> assertEquals(0, errors.get()),
                () -> assertEquals(initialTotal, accounts.totalBalance(), 0.01),
                () -> assertEquals(successful.get(), journal.count()),
                () -> assertEquals(rejected.get(),
                        attempts.countByStatus(TransactionStatus.REJECTED)),
                () -> assertTrue(accounts.findAll().stream()
                        .allMatch(account -> account.getBalance() >= 0))
        );
    }

    private JdbcTransferService transfers(
            TransferFailureInjector injector,
            JdbcTransactionRepository journalRepository) {
        return new JdbcTransferService(
                dataSource,
                new NoCommission(),
                new BlockedAccountRegistry(),
                injector,
                journalRepository,
                attempts,
                message -> {
                },
                JdbcTransferService.DEFAULT_TRANSFER_LIMIT);
    }

    private void createDebits(
            AccountNumber first,
            double firstBalance,
            AccountNumber second,
            double secondBalance) {
        accounts.save(new DebitAccount(first, "Owner " + first.value(), firstBalance));
        accounts.save(new DebitAccount(second, "Owner " + second.value(), secondBalance));
    }

    private void createDebits(
            AccountNumber first,
            double firstBalance,
            AccountNumber second,
            double secondBalance,
            AccountNumber third,
            double thirdBalance) {
        createDebits(first, firstBalance, second, secondBalance);
        accounts.save(new DebitAccount(third, "Owner " + third.value(), thirdBalance));
    }

    private double balance(AccountNumber number) {
        return accounts.findById(number).orElseThrow().getBalance();
    }

    private void rawInsert(
            AccountNumber number,
            String owner,
            String type,
            String balance) throws SQLException {
        String sql = "INSERT INTO accounts (account_number, owner, account_type, balance)"
                + " VALUES (?, ?, ?, ?)";
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, number.value());
            statement.setString(2, owner);
            statement.setString(3, type);
            statement.setBigDecimal(4, new java.math.BigDecimal(balance));
            statement.executeUpdate();
        }
    }

    private static AccountNumber number(String value) {
        return new AccountNumber(value);
    }
}
