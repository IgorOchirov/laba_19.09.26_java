package bank.concurrent.pool;

import java.util.List;

/**
 * Полный итог одного прогона: метрики диспетчера, проверки инварианта и
 * асинхронный отчёт.
 */
public record SimulationRunResult(
        SimulationSettings settings,
        double initialTotal,
        double finalTotal,
        DispatcherMetrics metrics,
        List<String> sampleWorkerThreads,
        boolean invariantOk,
        boolean allRequestsResolved,
        boolean statusCountsConsistent,
        boolean submissionAccountingConsistent,
        boolean monitorStopped,
        boolean executorTerminated,
        long durationMillis,
        CombinedReport asyncReport) {

    public SimulationRunResult {
        sampleWorkerThreads = List.copyOf(sampleWorkerThreads);
    }

    public boolean successful() {
        return invariantOk
                && allRequestsResolved
                && statusCountsConsistent
                && submissionAccountingConsistent
                && monitorStopped
                && executorTerminated;
    }
}
