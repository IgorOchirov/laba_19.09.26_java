package bank.concurrent.pool;

/**
 * Статистика исполнения заявок — первая независимая часть итогового отчёта.
 */
public record ExecutionStatistics(
        int received,
        int submitted,
        int completed,
        int resolved,
        int success,
        int businessRejected,
        int technicalErrors,
        int overloadRejected,
        int uniqueWorkerThreads,
        int peakPending,
        long durationMillis) {

    public static ExecutionStatistics from(DispatcherMetrics metrics) {
        return new ExecutionStatistics(
                metrics.received(),
                metrics.submitted(),
                metrics.completed(),
                metrics.resolved(),
                metrics.success(),
                metrics.businessRejected(),
                metrics.technicalErrors(),
                metrics.overloadRejected(),
                metrics.uniqueWorkerThreads(),
                metrics.peakPending(),
                metrics.durationMillis());
    }

    public int pending() {
        return received - resolved;
    }

    public boolean allResolved() {
        return received == resolved;
    }

    public int resolvedStatuses() {
        return success + businessRejected + technicalErrors + overloadRejected;
    }

    public boolean statusCountsConsistent() {
        return resolved == resolvedStatuses();
    }
}
