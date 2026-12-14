package bank.persistence.jpa;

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
import bank.persistence.jdbc.TransferFailureInjector;
import bank.ports.NotificationService;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.EntityTransaction;
import jakarta.persistence.LockModeType;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Транзакционный перевод в JPA-режиме: балансы и журнал сохраняются одной
 * JPA-транзакцией, а не двумя независимыми сохранениями.
 */
public class JpaTransferService {

    private final EntityManagerFactory entityManagerFactory;
    private final CommissionPolicy commissionPolicy;
    private final BlockedAccountRegistry blockedAccounts;
    private final TransferFailureInjector failureInjector;
    private final JpaTransferAttemptRepository attempts;
    private final NotificationService notificationService;
    private final double transferLimit;

    public JpaTransferService(
            EntityManagerFactory entityManagerFactory,
            CommissionPolicy commissionPolicy,
            BlockedAccountRegistry blockedAccounts,
            TransferFailureInjector failureInjector,
            JpaTransferAttemptRepository attempts,
            NotificationService notificationService,
            double transferLimit) {
        if (entityManagerFactory == null) {
            throw new IllegalArgumentException("EntityManagerFactory must not be null");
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
        if (attempts == null) {
            throw new IllegalArgumentException("Attempts repository must not be null");
        }
        if (notificationService == null) {
            throw new IllegalArgumentException("Notification service must not be null");
        }
        if (transferLimit <= 0) {
            throw new IllegalArgumentException("Transfer limit must be positive");
        }
        this.entityManagerFactory = entityManagerFactory;
        this.commissionPolicy = commissionPolicy;
        this.blockedAccounts = blockedAccounts;
        this.failureInjector = failureInjector;
        this.attempts = attempts;
        this.notificationService = notificationService;
        this.transferLimit = transferLimit;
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

        EntityManager entityManager = entityManagerFactory.createEntityManager();
        EntityTransaction transaction = entityManager.getTransaction();
        try {
            transaction.begin();

            Map<String, AccountEntity> locked = lockTwo(
                    entityManager, fromNumber, toNumber);
            AccountEntity fromEntity = require(locked, fromNumber);
            AccountEntity toEntity = require(locked, toNumber);
            BankAccount from = fromEntity.toDomain();
            BankAccount to = toEntity.toDomain();
            ensureOpen(from);
            ensureOpen(to);

            from.withdraw(amount + commission);
            fromEntity.setBalance(SqlMoney.toDecimal(from.getBalance()));
            // Списание реально уходит в БД до управляемой точки сбоя.
            entityManager.flush();

            failureInjector.afterDebit(fromNumber, toNumber, amount);

            to.deposit(amount);
            toEntity.setBalance(SqlMoney.toDecimal(to.getBalance()));

            Transaction result = JpaJournalWriter.append(
                    entityManager,
                    TransactionType.TRANSFER,
                    fromNumber,
                    toNumber,
                    amount,
                    TransactionStatus.SUCCESS,
                    commission == 0
                            ? "Transfer"
                            : "Transfer with commission " + commission);

            transaction.commit();
            notificationService.notify("Transfer " + amount + " completed");
            return result;
        } catch (RuntimeException failure) {
            JpaAccountRepository.rollback(transaction, failure);
            recordAttempt(fromNumber, toNumber, amount, failure);
            throw JpaAccountRepository.translate("Transfer failed", failure);
        } finally {
            entityManager.close();
        }
    }

    private static Map<String, AccountEntity> lockTwo(
            EntityManager entityManager,
            AccountNumber from,
            AccountNumber to) {
        List<AccountEntity> entities = entityManager
                .createQuery("select a from AccountEntity a"
                        + " where a.accountNumber in :numbers"
                        + " order by a.accountNumber", AccountEntity.class)
                .setParameter("numbers", List.of(from.value(), to.value()))
                .setLockMode(LockModeType.PESSIMISTIC_WRITE)
                .getResultList();
        Map<String, AccountEntity> result = new HashMap<>();
        for (AccountEntity entity : entities) {
            result.put(entity.getAccountNumber(), entity);
        }
        return result;
    }

    private static AccountEntity require(
            Map<String, AccountEntity> accounts,
            AccountNumber number) {
        AccountEntity entity = accounts.get(number.value());
        if (entity == null) {
            throw new AccountNotFoundException(number);
        }
        return entity;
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
            RuntimeException failure) {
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
}
