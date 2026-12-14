package bank.concurrent.pool;

import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.concurrent.CancellationException;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Future;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Диспетчер клиентских заявок.
 *
 * <p>Диспетчер не создаёт потоки и не управляет жизненным циклом пула: он
 * получает готовый {@link ExecutorService} и только передаёт ему банковские
 * операции. Владелец пула (симуляция) обязан остановить его после сбора
 * результатов.</p>
 *
 * <p>Для каждой принятой заявки хранится {@link Future}; сборщик результатов
 * превращает успех, бизнес-отказ, {@code ExecutionException}, таймаут и
 * прерывание ровно в один {@link TransferResult}.</p>
 */
public final class TransferDispatcher {

    private final TransferOperation operation;
    private final ExecutorService executor;

    private final Map<String, Future<TransferResult>> futures = new ConcurrentHashMap<>();
    private final Map<String, TransferResult> results = new ConcurrentHashMap<>();
    private final Set<String> knownIds = ConcurrentHashMap.newKeySet();
    private final Set<String> workerThreads = ConcurrentHashMap.newKeySet();

    private final AtomicInteger received = new AtomicInteger();
    private final AtomicInteger submitted = new AtomicInteger();
    private final AtomicInteger completed = new AtomicInteger();
    private final AtomicInteger resolved = new AtomicInteger();
    private final AtomicInteger success = new AtomicInteger();
    private final AtomicInteger businessRejected = new AtomicInteger();
    private final AtomicInteger technicalErrors = new AtomicInteger();
    private final AtomicInteger overloadRejected = new AtomicInteger();
    private final AtomicInteger peakPending = new AtomicInteger();

    private final AtomicBoolean accepting = new AtomicBoolean(true);
    private volatile long startedNanos = System.nanoTime();
    private volatile long finishedNanos;

    public TransferDispatcher(
            TransferOperation operation,
            ExecutorService executor) {
        if (operation == null) {
            throw new IllegalArgumentException("Operation must not be null");
        }
        if (executor == null) {
            throw new IllegalArgumentException("Executor must not be null");
        }
        this.operation = operation;
        this.executor = executor;
    }

    /**
     * Начинает новый период приёма заявок. Повторный вызов сбрасывает только
     * отметку времени, но не накопленные результаты.
     */
    public void start() {
        if (!accepting.get()) {
            throw new IllegalStateException("Dispatcher has already been stopped");
        }
        startedNanos = System.nanoTime();
        finishedNanos = 0L;
    }

    /**
     * Передаёт заявку исполнителю. При перегрузке исполнитель может бросить
     * {@link RejectedExecutionException}; такая заявка сразу получает статус
     * REJECTED/OVERLOAD и не считается переданной.
     */
    public Future<TransferResult> submit(TransferOrder order) {
        if (order == null) {
            throw new IllegalArgumentException("Order must not be null");
        }
        if (!accepting.get()) {
            throw new IllegalStateException(
                    "Dispatcher is not accepting new orders");
        }
        if (!knownIds.add(order.id())) {
            throw new IllegalArgumentException(
                    "Duplicate request id: " + order.id());
        }

        received.incrementAndGet();
        updatePeakPending();

        Callable<TransferResult> task = () -> {
            String worker = Thread.currentThread().getName();
            workerThreads.add(worker);
            try {
                TransferResult result = operation.execute(order);
                return result == null
                        ? TransferResult.error(
                                order.id(),
                                "Operation returned null result")
                        : result.withWorkerThread(worker);
            } finally {
                completed.incrementAndGet();
            }
        };

        try {
            Future<TransferResult> future = executor.submit(task);
            futures.put(order.id(), future);
            submitted.incrementAndGet();
            return future;
        } catch (RejectedExecutionException overload) {
            TransferResult rejection = TransferResult.overloadRejected(
                    order.id(),
                    "Executor rejected the order: " + overload.getMessage());
            futures.put(order.id(), CompletableFuture.completedFuture(rejection));
            record(rejection);
            return CompletableFuture.completedFuture(rejection);
        }
    }

    /**
     * Прекращает приём новых заявок. Уже принятые задачи продолжают выполняться.
     */
    public void stopAccepting() {
        accepting.set(false);
    }

    public boolean isAccepting() {
        return accepting.get();
    }

    /**
     * Дожидается результатов всех известных заявок и записывает ровно один
     * итоговый статус на каждую.
     *
     * @param timeoutMillis общий бюджет ожидания на весь сбор
     */
    public void collectResults(long timeoutMillis) {
        if (timeoutMillis < 1) {
            throw new IllegalArgumentException("Timeout must be positive");
        }
        long deadline = System.nanoTime()
                + TimeUnit.MILLISECONDS.toNanos(timeoutMillis);
        boolean interrupted = false;

        for (Map.Entry<String, Future<TransferResult>> entry : futures.entrySet()) {
            String requestId = entry.getKey();
            if (results.containsKey(requestId)) {
                continue;
            }

            Future<TransferResult> future = entry.getValue();
            if (interrupted) {
                future.cancel(true);
                record(TransferResult.error(
                        requestId,
                        "Interrupted before the result was collected"));
                continue;
            }

            long remaining = deadline - System.nanoTime();
            if (remaining <= 0) {
                future.cancel(true);
                record(TransferResult.error(
                        requestId,
                        "Timeout after " + timeoutMillis + " ms"));
                continue;
            }

            try {
                TransferResult result = future.get(
                        remaining,
                        TimeUnit.NANOSECONDS);
                if (result == null) {
                    result = TransferResult.error(
                            requestId,
                            "Task returned null result");
                }
                record(result);
            } catch (TimeoutException timeout) {
                future.cancel(true);
                record(TransferResult.error(
                        requestId,
                        "Timeout after " + timeoutMillis + " ms"));
            } catch (ExecutionException failure) {
                Throwable cause = failure.getCause() == null
                        ? failure
                        : failure.getCause();
                record(TransferResult.error(
                        requestId,
                        "ExecutionException: "
                                + cause.getClass().getSimpleName()
                                + (cause.getMessage() == null
                                ? ""
                                : ": " + cause.getMessage())));
            } catch (CancellationException cancelled) {
                record(TransferResult.error(
                        requestId,
                        "Task was cancelled"));
            } catch (InterruptedException interruptedException) {
                interrupted = true;
                Thread.currentThread().interrupt();
                future.cancel(true);
                record(TransferResult.error(
                        requestId,
                        "Interrupted while waiting for the result"));
            }
        }

        finishedNanos = System.nanoTime();
    }

    private void record(TransferResult result) {
        TransferResult previous = results.putIfAbsent(
                result.requestId(),
                result);
        if (previous != null) {
            return;
        }

        resolved.incrementAndGet();
        switch (result.status()) {
            case SUCCESS -> success.incrementAndGet();
            case REJECTED -> {
                if (result.rejectionReason() == RejectionReason.OVERLOAD) {
                    overloadRejected.incrementAndGet();
                } else {
                    businessRejected.incrementAndGet();
                }
            }
            case ERROR -> technicalErrors.incrementAndGet();
        }
        updatePeakPending();
    }

    private void updatePeakPending() {
        int current = received.get() - resolved.get();
        peakPending.accumulateAndGet(current, Math::max);
    }

    public Optional<TransferResult> result(String requestId) {
        return Optional.ofNullable(results.get(requestId));
    }

    public Map<String, TransferResult> results() {
        return Map.copyOf(results);
    }

    public Set<String> workerThreads() {
        return Set.copyOf(workerThreads);
    }

    public DispatcherMetrics metrics() {
        long end = finishedNanos == 0L ? System.nanoTime() : finishedNanos;
        long duration = TimeUnit.NANOSECONDS.toMillis(
                Math.max(0L, end - startedNanos));
        return new DispatcherMetrics(
                received.get(),
                submitted.get(),
                completed.get(),
                resolved.get(),
                success.get(),
                businessRejected.get(),
                technicalErrors.get(),
                overloadRejected.get(),
                workerThreads.size(),
                peakPending.get(),
                duration);
    }
}
