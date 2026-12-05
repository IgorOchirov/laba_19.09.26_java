package bank.concurrent;

/**
 * Параметры запуска симуляции.
 */
public record SimulationConfig(
        int operationsPerClient,
        long bankMonitorIntervalMillis,
        long statisticsMonitorIntervalMillis) {

    public SimulationConfig {
        if (operationsPerClient < 1) {
            throw new IllegalArgumentException("Operations per client must be positive");
        }
        if (bankMonitorIntervalMillis < 1) {
            throw new IllegalArgumentException("Bank monitor interval must be positive");
        }
        if (statisticsMonitorIntervalMillis < 1) {
            throw new IllegalArgumentException("Statistics interval must be positive");
        }
    }

    public static SimulationConfig defaults() {
        return new SimulationConfig(100_000, 50, 50);
    }
}
