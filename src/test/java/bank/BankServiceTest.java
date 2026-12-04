package bank;

import org.junit.jupiter.api.Test;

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
