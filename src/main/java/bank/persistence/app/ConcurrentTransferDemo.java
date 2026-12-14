package bank.persistence.app;

import bank.application.PersistentBank;
import bank.concurrent.pool.NamedThreadFactory;
import bank.domain.AccountNotFoundException;
import bank.domain.AccountNumber;
import bank.domain.AccountType;
import bank.domain.BankAccount;
import bank.domain.DefaultAccountFactory;
import bank.domain.InsufficientFundsException;
import bank.domain.TransferLimitExceededException;

import java.util.List;
import java.util.Random;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Этап 9: конкурентные переводы через PostgreSQL.
 *
 * <p>Пять клиентов работают через независимые соединения и независимые
 * транзакции. Строки счетов блокируются SELECT FOR UPDATE в согласованном
 * порядке. {@code synchronized} здесь не помог бы между двумя JVM: защита
 * должна находиться в БД.</p>
 */
public final class ConcurrentTransferDemo {

    private static final AccountNumber A = new AccountNumber("4000000001");
    private static final AccountNumber B = new AccountNumber("4000000002");
    private static final AccountNumber C = new AccountNumber("4000000003");
    private static final AccountNumber D = new AccountNumber("4000000004");
    private static final AccountNumber E = new AccountNumber("4000000005");
    private static final double INITIAL = 100_000;

    private final PersistentBank bank;

    public ConcurrentTransferDemo(PersistentBank bank) {
        if (bank == null) {
            throw new IllegalArgumentException("Bank must not be null");
        }
        this.bank = bank;
    }

    public void run(int totalAttempts) {
        if (totalAttempts <= 0) {
            throw new IllegalArgumentException("Attempts must be positive");
        }
        ensureAccounts();

        List<AccountNumber> accounts = List.of(A, B, C, D, E);
        double initialTotal = bank.totalBalance();
        System.out.printf(java.util.Locale.ROOT,
                "Initial total (SQL SUM): %.2f%n", initialTotal);
        System.out.println("Clients: 5, attempts: " + totalAttempts
                + ", commission: none");

        AtomicInteger successful = new AtomicInteger();
        AtomicInteger rejected = new AtomicInteger();
        AtomicInteger errors = new AtomicInteger();
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService clients = Executors.newFixedThreadPool(
                5, new NamedThreadFactory("db-client-", true));

        long started = System.nanoTime();
        try {
            for (int client = 0; client < 5; client++) {
                int clientIndex = client;
                clients.submit(() -> {
                    AccountNumber from = accounts.get(clientIndex);
                    AccountNumber to = accounts.get((clientIndex + 1) % accounts.size());
                    Random random = new Random(29_30L + clientIndex);
                    try {
                        start.await();
                    } catch (InterruptedException interrupted) {
                        Thread.currentThread().interrupt();
                        return;
                    }
                    for (int attempt = clientIndex; attempt < totalAttempts; attempt += 5) {
                        double amount = 1 + random.nextInt(200);
                        try {
                            bank.transfer(from, to, amount);
                            successful.incrementAndGet();
                        } catch (RuntimeException failure) {
                            if (isBusinessFailure(failure)) {
                                rejected.incrementAndGet();
                            } else {
                                errors.incrementAndGet();
                            }
                        }
                    }
                });
            }
            start.countDown();
            clients.shutdown();
            if (!clients.awaitTermination(5, TimeUnit.MINUTES)) {
                clients.shutdownNow();
                System.out.println("Concurrent demo timed out and was interrupted.");
            }
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            clients.shutdownNow();
            System.out.println("Concurrent demo interrupted.");
        } finally {
            if (!clients.isShutdown()) {
                clients.shutdownNow();
            }
        }

        long durationMillis = (System.nanoTime() - started) / 1_000_000;
        double finalTotal = bank.totalBalance();

        System.out.printf(java.util.Locale.ROOT, "Successful: %d%n", successful.get());
        System.out.printf(java.util.Locale.ROOT, "Rejected: %d%n", rejected.get());
        System.out.printf(java.util.Locale.ROOT, "Errors: %d%n", errors.get());
        System.out.printf(java.util.Locale.ROOT, "Duration: %d ms%n", durationMillis);
        System.out.printf(java.util.Locale.ROOT, "Final total (SQL SUM): %.2f%n", finalTotal);
        System.out.printf(java.util.Locale.ROOT,
                "Invariant (no commission): %s%n",
                Math.abs(initialTotal - finalTotal) < 0.005 ? "OK" : "BROKEN");

        System.out.println("Accounts after demo:");
        ConsolePrinter.accounts(bank.findAll());

        double minimum = bank.findAll().stream()
                .mapToDouble(BankAccount::getBalance)
                .min()
                .orElse(0);
        System.out.printf(java.util.Locale.ROOT,
                "Minimum balance: %.2f (DB constraints must keep debit/savings >= 0)%n",
                minimum);
    }

    private void ensureAccounts() {
        DefaultAccountFactory factory = new DefaultAccountFactory();
        List<AccountNumber> numbers = List.of(A, B, C, D, E);
        for (int index = 0; index < numbers.size(); index++) {
            AccountNumber number = numbers.get(index);
            if (bank.find(number).isEmpty()) {
                bank.open(factory.create(
                        AccountType.DEBIT,
                        number,
                        "Concurrent Client " + (index + 1),
                        INITIAL));
            }
        }
    }

    private static boolean isBusinessFailure(Throwable failure) {
        return failure instanceof AccountNotFoundException
                || failure instanceof InsufficientFundsException
                || failure instanceof TransferLimitExceededException
                || failure instanceof IllegalStateException
                || failure instanceof IllegalArgumentException;
    }
}
