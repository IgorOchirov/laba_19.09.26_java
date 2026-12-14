package bank.persistence;

import bank.BlockedAccountRegistry;
import bank.domain.AccountNumber;
import bank.domain.BankAccount;
import bank.domain.DebitAccount;
import bank.domain.InsufficientFundsException;
import bank.domain.NoCommission;
import bank.domain.Transaction;
import bank.domain.TransactionStatus;
import bank.persistence.jdbc.JdbcAccountRepository;
import bank.persistence.jdbc.JdbcTransactionRepository;
import bank.persistence.jdbc.JdbcTransferService;
import bank.persistence.jdbc.TransferFailureInjector;
import bank.persistence.jpa.JpaAccountOperations;
import bank.persistence.jpa.JpaAccountRepository;
import bank.persistence.jpa.JpaEntityManagerFactory;
import bank.persistence.jpa.JpaJournalRepository;
import bank.persistence.jpa.JpaTransferAttemptRepository;
import bank.persistence.jpa.JpaTransferService;
import jakarta.persistence.EntityManagerFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import javax.sql.DataSource;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Этап 7–8: JPA-репозиторий, Dirty Checking и JPA-транзакции на реальном
 * PostgreSQL с общей схемой schema.sql.
 */
class JpaPostgresIntegrationTest {

    private static final double EPSILON = 0.0001;

    private static EntityManagerFactory entityManagerFactory;

    private DataSource dataSource;
    private JpaAccountRepository accounts;
    private JpaJournalRepository journal;
    private JpaTransferAttemptRepository attempts;
    private JpaAccountOperations operations;
    private JpaTransferService transfers;
    private JdbcAccountRepository jdbcAccounts;
    private JdbcTransactionRepository jdbcJournal;

    @BeforeAll
    static void startDatabase() {
        EmbeddedPostgresSupport.start();
        entityManagerFactory = JpaEntityManagerFactory.create(EmbeddedPostgresSupport.config());
    }

    @AfterAll
    static void closeEntityManagerFactory() {
        if (entityManagerFactory != null) {
            entityManagerFactory.close();
        }
    }

    @BeforeEach
    void setUp() {
        EmbeddedPostgresSupport.reset();
        dataSource = EmbeddedPostgresSupport.dataSource();
        accounts = new JpaAccountRepository(entityManagerFactory);
        journal = new JpaJournalRepository(entityManagerFactory);
        attempts = new JpaTransferAttemptRepository(entityManagerFactory);
        operations = new JpaAccountOperations(entityManagerFactory, message -> {
        });
        transfers = transfers(TransferFailureInjector.none());
        jdbcAccounts = new JdbcAccountRepository(dataSource);
        jdbcJournal = new JdbcTransactionRepository(dataSource);
    }

    @Test
    void crudDepositWithdrawSoftCloseAndDirtyChecking() {
        AccountNumber number = number("6000000001");
        accounts.save(new DebitAccount(number, "JPA Owner", 1_000));

        assertAll(
                () -> assertEquals(1, accounts.findAll().size()),
                () -> assertEquals(1_000, accounts.findById(number).orElseThrow().getBalance(), EPSILON)
        );

        operations.deposit(number, 200);
        operations.withdraw(number, 300);
        assertEquals(900, accounts.findById(number).orElseThrow().getBalance(), EPSILON);

        double dirtyValue = accounts.demonstrateDirtyChecking(number, 777.77);
        assertAll(
                () -> assertEquals(777.77, dirtyValue, EPSILON),
                () -> assertEquals(777.77,
                        accounts.findById(number).orElseThrow().getBalance(), EPSILON)
        );

        assertTrue(accounts.deleteById(number));
        BankAccount closed = accounts.findById(number).orElseThrow();
        assertAll(
                () -> assertTrue(closed.isClosed()),
                () -> assertEquals(777.77, closed.getBalance(), EPSILON),
                () -> assertFalse(accounts.deleteById(number)),
                () -> assertThrows(IllegalStateException.class,
                        () -> operations.deposit(number, 10))
        );
    }

    @Test
    void jpaTransferChangesBalancesAndWritesJournalInOneTransaction() {
        AccountNumber a = number("6000000011");
        AccountNumber b = number("6000000012");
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
    }

    @Test
    void jpaRollbackOnInjectedFailureLeavesBalancesAndJournalUntouched() {
        AccountNumber a = number("6000000021");
        AccountNumber b = number("6000000022");
        createDebits(a, 1_000, b, 500);
        JpaTransferService failing = transfers(
                (from, to, amount) -> {
                    throw new PersistenceException("simulated JPA crash after debit");
                });

        assertThrows(PersistenceException.class, () -> failing.transfer(a, b, 100));

        assertAll(
                () -> assertEquals(1_000, balance(a), EPSILON),
                () -> assertEquals(500, balance(b), EPSILON),
                () -> assertEquals(0, journal.count()),
                () -> assertEquals(1, attempts.countByStatus(TransactionStatus.ERROR))
        );
    }

    @Test
    void jpaInsufficientFundsIsRejectedWithoutPartialChanges() {
        AccountNumber a = number("6000000031");
        AccountNumber b = number("6000000032");
        createDebits(a, 1_000, b, 500);

        assertThrows(InsufficientFundsException.class, () -> transfers.transfer(a, b, 1_100));

        assertAll(
                () -> assertEquals(1_000, balance(a), EPSILON),
                () -> assertEquals(500, balance(b), EPSILON),
                () -> assertEquals(0, journal.count()),
                () -> assertEquals(1, attempts.countByStatus(TransactionStatus.REJECTED))
        );
    }

    @Test
    void jdbcAndJpaRepositoriesShareTheSameDatabaseSchema() throws Exception {
        AccountNumber createdByJdbc = number("6000000041");
        AccountNumber createdByJpa = number("6000000042");
        jdbcAccounts.save(new DebitAccount(createdByJdbc, "From JDBC", 1_000));
        accounts.save(new DebitAccount(createdByJpa, "From JPA", 2_000));

        assertAll(
                () -> assertEquals(1_000,
                        accounts.findById(createdByJdbc).orElseThrow().getBalance(), EPSILON),
                () -> assertEquals(2_000,
                        jdbcAccounts.findById(createdByJpa).orElseThrow().getBalance(), EPSILON)
        );

        operations.deposit(createdByJdbc, 250);
        assertEquals(1_250,
                jdbcAccounts.findById(createdByJdbc).orElseThrow().getBalance(), EPSILON);

        try (java.sql.Connection connection = dataSource.getConnection()) {
            jdbcJournal.insert(
                    connection,
                    bank.domain.TransactionType.DEPOSIT,
                    createdByJpa,
                    null,
                    10,
                    TransactionStatus.SUCCESS,
                    "written by JDBC");
        }
        assertEquals(2, journal.count());
        assertTrue(journal.findAll().stream()
                .anyMatch(tx -> "written by JDBC".equals(tx.description())));
    }

    private JpaTransferService transfers(TransferFailureInjector injector) {
        return new JpaTransferService(
                entityManagerFactory,
                new NoCommission(),
                new BlockedAccountRegistry(),
                injector,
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

    private double balance(AccountNumber number) {
        return accounts.findById(number).orElseThrow().getBalance();
    }

    private static AccountNumber number(String value) {
        return new AccountNumber(value);
    }
}
