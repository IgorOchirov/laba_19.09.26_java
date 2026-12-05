package bank;

import bank.domain.*;
import bank.ports.*;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CollectionFunctionsTest {

    @Test
    void keepsAccountsWithPositiveBalance() {
        Predicate<BankAccount> positiveBalance =
                account -> account.getBalance() > 0;

        List<BankAccount> result = CollectionFunctions.filter(accounts(), positiveBalance);

        assertAll(
                () -> assertEquals(3, result.size()),
                () -> assertEquals(List.of("1111111111", "3333333333", "4444444444"), numbers(result))
        );
    }

    @Test
    void keepsRichAccounts() {
        Predicate<BankAccount> rich =
                account -> account.getBalance() >= 100_000;

        List<BankAccount> result = CollectionFunctions.filter(accounts(), rich);

        assertEquals(List.of("1111111111", "3333333333"), numbers(result));
    }

    @Test
    void keepsOnlyDebitAccounts() {
        Predicate<BankAccount> debitOnly =
                DebitAccount.class::isInstance;

        List<BankAccount> result = CollectionFunctions.filter(accounts(), debitOnly);

        assertEquals(List.of("1111111111", "2222222222"), numbers(result));
    }

    @Test
    void returnsNewListAndDoesNotChangeSource() {
        List<BankAccount> source = accounts();
        Predicate<BankAccount> any = account -> true;

        List<BankAccount> result = CollectionFunctions.filter(source, any);
        result.clear();

        assertAll(
                () -> assertNotSame(source, result),
                () -> assertEquals(4, source.size())
        );
    }

    @Test
    void returnsEmptyListWhenNothingMatches() {
        Predicate<BankAccount> impossible = account -> false;

        assertTrue(CollectionFunctions.filter(accounts(), impossible).isEmpty());
    }

    private List<String> numbers(List<BankAccount> accounts) {
        List<String> numbers = new ArrayList<>();
        for (BankAccount account : accounts) {
            numbers.add(account.getNumber().value());
        }
        return numbers;
    }

    private List<BankAccount> accounts() {
        List<BankAccount> accounts = new ArrayList<>();
        accounts.add(new DebitAccount(new AccountNumber("1111111111"), "Иванов", 150_000));
        accounts.add(new DebitAccount(new AccountNumber("2222222222"), "Петров", 0));
        accounts.add(new CreditAccount(new AccountNumber("3333333333"), "Сидоров", 200_000, 50_000));
        accounts.add(new SavingsAccount(new AccountNumber("4444444444"), "Смирнов", 50_000, 1_000));
        return accounts;
    }
}
