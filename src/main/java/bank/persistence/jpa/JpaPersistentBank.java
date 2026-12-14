package bank.persistence.jpa;

import bank.BlockedAccountRegistry;
import bank.application.PersistentBank;
import bank.domain.AccountNumber;
import bank.domain.BankAccount;
import bank.domain.CommissionPolicy;
import bank.domain.Transaction;
import bank.persistence.jdbc.TransferFailureInjector;
import bank.ports.NotificationService;
import jakarta.persistence.EntityManagerFactory;

import java.util.List;
import java.util.Optional;

/**
 * JPA-реализация прикладного фасада постоянного банка.
 */
public class JpaPersistentBank implements PersistentBank {

    private final EntityManagerFactory entityManagerFactory;
    private final JpaAccountRepository accounts;
    private final JpaJournalRepository journal;
    private final JpaTransferAttemptRepository attempts;
    private final JpaAccountOperations operations;
    private final JpaTransferService transfers;

    public JpaPersistentBank(
            EntityManagerFactory entityManagerFactory,
            CommissionPolicy commissionPolicy,
            BlockedAccountRegistry blockedAccounts,
            TransferFailureInjector failureInjector,
            NotificationService notificationService) {
        if (entityManagerFactory == null) {
            throw new IllegalArgumentException("EntityManagerFactory must not be null");
        }
        this.entityManagerFactory = entityManagerFactory;
        this.accounts = new JpaAccountRepository(entityManagerFactory);
        this.journal = new JpaJournalRepository(entityManagerFactory);
        this.attempts = new JpaTransferAttemptRepository(entityManagerFactory);
        this.operations = new JpaAccountOperations(entityManagerFactory, notificationService);
        this.transfers = new JpaTransferService(
                entityManagerFactory,
                commissionPolicy,
                blockedAccounts,
                failureInjector,
                attempts,
                notificationService,
                bank.persistence.jdbc.JdbcTransferService.DEFAULT_TRANSFER_LIMIT);
    }

    public JpaPersistentBank(
            EntityManagerFactory entityManagerFactory,
            CommissionPolicy commissionPolicy) {
        this(
                entityManagerFactory,
                commissionPolicy,
                new BlockedAccountRegistry(),
                TransferFailureInjector.none(),
                message -> {
                });
    }

    @Override
    public void open(BankAccount account) {
        accounts.save(account);
    }

    @Override
    public Optional<BankAccount> find(AccountNumber number) {
        return accounts.findById(number);
    }

    @Override
    public List<BankAccount> findAll() {
        return accounts.findAll();
    }

    @Override
    public boolean closeAccount(AccountNumber number) {
        return accounts.deleteById(number);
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
    public void demonstrateDirtyChecking(AccountNumber number, double newBalance) {
        accounts.demonstrateDirtyChecking(number, newBalance);
    }

    @Override
    public void close() {
        entityManagerFactory.close();
    }

    public EntityManagerFactory entityManagerFactory() {
        return entityManagerFactory;
    }

    public JpaAccountRepository accounts() {
        return accounts;
    }

    public JpaJournalRepository journal() {
        return journal;
    }

    public JpaTransferAttemptRepository attempts() {
        return attempts;
    }
}
