package bank.concurrent.pool;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Этап 2: сравнение single/fixed/cached на одинаковой нагрузке.
 *
 * <p>Для чистоты эксперимента монитор отключён: он добавляет фоновую работу,
 * которая не относится к стратегии исполнения. Банк, заявки, задержка и seed
 * одинаковы во всех трёх прогонах.</p>
 */
public final class StrategyComparison {

    private StrategyComparison() {
    }

    public static List<SimulationRunResult> compare(
            SimulationSettings base) throws InterruptedException {
        List<SimulationRunResult> results = new ArrayList<>();
        for (ExecutionMode mode : List.of(
                ExecutionMode.SINGLE,
                ExecutionMode.FIXED,
                ExecutionMode.CACHED)) {
            results.add(ConcurrentBankSimulation.run(
                    base.withMode(mode).withMonitor(false)));
        }
        return List.copyOf(results);
    }

    public static String formatTable(List<SimulationRunResult> results) {
        StringBuilder table = new StringBuilder();
        table.append("=== EXECUTOR STRATEGY COMPARISON ===")
                .append(System.lineSeparator());
        table.append(String.format(
                Locale.ROOT,
                "%-8s %10s %9s %12s %9s %9s %8s %9s %10s%n",
                "Mode",
                "Duration",
                "Workers",
                "PeakPending",
                "Success",
                "Business",
                "Errors",
                "Overload",
                "Invariant"));
        for (SimulationRunResult result : results) {
            DispatcherMetrics metrics = result.metrics();
            table.append(String.format(
                    Locale.ROOT,
                    "%-8s %8d ms %9d %12d %9d %9d %8d %9d %10s%n",
                    result.settings().mode(),
                    result.durationMillis(),
                    metrics.uniqueWorkerThreads(),
                    metrics.peakPending(),
                    metrics.success(),
                    metrics.businessRejected(),
                    metrics.technicalErrors(),
                    metrics.overloadRejected(),
                    result.invariantOk() ? "OK" : "BROKEN"));
        }
        return table.toString();
    }
}
