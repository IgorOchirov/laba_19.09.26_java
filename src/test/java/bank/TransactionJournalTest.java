package bank;

import bank.domain.*;
import bank.ports.*;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TransactionJournalTest {

    @Test
    void transactionsAreStoredInInsertionOrder() {
        TransactionJournal journal = new TransactionJournal();
        Transaction first = transaction(1L, 1_000, TransactionStatus.SUCCESS);
        Transaction second = transaction(2L, 2_000, TransactionStatus.REJECTED);
        Transaction third = transaction(3L, 3_000, TransactionStatus.SUCCESS);

        journal.add(first);
        journal.add(second);
        journal.add(third);

        List<Transaction> all = journal.findAll();

        assertAll(
                () -> assertSame(first, all.get(0)),
                () -> assertSame(second, all.get(1)),
                () -> assertSame(third, all.get(2))
        );
    }

    @Test
    void sameTransactionCanBeAddedTwice() {
        TransactionJournal journal = new TransactionJournal();
        Transaction transaction = transaction(1L, 1_000, TransactionStatus.SUCCESS);

        journal.add(transaction);
        journal.add(transaction);

        assertEquals(2, journal.size());
    }

    @Test
    void sizeMatchesNumberOfTransactions() {
        TransactionJournal journal = new TransactionJournal();
        journal.add(transaction(1L, 1_000, TransactionStatus.SUCCESS));
        journal.add(transaction(2L, 2_000, TransactionStatus.REJECTED));

        assertEquals(2, journal.size());
    }

    @Test
    void removeRejectedDeletesOnlyRejectedTransactions() {
        TransactionJournal journal = new TransactionJournal();
        Transaction first = transaction(1L, 1_000, TransactionStatus.SUCCESS);
        Transaction rejected = transaction(2L, 2_000, TransactionStatus.REJECTED);
        Transaction second = transaction(3L, 3_000, TransactionStatus.SUCCESS);
        journal.add(first);
        journal.add(rejected);
        journal.add(second);

        journal.removeRejected();

        List<Transaction> all = journal.findAll();
        assertAll(
                () -> assertEquals(2, journal.size()),
                () -> assertSame(first, all.get(0)),
                () -> assertSame(second, all.get(1))
        );
    }

    @Test
    void removeRejectedKeepsJournalWithoutRejectedEntries() {
        TransactionJournal journal = new TransactionJournal();
        journal.add(transaction(1L, 1_000, TransactionStatus.SUCCESS));

        journal.removeRejected();

        assertEquals(1, journal.size());
    }

    @Test
    void returnedListDoesNotExposeInternalState() {
        TransactionJournal journal = new TransactionJournal();
        journal.add(transaction(1L, 1_000, TransactionStatus.SUCCESS));

        List<Transaction> copy = journal.findAll();
        copy.clear();

        assertEquals(1, journal.size());
    }

    @Test
    void addUpdatesBothJournalAndIndex() {
        TransactionJournal journal = new TransactionJournal();
        AccountNumber number = new AccountNumber("1111111111");
        Transaction transaction = transaction(1L, number, TransactionStatus.SUCCESS);

        journal.add(transaction);

        assertAll(
                () -> assertTrue(journal.findAll().contains(transaction)),
                () -> assertTrue(journal.findByAccount(number).contains(transaction))
        );
    }

    @Test
    void findByAccountReturnsOnlyMatchingAccount() {
        TransactionJournal journal = new TransactionJournal();
        AccountNumber first = new AccountNumber("1111111111");
        AccountNumber second = new AccountNumber("2222222222");
        Transaction firstTx = transaction(1L, first, TransactionStatus.SUCCESS);
        Transaction secondTx = transaction(2L, second, TransactionStatus.SUCCESS);
        journal.add(firstTx);
        journal.add(secondTx);

        List<Transaction> found = journal.findByAccount(first);

        assertAll(
                () -> assertEquals(1, found.size()),
                () -> assertSame(firstTx, found.get(0))
        );
    }

    @Test
    void findByAccountUsesEqualAccountNumbers() {
        TransactionJournal journal = new TransactionJournal();
        AccountNumber stored = new AccountNumber("1111111111");
        AccountNumber lookup = new AccountNumber("1111111111");
        journal.add(transaction(1L, stored, TransactionStatus.SUCCESS));

        assertEquals(1, journal.findByAccount(lookup).size());
    }

    @Test
    void removeRejectedKeepsIndexConsistent() {
        TransactionJournal journal = new TransactionJournal();
        AccountNumber number = new AccountNumber("1111111111");
        Transaction success = transaction(1L, number, TransactionStatus.SUCCESS);
        Transaction rejected = transaction(2L, number, TransactionStatus.REJECTED);
        journal.add(success);
        journal.add(rejected);

        journal.removeRejected();

        assertAll(
                () -> assertEquals(1, journal.size()),
                () -> assertEquals(1, journal.findByAccount(number).size()),
                () -> assertSame(success, journal.findByAccount(number).get(0))
        );
    }

    private Transaction transaction(long id, double amount, TransactionStatus status) {
        return new Transaction(
                id,
                TransactionType.TRANSFER,
                new AccountNumber("1111111111"),
                amount,
                status
        );
    }

    private Transaction transaction(long id, AccountNumber number, TransactionStatus status) {
        return new Transaction(
                id,
                TransactionType.TRANSFER,
                number,
                1_000,
                status
        );
    }
}
