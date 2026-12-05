package bank;

import bank.domain.*;
import bank.ports.*;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Этап 5: сортировка передаётся как поведение (Comparator),
 * исходное хранилище банка при этом не меняется.
 */
class AccountSortingTest {

    private Repository<AccountNumber, BankAccount> accounts;
    private BankService bank;

    @BeforeEach
    void setUp() {
        accounts = new InMemoryRepository<>();
        TransferService transfers = new TransferService(
                new NoCommission(),
                new FakeNotificationService(),
                new BlockedAccountRegistry(),
                new TransactionJournal()
        );
        bank = new BankService(accounts, transfers);

        bank.openAccount(new DebitAccount(new AccountNumber("3000000003"), "Иванов", 150_000));
        bank.openAccount(new DebitAccount(new AccountNumber("2000000002"), "Петров", 50_000));
        bank.openAccount(new CreditAccount(new AccountNumber("9000000009"), "Сидоров", 200_000, 10_000));
        bank.openAccount(new SavingsAccount(new AccountNumber("4000000004"), "Смирнов", 25_000, 1_000));
    }

    @Test
    void sortsByBalanceAscending() {
        Comparator<BankAccount> byBalance =
                Comparator.comparingDouble(BankAccount::getBalance);

        assertEquals(List.of("4000000004", "2000000002", "3000000003", "9000000009"),
                numbers(bank.sortedAccounts(byBalance)));
    }

    @Test
    void sortsByBalanceDescending() {
        Comparator<BankAccount> byBalance =
                Comparator.comparingDouble(BankAccount::getBalance);
        Comparator<BankAccount> byBalanceDesc = byBalance.reversed();

        assertEquals(List.of("9000000009", "3000000003", "2000000002", "4000000004"),
                numbers(bank.sortedAccounts(byBalanceDesc)));
    }

    @Test
    void sortsByAccountNumber() {
        Comparator<BankAccount> byNumber =
                Comparator.comparing(account -> account.getId().value());

        assertEquals(List.of("2000000002", "3000000003", "4000000004", "9000000009"),
                numbers(bank.sortedAccounts(byNumber)));
    }

    @Test
    void sortsByTypeThenBalance() {
        Comparator<BankAccount> byTypeThenBalance =
                Comparator
                        .comparing((BankAccount account) -> account.getClass().getSimpleName())
                        .thenComparingDouble(BankAccount::getBalance);

        assertEquals(List.of("9000000009", "2000000002", "3000000003", "4000000004"),
                numbers(bank.sortedAccounts(byTypeThenBalance)));
    }

    @Test
    void sortingDoesNotChangeInternalStorage() {
        List<String> before = numbersInStorage();

        List<BankAccount> sorted = bank.sortedAccounts(
                Comparator.comparingDouble(BankAccount::getBalance));
        sorted.clear();

        assertAll(
                () -> assertEquals(before, numbersInStorage()),
                () -> assertEquals(4, accounts.size())
        );
    }

    private List<String> numbersInStorage() {
        List<String> numbers = new ArrayList<>();
        for (BankAccount account : accounts.findAll()) {
            numbers.add(account.getNumber().value());
        }
        Collections.sort(numbers);
        return numbers;
    }

    private List<String> numbers(List<BankAccount> accounts) {
        List<String> numbers = new ArrayList<>();
        for (BankAccount account : accounts) {
            numbers.add(account.getNumber().value());
        }
        return numbers;
    }
}
