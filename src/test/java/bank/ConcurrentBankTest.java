package bank;

import bank.concurrent.ConcurrentBank;
import bank.domain.AccountNumber;
import bank.domain.BankAccount;
import bank.domain.DebitAccount;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Этапы 4-6, 9: атомарный перевод, единый порядок блокировок и счётчики.
 */
class ConcurrentBankTest {

    private static final AccountNumber A = new AccountNumber("1111111111");
    private static final AccountNumber B = new AccountNumber("2222222222");

    @Test
    void oppositeTransfersCompleteWithoutDeadlock() throws InterruptedException {
        ConcurrentBank bank = bankWithTwoAccounts();
        int operations = 10_000;

        Thread aToB = new Thread(() -> {
            for (int i = 0; i < operations; i++) {
                bank.transfer(A, B, 1);
            }
        }, "a-to-b");
        Thread bToA = new Thread(() -> {
            for (int i = 0; i < operations; i++) {
                bank.transfer(B, A, 1);
            }
        }, "b-to-a");

        aToB.setDaemon(true);
        bToA.setDaemon(true);
        aToB.start();
        bToA.start();

        aToB.join(10_000);
        bToA.join(10_000);

        assertAll(
                () -> assertFalse(aToB.isAlive()),
                () -> assertFalse(bToA.isAlive()),
                () -> assertEquals(200_000, bank.totalBalance(), 0.0001),
                () -> assertEquals(2 * operations, bank.successfulTransfers()),
                () -> assertEquals(0, bank.failedTransfers()),
                () -> assertEquals(2 * operations, bank.totalAttempts())
        );
    }

    @Test
    void concurrentCountersDoNotLoseUpdates() throws InterruptedException {
        ConcurrentBank bank = bankWithTwoAccounts();
        int threads = 8;
        int operations = 1_000;

        Thread[] workers = new Thread[threads];
        for (int index = 0; index < threads; index++) {
            workers[index] = new Thread(() -> {
                for (int i = 0; i < operations; i++) {
                    bank.transfer(A, B, i % 2 == 0 ? 1 : 0);
                }
            }, "counter-worker-" + index);
            workers[index].setDaemon(true);
            workers[index].start();
        }
        for (Thread worker : workers) {
            worker.join(10_000);
        }

        assertAll(
                () -> assertFalse(Arrays.stream(workers).anyMatch(Thread::isAlive)),
                () -> assertEquals(200_000, bank.totalBalance(), 0.0001),
                () -> assertEquals(threads * operations / 2, bank.successfulTransfers()),
                () -> assertEquals(threads * operations / 2, bank.failedTransfers()),
                () -> assertEquals(threads * operations, bank.totalAttempts())
        );
    }

    @Test
    void failedTransferDoesNotChangeBalances() {
        ConcurrentBank bank = bankWithTwoAccounts();
        BankAccount a = bank.findAccount(A);
        BankAccount b = bank.findAccount(B);

        boolean success = bank.transfer(A, B, 150_000);

        assertAll(
                () -> assertFalse(success),
                () -> assertEquals(100_000, a.getBalance(), 0.0001),
                () -> assertEquals(100_000, b.getBalance(), 0.0001),
                () -> assertEquals(0, bank.successfulTransfers()),
                () -> assertEquals(1, bank.failedTransfers()),
                () -> assertEquals(1, bank.totalAttempts())
        );
    }

    @Test
    void invalidInputsAreCountedAsFailures() {
        ConcurrentBank bank = bankWithTwoAccounts();

        assertAll(
                () -> assertFalse(bank.transfer(A, A, 1)),
                () -> assertFalse(bank.transfer(A, B, 0)),
                () -> assertFalse(bank.transfer(A, B, Double.NaN)),
                () -> assertFalse(bank.transfer(new AccountNumber("9999999999"), B, 1)),
                () -> assertEquals(0, bank.successfulTransfers()),
                () -> assertEquals(4, bank.failedTransfers()),
                () -> assertEquals(4, bank.totalAttempts()),
                () -> assertEquals(200_000, bank.totalBalance(), 0.0001)
        );
    }

    @Test
    void totalBalanceIsConsistentDuringTransfers() throws InterruptedException {
        ConcurrentBank bank = bankWithTwoAccounts();
        int operations = 5_000;

        Thread transfers = new Thread(() -> {
            for (int i = 0; i < operations; i++) {
                bank.transfer(A, B, 1);
                bank.transfer(B, A, 1);
            }
        }, "transfers");
        transfers.setDaemon(true);
        transfers.start();

        boolean consistent = true;
        while (transfers.isAlive()) {
            consistent &= Double.compare(bank.totalBalance(), 200_000) == 0;
        }
        transfers.join(10_000);

        boolean finalConsistent = consistent;
        assertAll(
                () -> assertFalse(transfers.isAlive()),
                () -> assertTrue(finalConsistent),
                () -> assertEquals(200_000, bank.totalBalance(), 0.0001)
        );
    }

    private static ConcurrentBank bankWithTwoAccounts() {
        return new ConcurrentBank(List.of(
                new DebitAccount(A, "Иванов", 100_000),
                new DebitAccount(B, "Петров", 100_000)
        ));
    }
}
