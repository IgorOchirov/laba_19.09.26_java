package bank;

import bank.domain.*;
import bank.ports.*;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;

class CollectionUtilsTest {

    @Test
    void copiesDebitAccountsToBankAccountList() {
        List<DebitAccount> source = List.of(
                new DebitAccount(new AccountNumber("1111111111"), "Ivan", 1_000),
                new DebitAccount(new AccountNumber("2222222222"), "Petr", 2_000)
        );
        List<BankAccount> target = new ArrayList<>();

        CollectionUtils.copy(source, target);

        assertEquals(source, target);
    }

    @Test
    void copiesDebitAccountsToObjectList() {
        List<DebitAccount> source = List.of(
                new DebitAccount(new AccountNumber("1111111111"), "Ivan", 1_000),
                new DebitAccount(new AccountNumber("2222222222"), "Petr", 2_000)
        );
        List<Object> target = new ArrayList<>();

        CollectionUtils.copy(source, target);

        assertEquals(source, target);
    }

    @Test
    void copiesBankAccountsToBankAccountList() {
        List<BankAccount> source = List.of(
                new DebitAccount(new AccountNumber("1111111111"), "Ivan", 1_000),
                new SavingsAccount(new AccountNumber("2222222222"), "Petr", 2_000, 500)
        );
        List<BankAccount> target = new ArrayList<>();

        CollectionUtils.copy(source, target);

        assertEquals(source, target);
    }

    @Test
    void copyPreservesOrder() {
        List<DebitAccount> source = List.of(
                new DebitAccount(new AccountNumber("1111111111"), "Ivan", 1_000),
                new DebitAccount(new AccountNumber("2222222222"), "Petr", 2_000),
                new DebitAccount(new AccountNumber("3333333333"), "Anna", 3_000)
        );
        List<BankAccount> target = new ArrayList<>();

        CollectionUtils.copy(source, target);

        assertAll(
                () -> assertEquals("Ivan", target.get(0).getOwner()),
                () -> assertEquals("Petr", target.get(1).getOwner()),
                () -> assertEquals("Anna", target.get(2).getOwner())
        );
    }
}
