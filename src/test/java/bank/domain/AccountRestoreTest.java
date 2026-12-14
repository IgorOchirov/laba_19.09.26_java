package bank.domain;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Восстановление счетов из БД не должно терять тип, отрицательный баланс
 * кредитного счёта и признак закрытия.
 */
class AccountRestoreTest {

    @Test
    void creditAccountCanBeRestoredWithNegativeBalance() {
        CreditAccount account = CreditAccount.restore(
                new AccountNumber("7000000001"), "Credit", -4_000, 5_000, false);

        assertAll(
                () -> assertEquals(-4_000, account.getBalance(), 0.0001),
                () -> assertEquals(5_000, account.getCreditLimit(), 0.0001)
        );

        account.withdraw(1_000);
        assertEquals(-5_000, account.getBalance(), 0.0001);
        assertThrows(InsufficientFundsException.class, () -> account.withdraw(1));
    }

    @Test
    void closedAccountRejectsNewOperations() {
        DebitAccount account = DebitAccount.restore(
                new AccountNumber("7000000002"), "Closed", 100, true);

        assertAll(
                () -> assertTrue(account.isClosed()),
                () -> assertThrows(IllegalStateException.class, () -> account.deposit(1)),
                () -> assertThrows(IllegalStateException.class, () -> account.withdraw(1))
        );
    }

    @Test
    void savingsAccountKeepsMinimumBalanceAndClosedFlag() {
        SavingsAccount account = SavingsAccount.restore(
                new AccountNumber("7000000003"), "Savings", 1_500, 1_000, true);

        assertAll(
                () -> assertTrue(account.isClosed()),
                () -> assertEquals(1_500, account.getBalance(), 0.0001),
                () -> assertEquals(1_000, account.getMinimumBalance(), 0.0001)
        );
    }
}
