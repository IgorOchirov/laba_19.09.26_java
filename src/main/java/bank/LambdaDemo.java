package bank;

import bank.domain.*;
import bank.ports.*;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Этап 1: один и тот же компаратор, записанный тремя способами —
 * анонимный класс, lambda и фабричный метод с method reference.
 */
public final class LambdaDemo {

    private LambdaDemo() {
    }

    // Вариант 1: анонимный класс.
    public static Comparator<BankAccount> anonymousByBalance() {
        return new Comparator<BankAccount>() {
            @Override
            public int compare(BankAccount first, BankAccount second) {
                return Double.compare(first.getBalance(), second.getBalance());
            }
        };
    }

    // Вариант 2: эквивалентная lambda.
    public static Comparator<BankAccount> lambdaByBalance() {
        return (first, second) -> Double.compare(first.getBalance(), second.getBalance());
    }

    // Вариант 3: фабричный метод Comparator + method reference.
    public static Comparator<BankAccount> methodReferenceByBalance() {
        return Comparator.comparingDouble(BankAccount::getBalance);
    }

    public static void main(String[] args) {
        List<BankAccount> accounts = new ArrayList<>();
        accounts.add(new DebitAccount(new AccountNumber("1111111111"), "Иванов", 5_000));
        accounts.add(new DebitAccount(new AccountNumber("2222222222"), "Петров", 1_000));
        accounts.add(new DebitAccount(new AccountNumber("3333333333"), "Сидоров", 10_000));

        System.out.println("Анонимный класс:");
        printSorted(accounts, anonymousByBalance());

        System.out.println("Lambda:");
        printSorted(accounts, lambdaByBalance());

        System.out.println("Comparator.comparingDouble + method reference:");
        printSorted(accounts, methodReferenceByBalance());
    }

    private static void printSorted(
            List<BankAccount> accounts,
            Comparator<BankAccount> comparator) {
        List<BankAccount> copy = new ArrayList<>(accounts);
        copy.sort(comparator);
        for (BankAccount account : copy) {
            System.out.println("  " + account.getNumber().value() + " : " + account.getBalance());
        }
    }
}
