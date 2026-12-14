package bank.persistence.jpa;

import bank.domain.AccountNotFoundException;
import bank.domain.AccountNumber;
import bank.domain.BankAccount;
import bank.domain.Transaction;
import bank.domain.TransactionStatus;
import bank.domain.TransactionType;
import bank.persistence.SqlMoney;
import bank.ports.NotificationService;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.EntityTransaction;
import jakarta.persistence.LockModeType;

/**
 * Пополнение и списание в JPA-режиме: отдельный EntityManager, pessimistic lock,
 * изменение managed-сущности и запись журнала в одной транзакции.
 */
public class JpaAccountOperations {

    private final EntityManagerFactory entityManagerFactory;
    private final NotificationService notificationService;

    public JpaAccountOperations(
            EntityManagerFactory entityManagerFactory,
            NotificationService notificationService) {
        if (entityManagerFactory == null) {
            throw new IllegalArgumentException("EntityManagerFactory must not be null");
        }
        if (notificationService == null) {
            throw new IllegalArgumentException("Notification service must not be null");
        }
        this.entityManagerFactory = entityManagerFactory;
        this.notificationService = notificationService;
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

        EntityManager entityManager = entityManagerFactory.createEntityManager();
        EntityTransaction transaction = entityManager.getTransaction();
        try {
            transaction.begin();
            AccountEntity entity = lockAccount(entityManager, number);
            BankAccount account = entity.toDomain();
            if (type == TransactionType.DEPOSIT) {
                account.deposit(amount);
            } else {
                account.withdraw(amount);
            }
            entity.setBalance(SqlMoney.toDecimal(account.getBalance()));

            Transaction result = JpaJournalWriter.append(
                    entityManager,
                    type,
                    number,
                    null,
                    amount,
                    TransactionStatus.SUCCESS,
                    type == TransactionType.DEPOSIT ? "Deposit" : "Withdrawal");

            transaction.commit();
            notificationService.notify(
                    type + " " + amount + " completed for " + number.value());
            return result;
        } catch (RuntimeException failure) {
            JpaAccountRepository.rollback(transaction, failure);
            throw JpaAccountRepository.translate("Account operation failed", failure);
        } finally {
            entityManager.close();
        }
    }

    private static AccountEntity lockAccount(
            EntityManager entityManager,
            AccountNumber number) {
        return entityManager
                .createQuery("select a from AccountEntity a where a.accountNumber = :number",
                        AccountEntity.class)
                .setParameter("number", number.value())
                .setLockMode(LockModeType.PESSIMISTIC_WRITE)
                .getResultStream()
                .findFirst()
                .orElseThrow(() -> new AccountNotFoundException(number));
    }
}
