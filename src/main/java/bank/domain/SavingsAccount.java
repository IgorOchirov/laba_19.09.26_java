package bank.domain;

public class SavingsAccount extends BankAccount {

    private final double minimumBalance;

    public SavingsAccount(AccountNumber number, String owner, double initialBalance, double minimumBalance) {
        this(number, owner, initialBalance, minimumBalance, false, false);
    }

    private SavingsAccount(
            AccountNumber number,
            String owner,
            double balance,
            double minimumBalance,
            boolean closed,
            boolean restoring) {
        super(number, owner, balance, closed, restoring);

        if (minimumBalance < 0) {
            throw new IllegalArgumentException("Минимальный остаток не может быть отрицательным");
        }
        this.minimumBalance = minimumBalance;
    }

    public static SavingsAccount restore(
            AccountNumber number,
            String owner,
            double balance,
            double minimumBalance,
            boolean closed) {
        return new SavingsAccount(
                number, owner, balance, minimumBalance, closed, true);
    }

    @Override
    protected double getAvailableAmount() {
        // минимальный остаток трогать нельзя
        return Math.max(0, getBalance() - minimumBalance);
    }

    public double getMinimumBalance() {
        return minimumBalance;
    }
}
