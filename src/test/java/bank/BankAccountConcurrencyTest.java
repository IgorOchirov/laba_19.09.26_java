package bank;

import bank.domain.AccountNumber;
import bank.domain.DebitAccount;
import org.junit.jupiter.api.Test;

import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

/**
 * Этап 3: операции с балансом одного счёта thread-safe.
 */
class BankAccountConcurrencyTest {

    private static final int THREADS = 8;
    private static final int OPERATIONS = 1_000;

    @Test
    void concurrentDepositsDoNotLoseUpdates() throws InterruptedException {
        DebitAccount account = new DebitAccount(
                new AccountNumber("1111111111"), "Иванов", 0);

        Thread[] workers = startWorkers(() -> {
            for (int i = 0; i < OPERATIONS; i++) {
                account.deposit(1);
            }
        });
        joinAll(workers);

        assertAll(
                () -> assertFalse(anyAlive(workers)),
                () -> assertEquals(THREADS * OPERATIONS, account.getBalance(), 0.0001)
        );
    }

    @Test
    void concurrentWithdrawalsDoNotLoseUpdates() throws InterruptedException {
        DebitAccount account = new DebitAccount(
                new AccountNumber("1111111111"), "Иванов", THREADS * OPERATIONS);

        Thread[] workers = startWorkers(() -> {
            for (int i = 0; i < OPERATIONS; i++) {
                account.withdraw(1);
            }
        });
        joinAll(workers);

        assertAll(
                () -> assertFalse(anyAlive(workers)),
                () -> assertEquals(0, account.getBalance(), 0.0001)
        );
    }

    @Test
    void mixedDepositsAndWithdrawalsRemainConsistent() throws InterruptedException {
        DebitAccount account = new DebitAccount(
                new AccountNumber("1111111111"), "Иванов", 100_000);

        Thread[] workers = new Thread[THREADS];
        for (int index = 0; index < THREADS; index++) {
            boolean deposit = index % 2 == 0;
            workers[index] = new Thread(() -> {
                for (int i = 0; i < OPERATIONS; i++) {
                    if (deposit) {
                        account.deposit(2);
                    } else {
                        account.withdraw(1);
                    }
                }
            }, "worker-" + index);
            workers[index].setDaemon(true);
            workers[index].start();
        }
        joinAll(workers);

        double expected = 100_000
                + (THREADS / 2.0) * OPERATIONS * 2
                - (THREADS / 2.0) * OPERATIONS;

        assertAll(
                () -> assertFalse(anyAlive(workers)),
                () -> assertEquals(expected, account.getBalance(), 0.0001)
        );
    }

    private static Thread[] startWorkers(Runnable task) {
        Thread[] workers = new Thread[THREADS];
        for (int index = 0; index < THREADS; index++) {
            workers[index] = new Thread(task, "worker-" + index);
            workers[index].setDaemon(true);
            workers[index].start();
        }
        return workers;
    }

    private static void joinAll(Thread[] workers) throws InterruptedException {
        for (Thread worker : workers) {
            worker.join(5_000);
        }
    }

    private static boolean anyAlive(Thread[] workers) {
        return Arrays.stream(workers).anyMatch(Thread::isAlive);
    }
}
