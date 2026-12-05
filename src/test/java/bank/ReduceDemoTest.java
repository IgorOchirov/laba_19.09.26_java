package bank;

import bank.domain.*;
import bank.ports.*;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ReduceDemoTest {

    @Test
    void loopAndReduceProduceSameTotal() {
        List<BankAccount> accounts = List.of(
                new DebitAccount(new AccountNumber("1111111111"), "Иванов", 1_000),
                new DebitAccount(new AccountNumber("2222222222"), "Петров", 2_000),
                new CreditAccount(new AccountNumber("3333333333"), "Сидоров", 3_000, 10_000)
        );

        assertEquals(ReduceDemo.totalWithLoop(accounts), ReduceDemo.totalWithReduce(accounts), 0.0001);
        assertEquals(6_000, ReduceDemo.totalWithReduce(accounts), 0.0001);
    }

    @Test
    void reduceOfEmptyListReturnsIdentity() {
        assertEquals(0, ReduceDemo.totalWithReduce(List.<BankAccount>of()), 0.0001);
    }

    @Test
    void reduceOfSingleAccountReturnsItsBalance() {
        List<BankAccount> accounts = List.of(
                new DebitAccount(new AccountNumber("1111111111"), "Иванов", 4_500)
        );

        assertEquals(4_500, ReduceDemo.totalWithReduce(accounts), 0.0001);
    }
}
