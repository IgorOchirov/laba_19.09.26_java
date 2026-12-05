package bank;

import bank.domain.*;
import bank.ports.*;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;

class LambdaDemoTest {

    @Test
    void anonymousClassComparatorSortsByBalanceAscending() {
        assertEquals(List.of(1_000.0, 5_000.0, 10_000.0),
                sortedBalances(LambdaDemo.anonymousByBalance()));
    }

    @Test
    void lambdaComparatorSortsByBalanceAscending() {
        assertEquals(List.of(1_000.0, 5_000.0, 10_000.0),
                sortedBalances(LambdaDemo.lambdaByBalance()));
    }

    @Test
    void methodReferenceComparatorSortsByBalanceAscending() {
        assertEquals(List.of(1_000.0, 5_000.0, 10_000.0),
                sortedBalances(LambdaDemo.methodReferenceByBalance()));
    }

    @Test
    void allThreeVariantsBehaveTheSame() {
        List<BankAccount> accounts = accounts();

        assertAll(
                () -> assertEquals(sorted(accounts, LambdaDemo.anonymousByBalance()),
                        sorted(accounts, LambdaDemo.lambdaByBalance())),
                () -> assertEquals(sorted(accounts, LambdaDemo.lambdaByBalance()),
                        sorted(accounts, LambdaDemo.methodReferenceByBalance()))
        );
    }

    private List<Double> sortedBalances(Comparator<BankAccount> comparator) {
        List<Double> balances = new ArrayList<>();
        for (BankAccount account : sorted(accounts(), comparator)) {
            balances.add(account.getBalance());
        }
        return balances;
    }

    private List<BankAccount> sorted(
            List<BankAccount> accounts,
            Comparator<BankAccount> comparator) {
        List<BankAccount> copy = new ArrayList<>(accounts);
        copy.sort(comparator);
        return copy;
    }

    private List<BankAccount> accounts() {
        List<BankAccount> accounts = new ArrayList<>();
        accounts.add(new DebitAccount(new AccountNumber("1111111111"), "Иванов", 5_000));
        accounts.add(new DebitAccount(new AccountNumber("2222222222"), "Петров", 10_000));
        accounts.add(new DebitAccount(new AccountNumber("3333333333"), "Сидоров", 1_000));
        return accounts;
    }
}
