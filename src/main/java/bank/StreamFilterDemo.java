package bank;

import bank.domain.*;
import bank.ports.*;

import java.util.ArrayList;
import java.util.List;

/**
 * Этап 1: один и тот же запрос — ручной цикл и Stream API.
 */
public final class StreamFilterDemo {

    private StreamFilterDemo() {
    }

    public static List<BankAccount> richWithLoop(List<BankAccount> accounts) {
        List<BankAccount> result = new ArrayList<>();
        for (BankAccount account : accounts) {
            if (account.getBalance() >= 100_000) {
                result.add(account);
            }
        }
        return result;
    }

    public static List<BankAccount> richWithStream(List<BankAccount> accounts) {
        return accounts.stream()
                .filter(account -> account.getBalance() >= 100_000)
                .toList();
    }

    public static void main(String[] args) {
        List<BankAccount> accounts = List.of(
                new DebitAccount(new AccountNumber("1111111111"), "Иванов", 150_000),
                new DebitAccount(new AccountNumber("2222222222"), "Петров", 50_000),
                new CreditAccount(new AccountNumber("3333333333"), "Сидоров", 200_000, 10_000)
        );

        System.out.println("Цикл: " + richWithLoop(accounts));
        System.out.println("Stream: " + richWithStream(accounts));
    }
}
