package bank.domain;

/**
 * Этап 6: фабрика счетов (Factory).
 */
public interface AccountFactory {

    BankAccount create(
            AccountType type,
            AccountNumber number,
            String owner,
            double initialBalance);
}
