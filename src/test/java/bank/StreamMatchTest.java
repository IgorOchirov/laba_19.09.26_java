package bank;

import bank.domain.*;
import bank.ports.*;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Этап 5: anyMatch / allMatch / noneMatch.
 */
class StreamMatchTest {

    @Test
    void hasBlockedAccountsIsTrueWhenAtLeastOneIsBlocked() {
        BlockedAccountRegistry blocked = new BlockedAccountRegistry();
        BankService bank = bankWith(blocked,
                debit("1111111111", 1_000),
                debit("2222222222", 2_000));
        blocked.block(new AccountNumber("2222222222"));

        assertTrue(bank.hasBlockedAccounts());
    }

    @Test
    void hasBlockedAccountsIsFalseWhenNoneIsBlocked() {
        BankService bank = bankWith(new BlockedAccountRegistry(),
                debit("1111111111", 1_000),
                debit("2222222222", 2_000));

        assertFalse(bank.hasBlockedAccounts());
    }

    @Test
    void allAccountsPositiveReflectsEveryAccount() {
        BankService positive = bankWith(new BlockedAccountRegistry(),
                debit("1111111111", 1_000),
                debit("2222222222", 2_000));
        BankService withZero = bankWith(new BlockedAccountRegistry(),
                debit("1111111111", 1_000),
                debit("2222222222", 0));

        assertAll(
                () -> assertTrue(positive.allAccountsPositive()),
                () -> assertFalse(withZero.allAccountsPositive())
        );
    }

    @Test
    void noCreditAccountsDetectsCreditAccounts() {
        BankService onlyDebit = bankWith(new BlockedAccountRegistry(),
                debit("1111111111", 1_000));
        BankService withCredit = bankWith(new BlockedAccountRegistry(),
                debit("1111111111", 1_000),
                new CreditAccount(new AccountNumber("3333333333"), "Сидоров", 5_000, 10_000));

        assertAll(
                () -> assertTrue(onlyDebit.noCreditAccounts()),
                () -> assertFalse(withCredit.noCreditAccounts())
        );
    }

    @Test
    void emptyRepositoryUsesVacuousTruth() {
        BankService empty = bankWith(new BlockedAccountRegistry());

        assertAll(
                () -> assertFalse(empty.hasBlockedAccounts()),
                () -> assertTrue(empty.allAccountsPositive()),
                () -> assertTrue(empty.noCreditAccounts())
        );
    }

    private BankService bankWith(
            BlockedAccountRegistry blocked,
            BankAccount... values) {
        Repository<AccountNumber, BankAccount> accounts = new InMemoryRepository<>();
        TransferService transfers = new TransferService(
                new NoCommission(),
                new FakeNotificationService(),
                blocked,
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
