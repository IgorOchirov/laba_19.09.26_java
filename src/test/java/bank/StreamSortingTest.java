package bank;

import bank.domain.*;
import bank.ports.*;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Этап 4: sorted создаёт новый список и не меняет порядок в repository.
 */
class StreamSortingTest {

    private Repository<AccountNumber, BankAccount> accounts;
    private BankService bank;

    @BeforeEach
    void setUp() {
        accounts = new InMemoryRepository<>();
        bank = new BankService(accounts, transferService());
        bank.openAccount(new DebitAccount(new AccountNumber("3000000003"), "Петров", 150_000));
        bank.openAccount(new DebitAccount(new AccountNumber("2000000002"), "Иванов", 50_000));
        bank.openAccount(new CreditAccount(new AccountNumber("9000000009"), "Сидоров", 200_000, 10_000));
        bank.openAccount(new SavingsAccount(new AccountNumber("4000000004"), "Иванов", 25_000, 1_000));
    }

    @Test
    void richestFirstSortsByBalanceDescending() {
        assertEquals(List.of("9000000009", "3000000003", "2000000002", "4000000004"),
                numbers(bank.richestFirst()));
    }

    @Test
    void sortsByNumber() {
        assertEquals(List.of("2000000002", "3000000003", "4000000004", "9000000009"),
                numbers(bank.sortedByNumber()));
    }

    @Test
    void sortsByTypeThenBalance() {
        assertEquals(List.of("9000000009", "2000000002", "3000000003", "4000000004"),
                numbers(bank.sortedByTypeThenBalance()));
    }

    @Test
    void sortsByOwnerThenNumber() {
        assertEquals(List.of("2000000002", "4000000004", "3000000003", "9000000009"),
                numbers(bank.sortedByOwnerThenNumber()));
    }

    @Test
    void sortingDoesNotChangeRepositoryOrder() {
        List<String> before = numbers(accounts.findAll());

        bank.richestFirst();
        bank.sortedByNumber();
        bank.sortedByTypeThenBalance();
        bank.sortedByOwnerThenNumber();

        assertAll(
                () -> assertEquals(4, accounts.size()),
                () -> assertEquals(before, numbers(accounts.findAll()))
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
}
