package bank.application;

import bank.domain.AccountNumber;
import bank.domain.BankAccount;
import bank.domain.Transaction;

import java.util.List;
import java.util.Optional;

/**
 * Прикладной фасад постоянного банка. Приложение зависит от этого интерфейса,
 * а не от JDBC или JPA: реализацию можно заменить в точке сборки.
 */
public interface PersistentBank extends AutoCloseable {

    void open(BankAccount account);

    Optional<BankAccount> find(AccountNumber number);

    List<BankAccount> findAll();

    boolean closeAccount(AccountNumber number);

    Transaction deposit(AccountNumber number, double amount);

    Transaction withdraw(AccountNumber number, double amount);

    Transaction transfer(AccountNumber fromNumber, AccountNumber toNumber, double amount);

    List<Transaction> history();

    List<Transaction> history(AccountNumber number);

    double totalBalance();

    /**
     * Демонстрация Dirty Checking доступна только в JPA-режиме.
     */
    default void demonstrateDirtyChecking(AccountNumber number, double newBalance) {
        throw new UnsupportedOperationException(
                "Dirty Checking is available only in the JPA persistence mode");
    }

    @Override
    void close();
}
