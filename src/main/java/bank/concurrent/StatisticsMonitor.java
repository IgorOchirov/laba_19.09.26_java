package bank.concurrent;

import java.util.Locale;
import java.util.Objects;
import java.util.function.Consumer;

/**
 * Этап 10: второй фоновый процесс — периодически печатает статистику.
 */
public final class StatisticsMonitor implements Runnable {

    private final ConcurrentBank bank;
    private final long intervalMillis;
    private final Consumer<String> output;

    private volatile boolean running = true;

    public StatisticsMonitor(ConcurrentBank bank, long intervalMillis) {
        this(bank, intervalMillis, System.out::println);
    }

    public StatisticsMonitor(
            ConcurrentBank bank,
            long intervalMillis,
            Consumer<String> output) {
        this.bank = Objects.requireNonNull(bank, "Bank must not be null");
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
        long lastNanos = System.nanoTime();
        int lastAttempts = 0;

        while (running) {
            if (!sleep()) {
                break;
            }

            int attempts = bank.totalAttempts();
            long now = System.nanoTime();
            double seconds = (now - lastNanos) / 1_000_000_000.0;
            double rate = seconds > 0
                    ? (attempts - lastAttempts) / seconds
                    : 0.0;

            output.accept("[STATISTICS]");
            output.accept("success = " + bank.successfulTransfers());
            output.accept("failed = " + bank.failedTransfers());
            output.accept("operations/sec ~= "
                    + String.format(Locale.ROOT, "%.1f", rate));

            lastAttempts = attempts;
            lastNanos = now;
        }
        output.accept("[STATISTICS] stopped");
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
