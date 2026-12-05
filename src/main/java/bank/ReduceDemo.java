package bank;

import bank.domain.*;
import bank.ports.*;

import java.util.List;

/**
 * Этап 8: механизм свёртки — ручной цикл и reduce.
 */
public final class ReduceDemo {

    private ReduceDemo() {
    }

    public static double totalWithLoop(List<BankAccount> accounts) {
        double total = 0;
        for (BankAccount account : accounts) {
            total += account.getBalance();
        }
        return total;
    }

    public static double totalWithReduce(List<BankAccount> accounts) {
        return accounts.stream()
                .map(BankAccount::getBalance)
                .reduce(0.0, Double::sum);
    }

    public static void main(String[] args) {
        List<BankAccount> accounts = List.of(
                new DebitAccount(new AccountNumber("1111111111"), "Иванов", 1_000),
                new DebitAccount(new AccountNumber("2222222222"), "Петров", 2_000),
                new DebitAccount(new AccountNumber("3333333333"), "Сидоров", 3_000)
        );

        System.out.println("Цикл: " + totalWithLoop(accounts));
        System.out.println("Reduce: " + totalWithReduce(accounts));
    }
}
