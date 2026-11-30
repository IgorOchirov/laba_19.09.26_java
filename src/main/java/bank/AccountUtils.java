package bank;

import java.util.List;

public final class AccountUtils {

    private AccountUtils() {
    }

    public static double totalBalance(List<? extends BankAccount> accounts) {
        double total = 0;
        for (BankAccount account : accounts) {
            total += account.getBalance();
        }
        return total;
    }

    public static void addDemoDebitAccounts(List<? super DebitAccount> target) {
        target.add(new DebitAccount(new AccountNumber("5555555555"), "Ivan", 1_000));
        target.add(new DebitAccount(new AccountNumber("6666666666"), "Petr", 2_000));
    }

    public static <T extends BankAccount> T richest(List<T> accounts) {
        if (accounts == null || accounts.isEmpty()) {
            throw new IllegalArgumentException("Account list must not be empty");
        }

        T richest = accounts.get(0);
        for (T account : accounts) {
            if (account.getBalance() > richest.getBalance()) {
                richest = account;
            }
        }
        return richest;
    }
}
