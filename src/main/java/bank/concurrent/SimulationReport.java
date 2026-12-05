package bank.concurrent;

/**
 * Итог одного запуска симуляции.
 */
public record SimulationReport(
        double initialTotal,
        double finalTotal,
        int successfulTransfers,
        int failedTransfers,
        int totalAttempts,
        boolean invariantOk,
        boolean allWorkersStopped,
        long durationMillis) {
}
