package bank;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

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

    private Transaction transaction(long id, double amount, TransactionStatus status) {
        return new Transaction(
                id,
                TransactionType.TRANSFER,
                new AccountNumber("1111111111"),
                amount,
                status
        );
    }
}
