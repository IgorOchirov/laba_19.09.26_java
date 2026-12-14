package bank.concurrent.pool;

import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

/**
 * Создаёт исполнителей для всех режимов практики. Жизненным циклом владеет
 * вызывающий код (симуляция), а не диспетчер: так проще гарантировать
 * корректное завершение всех пулов в одном месте.
 */
public final class ExecutorFactory {

    public static final int DEFAULT_FIXED_POOL_SIZE = 4;
    public static final int DEFAULT_OVERLOAD_WORKERS = 1;
    public static final int DEFAULT_OVERLOAD_QUEUE_CAPACITY = 4;

    private ExecutorFactory() {
    }

    public static ExecutorService create(ExecutionMode mode) {
        return create(
                mode,
                DEFAULT_FIXED_POOL_SIZE,
                DEFAULT_OVERLOAD_WORKERS,
                DEFAULT_OVERLOAD_QUEUE_CAPACITY);
    }

    public static ExecutorService create(
            ExecutionMode mode,
            int fixedPoolSize,
            int overloadWorkers,
            int overloadQueueCapacity) {
        if (mode == null) {
            throw new IllegalArgumentException("Execution mode must not be null");
        }
        return switch (mode) {
            case SINGLE -> Executors.newSingleThreadExecutor(
                    new NamedThreadFactory("single-worker-"));
            case FIXED -> Executors.newFixedThreadPool(
                    positive(fixedPoolSize, "Fixed pool size"),
                    new NamedThreadFactory("fixed-worker-"));
            case CACHED -> Executors.newCachedThreadPool(
                    new NamedThreadFactory("cached-worker-"));
            case OVERLOAD -> overloadExecutor(
                    overloadWorkers,
                    overloadQueueCapacity);
            case VIRTUAL -> virtualExecutor();
        };
    }

    /**
     * Явно ограниченный пул для демонстрации перегрузки: core = max, очередь
     * ArrayBlockingQueue, политика AbortPolicy. При насыщении submit выбрасывает
     * RejectedExecutionException, которую диспетчер учитывает отдельно.
     */
    public static ThreadPoolExecutor overloadExecutor(
            int workers,
            int queueCapacity) {
        int poolSize = positive(workers, "Overload workers");
        int capacity = positive(queueCapacity, "Overload queue capacity");
        return new ThreadPoolExecutor(
                poolSize,
                poolSize,
                0L,
                TimeUnit.MILLISECONDS,
                new ArrayBlockingQueue<>(capacity),
                new NamedThreadFactory("overload-worker-"),
                new ThreadPoolExecutor.AbortPolicy());
    }

    /**
     * Executor, создающий отдельный virtual thread на каждую задачу.
     */
    public static ExecutorService virtualExecutor() {
        return Executors.newThreadPerTaskExecutor(
                Thread.ofVirtual()
                        .name("virtual-worker-", 0)
                        .factory());
    }

    private static int positive(int value, String name) {
        if (value < 1) {
            throw new IllegalArgumentException(name + " must be positive");
        }
        return value;
    }
}
