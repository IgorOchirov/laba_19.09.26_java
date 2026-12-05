package bank;

import bank.application.AccountLookupService;
import bank.domain.*;
import bank.ports.AccountDeleter;
import bank.ports.AccountQuery;
import bank.ports.AccountReader;
import bank.ports.AccountRepository;
import bank.ports.AccountWriter;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Этап 10: проверка ISP (узкие порты) и LSP (иерархия счетов).
 */
class IspLspTest {

    @Test
    void readOnlyClientNeedsOnlyAccountReader() {
        BankAccount account = new DebitAccount(
                new AccountNumber("1111111111"), "Иванов", 1_000);
        AccountReader readOnly = number -> Optional.of(account);

        AccountLookupService lookup = new AccountLookupService(readOnly);

        assertSame(account, lookup.byNumber(account.getId()).orElseThrow());
    }

    @Test
    void accountRepositoryIsComposedOfFocusedInterfaces() {
        List<Class<?>> interfaces = List.of(AccountRepository.class.getInterfaces());

        assertAll(
                () -> assertTrue(interfaces.contains(AccountReader.class)),
                () -> assertTrue(interfaces.contains(AccountWriter.class)),
                () -> assertTrue(interfaces.contains(AccountDeleter.class)),
                () -> assertTrue(interfaces.contains(AccountQuery.class))
        );
    }

    @Test
    void everyAccountTypeCanBeUsedAsBankAccount() {
        List<BankAccount> accounts = List.of(
                new DebitAccount(new AccountNumber("1111111111"), "Иванов", 1_000),
                new SavingsAccount(new AccountNumber("2222222222"), "Петров", 3_000, 1_000),
                new CreditAccount(new AccountNumber("3333333333"), "Сидоров", 1_000, 5_000)
        );

        for (BankAccount account : accounts) {
            double before = account.getBalance();
            account.deposit(1_000);
            account.withdraw(500);
            assertEquals(before + 500, account.getBalance(), 0.0001);
        }
    }

    @Test
    void withdrawHonoursBaseContractWithoutUnsupportedOperation() {
        assertAll(
                () -> assertDoesNotThrow(() -> {
                    BankAccount account = new DebitAccount(
                            new AccountNumber("1111111111"), "Иванов", 1_000);
                    account.deposit(100);
                    account.withdraw(50);
                }),
                () -> assertThrows(InsufficientFundsException.class, () ->
                        new DebitAccount(new AccountNumber("2222222222"), "Петров", 1_000)
                                .withdraw(1_001)),
                () -> assertThrows(InsufficientFundsException.class, () ->
                        new SavingsAccount(new AccountNumber("3333333333"), "Сидоров", 2_000, 500)
                                .withdraw(1_600))
        );
    }

    @Test
    void creditAccountKeepsItsDocumentedNegativeBalanceBehaviour() {
        CreditAccount account = new CreditAccount(
                new AccountNumber("4444444444"), "Смирнов", 1_000, 5_000);

        account.withdraw(5_000);

        assertEquals(-4_000, account.getBalance(), 0.0001);
    }
}
