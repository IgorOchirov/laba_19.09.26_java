package bank.domain;

/**
 * Этап 6: реализация фабрики через switch.
 */
public class DefaultAccountFactory implements AccountFactory {

    private static final double SAVINGS_MINIMUM_BALANCE = 1_000;
    private static final double CREDIT_LIMIT = 50_000;

    @Override
    public BankAccount create(
            AccountType type,
            AccountNumber number,
            String owner,
            double initialBalance) {
        if (type == null) {
            throw new IllegalArgumentException("Account type must not be null");
        }

        return switch (type) {
            case DEBIT -> new DebitAccount(number, owner, initialBalance);
            case SAVINGS -> new SavingsAccount(
                    number, owner, initialBalance, SAVINGS_MINIMUM_BALANCE);
            case CREDIT -> new CreditAccount(
                    number, owner, initialBalance, CREDIT_LIMIT);
        };
    }
}
