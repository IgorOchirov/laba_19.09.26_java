package bank.concurrent;

import bank.domain.AccountNumber;

import java.util.Objects;
import java.util.Random;

/**
 * Этап 1: банковский клиент. Многократно инициирует переводы между двумя
 * счетами; неуспешная операция не завершает поток.
 */
public final class BankClient implements Runnable {

    private static final int INVALID_EVERY = 100;
    private static final int MIN_AMOUNT = 100;
    private static final int MAX_AMOUNT = 5_000;

    private final ConcurrentBank bank;
    private final AccountNumber first;
    private final AccountNumber second;
    private final int operations;
    private final long seed;

    public BankClient(
            ConcurrentBank bank,
            AccountNumber first,
            AccountNumber second,
            int operations,
            long seed) {
        this.bank = Objects.requireNonNull(bank, "Bank must not be null");
        this.first = Objects.requireNonNull(first, "First account must not be null");
        this.second = Objects.requireNonNull(second, "Second account must not be null");
        if (operations < 1) {
            throw new IllegalArgumentException("Operations must be positive");
        }
        this.operations = operations;
        this.seed = seed;
    }

    @Override
    public void run() {
        Random random = new Random(seed);

        for (int i = 0; i < operations; i++) {
            if (Thread.currentThread().isInterrupted()) {
                return;
            }

            boolean reverse = random.nextBoolean();
            AccountNumber from = reverse ? second : first;
            AccountNumber to = reverse ? first : second;

            // каждая сотая операция намеренно некорректна:
            // так проверяется счётчик failedTransfers без изменения балансов
            double amount = i % INVALID_EVERY == 0
                    ? 0.0
                    : MIN_AMOUNT + random.nextInt(MAX_AMOUNT - MIN_AMOUNT + 1);

            bank.transfer(from, to, amount);
        }
    }
}
