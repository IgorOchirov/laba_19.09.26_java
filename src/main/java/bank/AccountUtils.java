package bank;

import bank.domain.*;
import bank.ports.*;

import java.util.Comparator;
import java.util.List;

public final class AccountUtils {

    private AccountUtils() {
    }

    public static double totalBalance(List<? extends BankAccount> accounts) {
        return accounts.stream()
                .mapToDouble(BankAccount::getBalance)
                .sum();
    }

    public static void addDemoDebitAccounts(List<? super DebitAccount> target) {
        target.add(new DebitAccount(new AccountNumber("5555555555"), "Ivan", 1_000));
        target.add(new DebitAccount(new AccountNumber("6666666666"), "Petr", 2_000));
    }

    public static <T extends BankAccount> T richest(List<T> accounts) {
        if (accounts == null || accounts.isEmpty()) {
            throw new IllegalArgumentException("Account list must not be empty");
        }

        return accounts.stream()
                .max(Comparator.comparingDouble(BankAccount::getBalance))
                .orElseThrow(() -> new IllegalArgumentException("Account list must not be empty"));
    }
}

