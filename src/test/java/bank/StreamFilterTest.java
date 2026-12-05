package bank;

import bank.domain.*;
import bank.ports.*;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Этап 2: фильтрация через stream().filter(...).toList().
 */
class StreamFilterTest {

    private Repository<AccountNumber, BankAccount> accounts;
    private BankService bank;

    @BeforeEach
    void setUp() {
        accounts = new InMemoryRepository<>();
        bank = new BankService(accounts, transferService());
        bank.openAccount(new DebitAccount(new AccountNumber("1111111111"), "Иванов", 150_000));
        bank.openAccount(new DebitAccount(new AccountNumber("2222222222"), "Петров", 50_000));
        bank.openAccount(new CreditAccount(new AccountNumber("3333333333"), "Сидоров", 200_000, 10_000));
        bank.openAccount(new SavingsAccount(new AccountNumber("4444444444"), "Смирнов", 30_000, 1_000));
    }

    @Test
    void findRichAccountsReturnsNoMatches() {
        assertTrue(bank.findRichAccounts(1_000_000).isEmpty());
    }

    @Test
    void findRichAccountsReturnsSingleMatch() {
        assertEquals(List.of("3333333333"),
                sortedNumbers(bank.findRichAccounts(180_000)));
    }

    @Test
    void findRichAccountsReturnsSeveralMatches() {
        assertEquals(List.of("1111111111", "3333333333"),
                sortedNumbers(bank.findRichAccounts(100_000)));
    }

    @Test
    void findDebitAccountsReturnsOnlyDebitAccounts() {
        List<BankAccount> debitAccounts = bank.findDebitAccounts();

        assertAll(
                () -> assertEquals(2, debitAccounts.size()),
                () -> assertEquals(List.of("1111111111", "2222222222"), sortedNumbers(debitAccounts))
        );
    }

    @Test
    void findAccountsByOwnerMatchesExactly() {
        assertAll(
                () -> assertEquals(List.of("2222222222"),
                        numbers(bank.findAccountsByOwner("Петров"))),
                () -> assertTrue(bank.findAccountsByOwner("Нет такого").isEmpty())
        );
    }

    @Test
    void emptyRepositoryProducesEmptyLists() {
        BankService emptyBank = new BankService(new InMemoryRepository<>(), transferService());

        assertAll(
                () -> assertTrue(emptyBank.findRichAccounts(0).isEmpty()),
                () -> assertTrue(emptyBank.findDebitAccounts().isEmpty()),
                () -> assertTrue(emptyBank.findAccountsByOwner("Иванов").isEmpty())
        );
    }

    @Test
    void sourceOrderIsPreserved() {
        List<String> expected = new ArrayList<>();
        for (BankAccount account : accounts.findAll()) {
            if (account.getBalance() >= 100_000) {
                expected.add(account.getNumber().value());
            }
        }

        assertEquals(expected, numbers(bank.findRichAccounts(100_000)));
    }

    @Test
    void sourceRepositoryIsNotChanged() {
        List<String> before = sortedNumbers(accounts.findAll());

        bank.findRichAccounts(0);
        bank.findDebitAccounts();
        bank.findAccountsByOwner("Иванов");

        assertAll(
                () -> assertEquals(4, accounts.size()),
                () -> assertEquals(before, sortedNumbers(accounts.findAll()))
        );
    }

    private TransferService transferService() {
        return new TransferService(
                new NoCommission(),
                new FakeNotificationService(),
                new BlockedAccountRegistry(),
                new TransactionJournal()
        );
    }

    private List<String> numbers(List<BankAccount> accounts) {
        List<String> numbers = new ArrayList<>();
        for (BankAccount account : accounts) {
            numbers.add(account.getNumber().value());
        }
        return numbers;
    }

    private List<String> sortedNumbers(List<BankAccount> accounts) {
        List<String> numbers = numbers(accounts);
        Collections.sort(numbers);
        return numbers;
    }
}
