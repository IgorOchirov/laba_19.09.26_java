package bank;

import bank.domain.*;
import bank.ports.*;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BankServiceTest {

    @Test
    void openAccountThenFindIt() {
        Repository<AccountNumber, BankAccount> accounts = new InMemoryRepository<>();
        BankService bank = bankService(accounts);
        AccountNumber number = new AccountNumber("1111111111");
        BankAccount account = new DebitAccount(number, "Ivan", 1_000);

        bank.openAccount(account);

        assertSame(account, bank.findAccount(number));
    }

    @Test
    void openNullAccountThrowsException() {
        BankService bank = bankService(new InMemoryRepository<>());

        assertThrows(IllegalArgumentException.class, () -> bank.openAccount(null));
    }

    @Test
    void savingSameIdAgainReplacesAccount() {
        Repository<AccountNumber, BankAccount> accounts = new InMemoryRepository<>();
        BankService bank = bankService(accounts);
        AccountNumber number = new AccountNumber("1111111111");
        BankAccount first = new DebitAccount(number, "Ivan", 1_000);
        BankAccount second = new DebitAccount(number, "Petr", 5_000);

        bank.openAccount(first);
        bank.openAccount(second);

        assertAll(
                () -> assertEquals(1, accounts.size()),
                () -> assertSame(second, bank.findAccount(number))
        );
    }

    @Test
    void closeAccountRemovesIt() {
        Repository<AccountNumber, BankAccount> accounts = new InMemoryRepository<>();
        BankService bank = bankService(accounts);
        AccountNumber number = new AccountNumber("1111111111");
        bank.openAccount(new DebitAccount(number, "Ivan", 1_000));

        boolean closed = bank.closeAccount(number);

        assertAll(
                () -> assertTrue(closed),
                () -> assertNull(bank.findAccount(number)),
                () -> assertFalse(accounts.existsById(number))
        );
    }

    @Test
    void findUnknownAccountReturnsNull() {
        BankService bank = bankService(new InMemoryRepository<>());

        assertNull(bank.findAccount(new AccountNumber("9999999999")));
    }

    @Test
    void transferByAccountNumbersMovesMoney() {
        Repository<AccountNumber, BankAccount> accounts = new InMemoryRepository<>();
        BankService bank = bankService(accounts);
        AccountNumber fromNumber = new AccountNumber("1111111111");
        AccountNumber toNumber = new AccountNumber("2222222222");
        bank.openAccount(new DebitAccount(fromNumber, "Ivan", 10_000));
        bank.openAccount(new DebitAccount(toNumber, "Petr", 2_000));

        bank.transfer(fromNumber, toNumber, 5_000);

        assertAll(
                () -> assertEquals(5_000, bank.findAccount(fromNumber).getBalance(), 0.0001),
                () -> assertEquals(7_000, bank.findAccount(toNumber).getBalance(), 0.0001)
        );
    }

    @Test
    void transferWithMissingSenderThrowsAndChangesNothing() {
        Repository<AccountNumber, BankAccount> accounts = new InMemoryRepository<>();
        BankService bank = bankService(accounts);
        AccountNumber toNumber = new AccountNumber("2222222222");
        bank.openAccount(new DebitAccount(toNumber, "Petr", 2_000));

        assertAll(
                () -> assertThrows(IllegalArgumentException.class,
                        () -> bank.transfer(new AccountNumber("9999999999"), toNumber, 1_000)),
                () -> assertEquals(2_000, bank.findAccount(toNumber).getBalance(), 0.0001)
        );
    }

    @Test
    void transferWithMissingRecipientThrowsAndChangesNothing() {
        Repository<AccountNumber, BankAccount> accounts = new InMemoryRepository<>();
        BankService bank = bankService(accounts);
        AccountNumber fromNumber = new AccountNumber("1111111111");
        bank.openAccount(new DebitAccount(fromNumber, "Ivan", 10_000));

        assertAll(
                () -> assertThrows(IllegalArgumentException.class,
                        () -> bank.transfer(fromNumber, new AccountNumber("9999999999"), 1_000)),
                () -> assertEquals(10_000, bank.findAccount(fromNumber).getBalance(), 0.0001)
        );
    }

    @Test
    void transferFromBlockedSenderThrowsAndChangesNothing() {
        Repository<AccountNumber, BankAccount> accounts = new InMemoryRepository<>();
        BlockedAccountRegistry blocked = new BlockedAccountRegistry();
        FakeNotificationService notifications = new FakeNotificationService();
        TransferService transfers = new TransferService(
                new NoCommission(), notifications, blocked, new TransactionJournal());
        BankService bank = new BankService(accounts, transfers);
        AccountNumber fromNumber = new AccountNumber("1111111111");
        AccountNumber toNumber = new AccountNumber("2222222222");
        bank.openAccount(new DebitAccount(fromNumber, "Ivan", 10_000));
        bank.openAccount(new DebitAccount(toNumber, "Petr", 2_000));
        blocked.block(fromNumber);

        assertAll(
                () -> assertThrows(IllegalStateException.class,
                        () -> bank.transfer(fromNumber, toNumber, 1_000)),
                () -> assertEquals(10_000, bank.findAccount(fromNumber).getBalance(), 0.0001),
                () -> assertEquals(2_000, bank.findAccount(toNumber).getBalance(), 0.0001),
                () -> assertEquals(0, notifications.getNotificationCount())
        );
    }

    @Test
    void transferWithoutEnoughMoneyThrowsAndChangesNothing() {
        Repository<AccountNumber, BankAccount> accounts = new InMemoryRepository<>();
        BankService bank = bankService(accounts);
        AccountNumber fromNumber = new AccountNumber("1111111111");
        AccountNumber toNumber = new AccountNumber("2222222222");
        bank.openAccount(new DebitAccount(fromNumber, "Ivan", 1_000));
        bank.openAccount(new DebitAccount(toNumber, "Petr", 2_000));

        assertAll(
                () -> assertThrows(InsufficientFundsException.class,
                        () -> bank.transfer(fromNumber, toNumber, 5_000)),
                () -> assertEquals(1_000, bank.findAccount(fromNumber).getBalance(), 0.0001),
                () -> assertEquals(2_000, bank.findAccount(toNumber).getBalance(), 0.0001)
        );
    }

    @Test
    void findAccountsReturnsOnlyMatchingAccounts() {
        Repository<AccountNumber, BankAccount> accounts = new InMemoryRepository<>();
        BankService bank = bankService(accounts);
        bank.openAccount(new DebitAccount(new AccountNumber("1111111111"), "Ivan", 10_000));
        bank.openAccount(new DebitAccount(new AccountNumber("2222222222"), "Petr", 1_000));
        bank.openAccount(new DebitAccount(new AccountNumber("3333333333"), "Sidor", 7_000));

        List<BankAccount> found = bank.findAccounts(account -> account.getBalance() >= 5_000);

        assertAll(
                () -> assertEquals(2, found.size()),
                () -> assertEquals("1111111111", found.get(0).getNumber().value()),
                () -> assertEquals("3333333333", found.get(1).getNumber().value())
        );
    }

    @Test
    void findAccountsReturnsNewListInsteadOfInternalStorage() {
        Repository<AccountNumber, BankAccount> accounts = new InMemoryRepository<>();
        BankService bank = bankService(accounts);
        bank.openAccount(new DebitAccount(new AccountNumber("1111111111"), "Ivan", 10_000));
        bank.openAccount(new DebitAccount(new AccountNumber("2222222222"), "Petr", 1_000));

        List<BankAccount> found = bank.findAccounts(account -> true);
        found.clear();

        assertAll(
                () -> assertEquals(2, accounts.size()),
                () -> assertEquals(2, bank.findAccounts(account -> true).size())
        );
    }

    private BankService bankService(Repository<AccountNumber, BankAccount> accounts) {
        TransferService transferService = new TransferService(
                new NoCommission(),
                new FakeNotificationService(),
                new BlockedAccountRegistry(),
                new TransactionJournal()
        );
        return new BankService(accounts, transferService);
    }
}
