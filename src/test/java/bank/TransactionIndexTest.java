package bank;

import bank.domain.*;
import bank.ports.*;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TransactionIndexTest {

    @Test
    void transactionCanBeFoundByEqualAccountNumber() {
        TransactionIndex index = new TransactionIndex();
        AccountNumber stored = new AccountNumber("1111111111");
        AccountNumber lookup = new AccountNumber("1111111111");

        index.add(transactionFor(stored));

        assertEquals(1, index.findByAccount(lookup).size());
    }

    @Test
    void addThenFindByAccountReturnsTransaction() {
        TransactionIndex index = new TransactionIndex();
        AccountNumber number = new AccountNumber("1111111111");
        Transaction transaction = transactionFor(number);

        index.add(transaction);

        assertSame(transaction, index.findByAccount(number).get(0));
    }

    @Test
    void separatesDifferentAccounts() {
        TransactionIndex index = new TransactionIndex();
        AccountNumber first = new AccountNumber("1111111111");
        AccountNumber second = new AccountNumber("2222222222");

        index.add(transactionFor(first));
        index.add(transactionFor(second));

        assertAll(
                () -> assertEquals(1, index.findByAccount(first).size()),
                () -> assertEquals(1, index.findByAccount(second).size())
        );
    }

    @Test
    void keepsOrderForSameAccount() {
        TransactionIndex index = new TransactionIndex();
        AccountNumber number = new AccountNumber("1111111111");
        Transaction first = transaction(1L, number);
        Transaction second = transaction(2L, number);

        index.add(first);
        index.add(second);

        List<Transaction> found = index.findByAccount(number);
        assertAll(
                () -> assertEquals(2, found.size()),
                () -> assertSame(first, found.get(0)),
                () -> assertSame(second, found.get(1))
        );
    }

    @Test
    void returnedListIsCopy() {
        TransactionIndex index = new TransactionIndex();
        AccountNumber number = new AccountNumber("1111111111");
        index.add(transactionFor(number));

        List<Transaction> found = index.findByAccount(number);
        found.clear();

        assertEquals(1, index.findByAccount(number).size());
    }

    @Test
    void unknownAccountReturnsEmptyList() {
        TransactionIndex index = new TransactionIndex();

        assertTrue(index.findByAccount(new AccountNumber("9999999999")).isEmpty());
    }

    private Transaction transactionFor(AccountNumber number) {
        return transaction(1L, number);
    }

    private Transaction transaction(long id, AccountNumber number) {
        return new Transaction(
                id,
                TransactionType.TRANSFER,
                number,
                1_000,
                TransactionStatus.SUCCESS
        );
    }
}
