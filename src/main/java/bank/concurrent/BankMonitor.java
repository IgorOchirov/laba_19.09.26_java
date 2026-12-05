package bank.concurrent;

import java.util.Objects;
import java.util.function.Consumer;

/**
 * Этапы 7-8: фоновый монитор банковского инварианта.
 *
 * <p>Остановка: {@link #stop()} меняет volatile-флаг, {@code interrupt()}
 * прерывает sleep, {@code join()} в main дожидается завершения потока.</p>
 */
public final class BankMonitor implements Runnable {

    private final ConcurrentBank bank;
    private final double expectedTotal;
    private final long intervalMillis;
    private final Consumer<String> output;

    private volatile boolean running = true;

    public BankMonitor(
            ConcurrentBank bank,
            double expectedTotal,
            long intervalMillis) {
        this(bank, expectedTotal, intervalMillis, System.out::println);
    }

    public BankMonitor(
            ConcurrentBank bank,
            double expectedTotal,
            long intervalMillis,
            Consumer<String> output) {
        this.bank = Objects.requireNonNull(bank, "Bank must not be null");
        this.expectedTotal = expectedTotal;
        if (intervalMillis < 1) {
            throw new IllegalArgumentException("Interval must be positive");
        }
        this.intervalMillis = intervalMillis;
        this.output = Objects.requireNonNull(output, "Output must not be null");
    }

    public void stop() {
        running = false;
    }

    public boolean isRunning() {
        return running;
    }

    @Override
    public void run() {
        while (running) {
            double total = bank.totalBalance();
            String status = Double.compare(total, expectedTotal) == 0
                    ? "OK"
                    : "ERROR";
            output.accept("[MONITOR] total=" + MoneyFormat.format(total) + " " + status);

            if (!sleep()) {
                break;
            }
        }
        output.accept("[MONITOR] stopped");
    }

    private boolean sleep() {
        try {
            Thread.sleep(intervalMillis);
            return true;
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            return false;
        }
    }
}
