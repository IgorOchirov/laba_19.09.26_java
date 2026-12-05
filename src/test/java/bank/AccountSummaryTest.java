package bank;

import bank.domain.*;
import bank.ports.*;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Этап 6: Function преобразует счета в AccountSummary и в строки.
 */
class AccountSummaryTest {

    @Test
    void mapsAccountsToSummaries() {
        Function<BankAccount, AccountSummary> toSummary =
                account -> new AccountSummary(
                        account.getId(),
                        account.getClass().getSimpleName(),
                        account.getBalance()
                );

        List<AccountSummary> summaries =
                CollectionFunctions.map(accounts(), toSummary);

        assertAll(
                () -> assertEquals(2, summaries.size()),
                () -> assertEquals(new AccountSummary(
                        new AccountNumber("1111111111"), "DebitAccount", 1_000), summaries.get(0)),
                () -> assertEquals(new AccountSummary(
                        new AccountNumber("2222222222"), "CreditAccount", 5_000), summaries.get(1))
        );
    }

    @Test
    void mapsAccountsToLabels() {
        Function<BankAccount, String> label =
                account -> account.getId() + " : " + account.getBalance();

        List<String> labels = CollectionFunctions.map(accounts(), label);

        assertEquals(List.of(
                "AccountNumber[value=1111111111] : 1000.0",
                "AccountNumber[value=2222222222] : 5000.0"
        ), labels);
    }

    @Test
    void mapReturnsNewListAndDoesNotChangeSource() {
        List<BankAccount> source = accounts();

        List<AccountSummary> summaries =
                CollectionFunctions.map(source, account -> new AccountSummary(
                        account.getId(),
                        account.getClass().getSimpleName(),
                        account.getBalance()));
        summaries.clear();

        assertAll(
                () -> assertNotSame(source, summaries),
                () -> assertEquals(2, source.size())
        );
    }

    @Test
    void mapsEmptyListToEmptyList() {
        List<BankAccount> empty = new ArrayList<>();

        assertTrue(CollectionFunctions.map(empty, account -> account.getBalance()).isEmpty());
    }

    private List<BankAccount> accounts() {
        List<BankAccount> accounts = new ArrayList<>();
        accounts.add(new DebitAccount(new AccountNumber("1111111111"), "Иванов", 1_000));
        accounts.add(new CreditAccount(new AccountNumber("2222222222"), "Сидоров", 5_000, 10_000));
        return accounts;
    }
}
