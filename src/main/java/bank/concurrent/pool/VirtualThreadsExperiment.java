package bank.concurrent.pool;

import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Этап 7: отдельный эксперимент с virtual threads.
 *
 * <p>Каждая задача только спит, то есть имитирует блокирующее I/O. Fixed pool
 * ограничен числом worker threads и выстраивает задачи в очередь; virtual
 * threads дешёвые, поэтому все ожидания идут параллельно. Это выигрыш в
 * ожидании, а не в скорости CPU-вычислений.</p>
 */
public final class VirtualThreadsExperiment {

    public record ExperimentResult(
            String mode,
            int tasks,
            long sleepMillis,
            int poolLimit,
            long durationMillis,
            int uniqueThreads,
            int completed) {
    }

    private VirtualThreadsExperiment() {
    }

    public static List<ExperimentResult> compare(
            int tasks,
            long sleepMillis,
            int fixedWorkers) throws InterruptedException {
        return List.of(
                runFixed(tasks, sleepMillis, fixedWorkers),
                runVirtual(tasks, sleepMillis));
    }

    public static ExperimentResult runFixed(
            int tasks,
            long sleepMillis,
            int fixedWorkers) throws InterruptedException {
        ExecutorService executor = Executors.newFixedThreadPool(
                positive(fixedWorkers, "Fixed workers"),
                new NamedThreadFactory("fixed-io-worker-"));
        return run(
                "FIXED",
                tasks,
                sleepMillis,
                fixedWorkers,
                executor);
    }

    public static ExperimentResult runVirtual(
            int tasks,
            long sleepMillis) throws InterruptedException {
        ExecutorService executor = ExecutorFactory.virtualExecutor();
        return run(
                "VIRTUAL",
                tasks,
                sleepMillis,
                tasks,
                executor);
    }

    private static ExperimentResult run(
            String mode,
            int tasks,
            long sleepMillis,
            int poolLimit,
            ExecutorService executor) throws InterruptedException {
        positive(tasks, "Tasks");
        if (sleepMillis < 0) {
            throw new IllegalArgumentException(
                    "Sleep millis must not be negative");
        }

        Set<String> threadNames = ConcurrentHashMap.newKeySet();
        AtomicInteger completed = new AtomicInteger();
        CountDownLatch done = new CountDownLatch(tasks);
        long started = System.nanoTime();

        try {
            for (int index = 0; index < tasks; index++) {
                executor.execute(() -> {
                    threadNames.add(Thread.currentThread().getName());
                    try {
                        if (sleepMillis > 0) {
                            Thread.sleep(sleepMillis);
                        }
                    } catch (InterruptedException interrupted) {
                        Thread.currentThread().interrupt();
                    } finally {
                        completed.incrementAndGet();
                        done.countDown();
                    }
                });
            }
            done.await();
        } catch (InterruptedException interrupted) {
            executor.shutdownNow();
            Thread.currentThread().interrupt();
            throw interrupted;
        } finally {
            executor.shutdown();
            try {
                if (!executor.awaitTermination(10, TimeUnit.SECONDS)) {
                    executor.shutdownNow();
                }
            } catch (InterruptedException interrupted) {
                executor.shutdownNow();
                Thread.currentThread().interrupt();
            }
        }

        long durationMillis = TimeUnit.NANOSECONDS.toMillis(
                System.nanoTime() - started);
        return new ExperimentResult(
                mode,
                tasks,
                sleepMillis,
                poolLimit,
                durationMillis,
                threadNames.size(),
                completed.get());
    }

    public static String formatTable(List<ExperimentResult> results) {
        StringBuilder table = new StringBuilder();
        table.append("=== VIRTUAL THREADS EXPERIMENT ===")
                .append(System.lineSeparator());
        table.append(String.format(
                Locale.ROOT,
                "%-8s %8s %12s %12s %12s%n",
                "Mode",
                "Tasks",
                "SleepMs",
                "DurationMs",
                "UniqueThreads"));
        for (ExperimentResult result : results) {
            table.append(String.format(
                    Locale.ROOT,
                    "%-8s %8d %12d %12d %12d%n",
                    result.mode(),
                    result.tasks(),
                    result.sleepMillis(),
                    result.durationMillis(),
                    result.uniqueThreads()));
        }
        return table.toString();
    }

    private static int positive(int value, String name) {
        if (value < 1) {
            throw new IllegalArgumentException(name + " must be positive");
        }
        return value;
    }
}
