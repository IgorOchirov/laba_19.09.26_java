package bank;

import bank.domain.*;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Этап 6: фабрика создаёт нужный тип счёта через switch.
 */
class AccountFactoryTest {

    private final AccountFactory factory = new DefaultAccountFactory();
    private final AccountNumber number = new AccountNumber("1111111111");

    @Test
    void createsDebitAccount() {
        BankAccount account = factory.create(AccountType.DEBIT, number, "Иванов", 1_000);

        assertAll(
                () -> assertTrue(account instanceof DebitAccount),
                () -> assertEquals(number, account.getId()),
                () -> assertEquals("Иванов", account.getOwner()),
                () -> assertEquals(1_000, account.getBalance(), 0.0001)
        );
    }

    @Test
    void createsCreditAccountWithDefaultLimit() {
        CreditAccount account = (CreditAccount) factory.create(
                AccountType.CREDIT, number, "Сидоров", 5_000);

        assertAll(
                () -> assertEquals(5_000, account.getBalance(), 0.0001),
                () -> assertEquals(50_000, account.getCreditLimit(), 0.0001)
        );
    }

    @Test
    void createsSavingsAccountWithMinimumBalance() {
        SavingsAccount account = (SavingsAccount) factory.create(
                AccountType.SAVINGS, number, "Петров", 3_000);

        assertAll(
                () -> assertEquals(3_000, account.getBalance(), 0.0001),
                () -> assertEquals(1_000, account.getMinimumBalance(), 0.0001)
        );
    }

    @Test
    void rejectsNullType() {
        assertThrows(IllegalArgumentException.class, () ->
                factory.create(null, number, "Иванов", 1_000));
    }
}
