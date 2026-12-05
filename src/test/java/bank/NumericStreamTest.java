package bank;

import bank.domain.*;
import bank.ports.*;

import org.junit.jupiter.api.Test;

import java.util.Optional;
import java.util.OptionalDouble;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Этап 7: sum / average / max на числовых stream.
 */
class NumericStreamTest {

    @Test
    void totalBalanceSumsAllAccounts() {
        BankService bank = bankWith(
                debit("1111111111", 1_000),
                debit("2222222222", 2_000),
                debit("3333333333", 3_000));

        assertEquals(6_000, bank.totalBalance(), 0.0001);
    }

    @Test
    void totalBalanceOfEmptyRepositoryIsZero() {
        assertEquals(0, bankWith().totalBalance(), 0.0001);
    }

    @Test
    void averageBalanceOfEmptyRepositoryIsEmpty() {
        assertTrue(bankWith().averageBalance().isEmpty());
    }

    @Test
    void averageBalanceIsComputedCorrectly() {
        BankService bank = bankWith(
                debit("1111111111", 1_000),
                debit("2222222222", 2_000),
                debit("3333333333", 3_000));

        OptionalDouble average = bank.averageBalance();

        assertAll(
                () -> assertTrue(average.isPresent()),
                () -> assertEquals(2_000, average.getAsDouble(), 0.0001)
        );
    }

    @Test
    void richestAccountReturnsMaximum() {
        BankService bank = bankWith(
                debit("1111111111", 1_000),
                debit("2222222222", 5_000),
                debit("3333333333", 3_000));

        Optional<BankAccount> richest = bank.richestAccount();

        assertAll(
                () -> assertTrue(richest.isPresent()),
                () -> assertEquals("2222222222", richest.orElseThrow().getNumber().value())
        );
    }

    @Test
    void richestAccountOfEmptyRepositoryIsEmpty() {
        assertTrue(bankWith().richestAccount().isEmpty());
    }

    private BankService bankWith(BankAccount... values) {
        Repository<AccountNumber, BankAccount> accounts = new InMemoryRepository<>();
        TransferService transfers = new TransferService(
                new NoCommission(),
                new FakeNotificationService(),
                new BlockedAccountRegistry(),
                new TransactionJournal()
        );
        BankService bank = new BankService(accounts, transfers);
        for (BankAccount value : values) {
            bank.openAccount(value);
        }
        return bank;
    }

    private DebitAccount debit(String number, double balance) {
        return new DebitAccount(new AccountNumber(number), "Владелец", balance);
    }
}
