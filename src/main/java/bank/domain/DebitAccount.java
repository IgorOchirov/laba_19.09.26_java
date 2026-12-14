package bank.domain;

public class DebitAccount extends BankAccount {

    public DebitAccount(AccountNumber number, String owner, double initialBalance) {
        super(number, owner, initialBalance);
    }

    private DebitAccount(
            AccountNumber number,
            String owner,
            double balance,
            boolean closed,
            boolean restoring) {
        super(number, owner, balance, closed, restoring);
    }

    public static DebitAccount restore(
            AccountNumber number,
            String owner,
            double balance,
            boolean closed) {
        return new DebitAccount(number, owner, balance, closed, true);
    }

    @Override
    protected double getAvailableAmount() {
        return getBalance();
    }
}
