package bank.concurrent;

import bank.domain.AccountNumber;
import bank.domain.BankAccount;
import bank.domain.DebitAccount;

import java.lang.management.ManagementFactory;
import java.lang.management.ThreadMXBean;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Этап 5: эксперимент с deadlock.
 *
 * <p>Демонстрация намеренно использует «наивный» порядок блокировок:
 * поток 1 берёт A, поток 2 берёт B, затем каждый ждёт второй счёт.
 * Возникает circular wait. Потоки — daemon, поэтому JVM завершится после
 * возврата из main, даже если они остались заблокированы.</p>
 */
public final class DeadlockDemo {

    private static final AtomicInteger READY = new AtomicInteger();

    private DeadlockDemo() {
    }

    public static void main(String[] args) throws InterruptedException {
        READY.set(0);
        BankAccount a = new DebitAccount(
                new AccountNumber("1000000001"), "Account A", 100_000);
        BankAccount b = new DebitAccount(
                new AccountNumber("1000000002"), "Account B", 100_000);

        Thread first = new Thread(() -> runNaiveTransfer(a, b, 1_000), "thread-1");
        Thread second = new Thread(() -> runNaiveTransfer(b, a, 1_000), "thread-2");

        // daemon: даже при deadlock JVM завершится после main
        first.setDaemon(true);
        second.setDaemon(true);

        first.start();
        second.start();

        first.join(1_000);
        second.join(1_000);

        System.out.println("thread-1 state: " + first.getState());
        System.out.println("thread-2 state: " + second.getState());
        System.out.println(
                "circular wait: thread-1 holds A and waits for B; "
                        + "thread-2 holds B and waits for A");

        ThreadMXBean threadBean = ManagementFactory.getThreadMXBean();
        long[] deadlocked = threadBean.findDeadlockedThreads();
        System.out.println(deadlocked == null
                ? "JVM deadlock detector: not detected"
                : "JVM deadlock detector: " + deadlocked.length + " threads");
    }

    private static void runNaiveTransfer(BankAccount from, BankAccount to, double amount) {
        naiveTransfer(from, to, amount);
    }

    /**
     * Наивный алгоритм: каждый поток захватывает счета в своём порядке.
     */
    private static void naiveTransfer(
            BankAccount from,
            BankAccount to,
            double amount) {
        synchronized (from) {
            System.out.println(Thread.currentThread().getName()
                    + " locked " + from.getId().value());

            // гарантируем, что оба потока уже держат свой первый счёт
            READY.incrementAndGet();
            while (READY.get() < 2) {
                Thread.yield();
            }

            System.out.println(Thread.currentThread().getName()
                    + " waits for " + to.getId().value());

            synchronized (to) {
                from.withdraw(amount);
                to.deposit(amount);
            }
        }
    }
}
