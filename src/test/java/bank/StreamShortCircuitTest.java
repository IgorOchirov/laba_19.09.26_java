package bank;

import bank.domain.*;
import bank.ports.*;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Этап 5: эксперимент доказывает, что short-circuit операции
 * прекращают обход, как только результат уже известен.
 */
class StreamShortCircuitTest {

    @Test
    void anyMatchStopsAfterFirstMatch() {
        int[] calls = {0};

        boolean found = accounts().stream().anyMatch(account -> {
            calls[0]++;
            return account.getNumber().value().equals("2222222222");
        });

        assertAll(
                () -> assertTrue(found),
                () -> assertEquals(2, calls[0], "anyMatch должен остановиться на втором элементе")
        );
    }

    @Test
    void allMatchStopsAfterFirstMismatch() {
        int[] calls = {0};

        boolean allRich = accounts().stream().allMatch(account -> {
            calls[0]++;
            return account.getBalance() >= 100_000;
        });

        assertAll(
                () -> assertFalse(allRich),
                () -> assertEquals(1, calls[0], "allMatch должен остановиться на первом несовпадении")
        );
    }

    @Test
    void noneMatchStopsAfterFirstMatch() {
        int[] calls = {0};

        boolean noneCredit = accounts().stream().noneMatch(account -> {
            calls[0]++;
            return account instanceof CreditAccount;
        });

        assertAll(
                () -> assertFalse(noneCredit),
                () -> assertEquals(3, calls[0], "noneMatch должен остановиться на первом совпадении")
        );
    }

    private List<BankAccount> accounts() {
        return List.of(
                new DebitAccount(new AccountNumber("1111111111"), "Иванов", 50_000),
                new DebitAccount(new AccountNumber("2222222222"), "Петров", 150_000),
                new CreditAccount(new AccountNumber("3333333333"), "Сидоров", 200_000, 10_000),
                new DebitAccount(new AccountNumber("4444444444"), "Смирнов", 10_000)
        );
    }
}
