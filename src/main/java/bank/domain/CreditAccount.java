package bank.domain;

public class CreditAccount extends BankAccount {

    private final double creditLimit;

    public CreditAccount(AccountNumber number, String owner, double initialBalance, double creditLimit) {
        this(number, owner, initialBalance, creditLimit, false, false);
    }

    private CreditAccount(
            AccountNumber number,
            String owner,
            double balance,
            double creditLimit,
            boolean closed,
            boolean restoring) {
        super(number, owner, balance, closed, restoring);

        if (creditLimit < 0) {
            throw new IllegalArgumentException("Кредитный лимит не может быть отрицательным");
        }
        this.creditLimit = creditLimit;
    }

    public static CreditAccount restore(
            AccountNumber number,
            String owner,
            double balance,
            double creditLimit,
            boolean closed) {
        return new CreditAccount(number, owner, balance, creditLimit, closed, true);
    }

    @Override
    protected double getAvailableAmount() {
        // свои деньги плюс неиспользованный кредитный лимит
        return Math.max(0, getBalance() + creditLimit);
    }

    public double getCreditLimit() {
        return creditLimit;
    }
}
