package bank.concurrent.pool;

/**
 * Параметры одного прогона симуляции. {@code orderCount} по умолчанию
 * удовлетворяет требованию «не менее 1000 заявок», {@code accountCount} —
 * требованию «не менее 5 счетов».
 */
public record SimulationSettings(
        int orderCount,
        int accountCount,
        double initialBalance,
        ExecutionMode mode,
        int fixedPoolSize,
        int overloadWorkers,
        int overloadQueueCapacity,
        long simulatedDelayMillis,
        boolean monitorEnabled,
        long monitorIntervalMillis,
        long collectTimeoutMillis,
        long randomSeed,
        int invalidEveryNth) {

    public SimulationSettings {
        if (orderCount < 1) {
            throw new IllegalArgumentException("Order count must be positive");
        }
        if (accountCount < 2) {
            throw new IllegalArgumentException(
                    "At least two accounts are required");
        }
        if (!Double.isFinite(initialBalance) || initialBalance < 0) {
            throw new IllegalArgumentException(
                    "Initial balance must be a non-negative finite number");
        }
        if (mode == null) {
            throw new IllegalArgumentException("Mode must not be null");
        }
        if (fixedPoolSize < 1) {
            throw new IllegalArgumentException(
                    "Fixed pool size must be positive");
        }
        if (overloadWorkers < 1) {
            throw new IllegalArgumentException(
                    "Overload workers must be positive");
        }
        if (overloadQueueCapacity < 1) {
            throw new IllegalArgumentException(
                    "Overload queue capacity must be positive");
        }
        if (simulatedDelayMillis < 0) {
            throw new IllegalArgumentException(
                    "Simulated delay must not be negative");
        }
        if (monitorIntervalMillis < 1) {
            throw new IllegalArgumentException(
                    "Monitor interval must be positive");
        }
        if (collectTimeoutMillis < 1) {
            throw new IllegalArgumentException(
                    "Collect timeout must be positive");
        }
        if (invalidEveryNth < 1) {
            throw new IllegalArgumentException(
                    "Invalid-every-nth must be positive");
        }
    }

    public static SimulationSettings defaults() {
        return new SimulationSettings(
                1_000,
                6,
                100_000,
                ExecutionMode.FIXED,
                ExecutorFactory.DEFAULT_FIXED_POOL_SIZE,
                ExecutorFactory.DEFAULT_OVERLOAD_WORKERS,
                ExecutorFactory.DEFAULT_OVERLOAD_QUEUE_CAPACITY,
                2,
                true,
                500,
                30_000,
                42L,
                10);
    }

    public SimulationSettings withMode(ExecutionMode newMode) {
        return new SimulationSettings(
                orderCount,
                accountCount,
                initialBalance,
                newMode,
                fixedPoolSize,
                overloadWorkers,
                overloadQueueCapacity,
                simulatedDelayMillis,
                monitorEnabled,
                monitorIntervalMillis,
                collectTimeoutMillis,
                randomSeed,
                invalidEveryNth);
    }

    public SimulationSettings withMonitor(boolean enabled) {
        return new SimulationSettings(
                orderCount,
                accountCount,
                initialBalance,
                mode,
                fixedPoolSize,
                overloadWorkers,
                overloadQueueCapacity,
                simulatedDelayMillis,
                enabled,
                monitorIntervalMillis,
                collectTimeoutMillis,
                randomSeed,
                invalidEveryNth);
    }

    public SimulationSettings withOrderCount(int newOrderCount) {
        return new SimulationSettings(
                newOrderCount,
                accountCount,
                initialBalance,
                mode,
                fixedPoolSize,
                overloadWorkers,
                overloadQueueCapacity,
                simulatedDelayMillis,
                monitorEnabled,
                monitorIntervalMillis,
                collectTimeoutMillis,
                randomSeed,
                invalidEveryNth);
    }

    public SimulationSettings withDelay(long delayMillis) {
        return new SimulationSettings(
                orderCount,
                accountCount,
                initialBalance,
                mode,
                fixedPoolSize,
                overloadWorkers,
                overloadQueueCapacity,
                delayMillis,
                monitorEnabled,
                monitorIntervalMillis,
                collectTimeoutMillis,
                randomSeed,
                invalidEveryNth);
    }

    public SimulationSettings withCollectTimeout(long timeoutMillis) {
        return new SimulationSettings(
                orderCount,
                accountCount,
                initialBalance,
                mode,
                fixedPoolSize,
                overloadWorkers,
                overloadQueueCapacity,
                simulatedDelayMillis,
                monitorEnabled,
                monitorIntervalMillis,
                timeoutMillis,
                randomSeed,
                invalidEveryNth);
    }

    public SimulationSettings withRandomSeed(long newSeed) {
        return new SimulationSettings(
                orderCount,
                accountCount,
                initialBalance,
                mode,
                fixedPoolSize,
                overloadWorkers,
                overloadQueueCapacity,
                simulatedDelayMillis,
                monitorEnabled,
                monitorIntervalMillis,
                collectTimeoutMillis,
                newSeed,
                invalidEveryNth);
    }
}
