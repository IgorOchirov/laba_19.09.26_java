package bank.persistence.jdbc;

import bank.BlockedAccountRegistry;
import bank.application.AccountService;
import bank.application.PersistentBank;
import bank.domain.AccountNumber;
import bank.domain.BankAccount;
import bank.domain.CommissionPolicy;
import bank.domain.Transaction;
import bank.ports.NotificationService;

import javax.sql.DataSource;
import java.util.List;
import java.util.Optional;

/**
 * JDBC-реализация прикладного фасада постоянного банка.
 */
public class JdbcPersistentBank implements PersistentBank {

    private final DataSource dataSource;
    private final JdbcAccountRepository accounts;
    private final JdbcTransactionRepository journal;
    private final JdbcTransferAttemptRepository attempts;
    private final JdbcAccountOperations operations;
    private final JdbcTransferService transfers;
    private final AccountService accountService;

    public JdbcPersistentBank(
            DataSource dataSource,
            CommissionPolicy commissionPolicy,
            BlockedAccountRegistry blockedAccounts,
            TransferFailureInjector failureInjector,
            NotificationService notificationService) {
        if (dataSource == null) {
            throw new IllegalArgumentException("Data source must not be null");
        }
        this.dataSource = dataSource;
        this.accounts = new JdbcAccountRepository(dataSource);
        this.journal = new JdbcTransactionRepository(dataSource);
        this.attempts = new JdbcTransferAttemptRepository(dataSource);
        this.operations = new JdbcAccountOperations(dataSource, journal, notificationService);
        this.transfers = new JdbcTransferService(
                dataSource,
                commissionPolicy,
                blockedAccounts,
                failureInjector,
                journal,
                attempts,
                notificationService,
                JdbcTransferService.DEFAULT_TRANSFER_LIMIT);
        this.accountService = new AccountService(accounts);
    }

    public JdbcPersistentBank(DataSource dataSource, CommissionPolicy commissionPolicy) {
        this(
                dataSource,
                commissionPolicy,
                new BlockedAccountRegistry(),
                TransferFailureInjector.none(),
                message -> {
                });
    }

    @Override
    public void open(BankAccount account) {
        accountService.open(account);
    }

    @Override
    public Optional<BankAccount> find(AccountNumber number) {
        return accountService.find(number);
    }

    @Override
    public List<BankAccount> findAll() {
        return accountService.findAll();
    }

    @Override
    public boolean closeAccount(AccountNumber number) {
        return accountService.close(number);
    }

    @Override
    public Transaction deposit(AccountNumber number, double amount) {
        return operations.deposit(number, amount);
    }

    @Override
    public Transaction withdraw(AccountNumber number, double amount) {
        return operations.withdraw(number, amount);
    }

    @Override
    public Transaction transfer(
            AccountNumber fromNumber,
            AccountNumber toNumber,
            double amount) {
        return transfers.transfer(fromNumber, toNumber, amount);
    }

    @Override
    public List<Transaction> history() {
        return journal.findAll();
    }

    @Override
    public List<Transaction> history(AccountNumber number) {
        return journal.findByAccount(number);
    }

    @Override
    public double totalBalance() {
        return accounts.totalBalance();
    }

    @Override
    public void close() {
        // PGSimpleDataSource не является пулом, закрывать нечего.
    }

    public DataSource dataSource() {
        return dataSource;
    }

    public JdbcAccountRepository accounts() {
        return accounts;
    }

    public JdbcTransactionRepository journal() {
        return journal;
    }

    public JdbcTransferAttemptRepository attempts() {
        return attempts;
    }
}
