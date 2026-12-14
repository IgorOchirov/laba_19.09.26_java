package bank.concurrent.pool;

import bank.concurrent.AmountMath;
import bank.concurrent.ConcurrentBank;
import bank.concurrent.MoneyFormat;

import java.util.Objects;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;

/**
 * Периодический монитор состояния обработки заявок.
 *
 * <p>Используется {@link ScheduledExecutorService}, а не собственный цикл с
 * {@code Thread.sleep}. Выбран {@code scheduleAtFixedRate}: проверка короткая,
 * а одинаковый интервал даёт равномерные снимки. Если проверка когда-нибудь
 * займёт больше периода, следующие запуски будут отложены, но не начнут
 * выполняться параллельно с предыдущим.</p>
 *
 * <p>Баланс читается через {@link ConcurrentBank#totalBalance()}, то есть
 * через согласованный снимок с тем же порядком блокировок, что и переводы.
 * Поэтому монитор не может показать ложную потерю денег из-за чтения разных
 * счетов в разные моменты.</p>
 */
public final class DispatcherMonitor implements AutoCloseable {

    private final TransferDispatcher dispatcher;
    private final ConcurrentBank bank;
    private final double expectedTotal;
    private final long intervalMillis;
    private final Consumer<String> output;
    private final ScheduledExecutorService scheduler;
    private final AtomicBoolean started = new AtomicBoolean();

    private volatile ScheduledFuture<?> periodicTask;
    private volatile boolean stopped;

    public DispatcherMonitor(
            TransferDispatcher dispatcher,
            ConcurrentBank bank,
            double expectedTotal,
            long intervalMillis) {
        this(
                dispatcher,
                bank,
                expectedTotal,
                intervalMillis,
                System.out::println);
    }

    public DispatcherMonitor(
            TransferDispatcher dispatcher,
            ConcurrentBank bank,
            double expectedTotal,
            long intervalMillis,
            Consumer<String> output) {
        this.dispatcher = Objects.requireNonNull(
                dispatcher,
                "Dispatcher must not be null");
        this.bank = Objects.requireNonNull(bank, "Bank must not be null");
        if (intervalMillis < 1) {
            throw new IllegalArgumentException("Interval must be positive");
        }
        this.expectedTotal = expectedTotal;
        this.intervalMillis = intervalMillis;
        this.output = Objects.requireNonNull(output, "Output must not be null");
        this.scheduler = Executors.newSingleThreadScheduledExecutor(
                new NamedThreadFactory("dispatcher-monitor-", true));
    }

    public void start() {
        if (!started.compareAndSet(false, true)) {
            return;
        }
        periodicTask = scheduler.scheduleAtFixedRate(
                this::check,
                0L,
                intervalMillis,
                TimeUnit.MILLISECONDS);
    }

    private void check() {
        try {
            DispatcherMetrics metrics = dispatcher.metrics();
            output.accept(
                    "[MONITOR] received=" + metrics.received()
                            + " submitted=" + metrics.submitted()
                            + " completed=" + metrics.completed()
                            + " pending=" + metrics.pending()
                            + " success=" + metrics.success()
                            + " businessRejected=" + metrics.businessRejected()
                            + " errors=" + metrics.technicalErrors()
                            + " overloadRejected=" + metrics.overloadRejected());

            double total = bank.totalBalance();
            String invariant = AmountMath.approximatelyEqual(
                    total,
                    expectedTotal)
                    ? "OK"
                    : "ERROR";
            output.accept(
                    "[MONITOR] bankTotal=" + MoneyFormat.format(total)
                            + " invariant=" + invariant);
        } catch (RuntimeException failure) {
            output.accept(
                    "[MONITOR] check failed: "
                            + failure.getClass().getSimpleName()
                            + ": " + failure.getMessage());
        }
    }

    /**
     * Отменяет периодическую задачу и останавливает scheduler.
     */
    public void stop() {
        if (stopped) {
            return;
        }
        stopped = true;

        ScheduledFuture<?> task = periodicTask;
        if (task != null) {
            task.cancel(false);
        }
        scheduler.shutdown();
        try {
            if (!scheduler.awaitTermination(2, TimeUnit.SECONDS)) {
                scheduler.shutdownNow();
            }
        } catch (InterruptedException interrupted) {
            scheduler.shutdownNow();
            Thread.currentThread().interrupt();
        }
        output.accept("[MONITOR] stopped");
    }

    public boolean isTaskCancelled() {
        ScheduledFuture<?> task = periodicTask;
        return task == null || task.isCancelled() || task.isDone();
    }

    public boolean isTerminated() {
        return scheduler.isTerminated();
    }

    public boolean isStopped() {
        return stopped;
    }

    @Override
    public void close() {
        stop();
    }
}
