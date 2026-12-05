package bank;

import bank.domain.*;
import bank.ports.*;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class StreamFilterDemoTest {

    @Test
    void loopAndStreamProduceSameResult() {
        List<BankAccount> accounts = accounts();

        assertEquals(
                numbers(StreamFilterDemo.richWithLoop(accounts)),
                numbers(StreamFilterDemo.richWithStream(accounts))
        );
    }

    @Test
    void streamKeepsOnlyRichAccounts() {
        assertEquals(List.of("1111111111", "3333333333"),
                numbers(StreamFilterDemo.richWithStream(accounts())));
    }

    @Test
    void sourceListIsNotChanged() {
        List<BankAccount> accounts = accounts();

        StreamFilterDemo.richWithStream(accounts);

        assertEquals(4, accounts.size());
    }

    private List<String> numbers(List<BankAccount> accounts) {
        List<String> numbers = new ArrayList<>();
        for (BankAccount account : accounts) {
            numbers.add(account.getNumber().value());
        }
        return numbers;
    }

    private List<BankAccount> accounts() {
        List<BankAccount> accounts = new ArrayList<>();
        accounts.add(new DebitAccount(new AccountNumber("1111111111"), "Иванов", 150_000));
        accounts.add(new DebitAccount(new AccountNumber("2222222222"), "Петров", 50_000));
        accounts.add(new CreditAccount(new AccountNumber("3333333333"), "Сидоров", 200_000, 10_000));
        accounts.add(new SavingsAccount(new AccountNumber("4444444444"), "Смирнов", 10_000, 1_000));
        return accounts;
    }
}
