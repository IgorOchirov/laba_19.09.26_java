package bank;

import bank.domain.*;
import bank.ports.*;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AccountUtilsTest {

    @Test
    void totalBalanceWorksWithDifferentAccountLists() {
        List<BankAccount> accounts = List.of(
                new DebitAccount(new AccountNumber("1111111111"), "Ivan", 1_000)
        );
        List<DebitAccount> debitAccounts = List.of(
                new DebitAccount(new AccountNumber("2222222222"), "Petr", 2_000)
        );
        List<SavingsAccount> savingsAccounts = List.of(
                new SavingsAccount(new AccountNumber("3333333333"), "Anna", 3_000, 500)
        );
        List<CreditAccount> creditAccounts = List.of(
                new CreditAccount(new AccountNumber("4444444444"), "Oleg", 4_000, 10_000)
        );

        assertAll(
                () -> assertEquals(1_000, AccountUtils.totalBalance(accounts), 0.0001),
                () -> assertEquals(2_000, AccountUtils.totalBalance(debitAccounts), 0.0001),
                () -> assertEquals(3_000, AccountUtils.totalBalance(savingsAccounts), 0.0001),
                () -> assertEquals(4_000, AccountUtils.totalBalance(creditAccounts), 0.0001)
        );
    }

    @Test
    void totalBalanceSumsAllAccounts() {
        List<BankAccount> accounts = List.of(
                new DebitAccount(new AccountNumber("1111111111"), "Ivan", 1_000),
                new SavingsAccount(new AccountNumber("2222222222"), "Petr", 2_000, 500),
                new CreditAccount(new AccountNumber("3333333333"), "Anna", 3_000, 5_000)
        );

        assertEquals(6_000, AccountUtils.totalBalance(accounts), 0.0001);
    }

    @Test
    void totalBalanceOfEmptyListIsZero() {
        assertEquals(0, AccountUtils.totalBalance(List.<BankAccount>of()), 0.0001);
    }

    @Test
    void addDemoDebitAccountsWorksWithDebitAccountList() {
        List<DebitAccount> target = new ArrayList<>();

        AccountUtils.addDemoDebitAccounts(target);

        assertDemoAccounts(target);
    }

    @Test
    void addDemoDebitAccountsWorksWithBankAccountList() {
        List<BankAccount> target = new ArrayList<>();

        AccountUtils.addDemoDebitAccounts(target);

        assertDemoAccounts(target);
    }

    @Test
    void addDemoDebitAccountsWorksWithObjectList() {
        List<Object> target = new ArrayList<>();

        AccountUtils.addDemoDebitAccounts(target);

        assertDemoAccounts(target);
    }

    @Test
    void richestKeepsConcreteAccountType() {
        DebitAccount first = new DebitAccount(new AccountNumber("7777777777"), "Ivan", 1_000);
        DebitAccount second = new DebitAccount(new AccountNumber("8888888888"), "Petr", 5_000);
        List<DebitAccount> values = List.of(first, second);

        DebitAccount richest = AccountUtils.richest(values);

        assertSame(second, richest);
    }

    @Test
    void richestRejectsEmptyList() {
        List<DebitAccount> values = List.of();

        assertThrows(IllegalArgumentException.class, () -> AccountUtils.richest(values));
    }

    @Test
    void richestReturnsSingleAccount() {
        DebitAccount account = new DebitAccount(new AccountNumber("7777777777"), "Ivan", 1_000);

        assertSame(account, AccountUtils.richest(List.of(account)));
    }

    @Test
    void richestReturnsFirstAccountWhenBalancesAreEqual() {
        DebitAccount first = new DebitAccount(new AccountNumber("7777777777"), "Ivan", 5_000);
        DebitAccount second = new DebitAccount(new AccountNumber("8888888888"), "Petr", 5_000);

        DebitAccount richest = AccountUtils.richest(List.of(first, second));

        assertSame(first, richest);
    }

    private void assertDemoAccounts(List<?> values) {
        assertEquals(2, values.size());
        for (Object value : values) {
            assertTrue(value instanceof DebitAccount);
        }

        Object first = values.get(0);
        assertEquals("Ivan", ((DebitAccount) first).getOwner());
    }
}
