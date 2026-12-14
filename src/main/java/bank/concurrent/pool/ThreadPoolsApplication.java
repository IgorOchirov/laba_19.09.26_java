package bank.concurrent.pool;

import java.util.List;
import java.util.Locale;

/**
 * Консольный сценарий практики 27–28.
 *
 * <p>Режимы: {@code single}, {@code fixed}, {@code cached}, {@code overload},
 * {@code compare}, {@code virtual}, {@code all}. Приложение не вызывает
 * {@code System.exit()}: все исполнители и монитор останавливаются штатно.</p>
 */
public final class ThreadPoolsApplication {

    private ThreadPoolsApplication() {
    }

    public static void main(String[] args) {
        String mode = args.length == 0
                ? "fixed"
                : args[0].trim().toLowerCase(Locale.ROOT);

        try {
            switch (mode) {
                case "single", "fixed", "cached", "overload" ->
                        runOne(mode);
                case "compare" -> runComparison();
                case "virtual" -> runVirtualExperiment();
                case "all" -> {
                    runComparison();
                    runOne("overload");
                    runVirtualExperiment();
                }
                default -> printUsage(mode);
            }
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            System.out.println("Simulation interrupted; executors were shut down.");
        }
    }

    private static void runOne(String mode) throws InterruptedException {
        SimulationSettings settings = SimulationSettings.defaults()
                .withMode(parseMode(mode));
        if (settings.mode() == ExecutionMode.OVERLOAD) {
            // Задержка делает насыщение ограниченной очереди предсказуемым.
            settings = settings.withDelay(10);
        }

        SimulationRunResult result = ConcurrentBankSimulation.run(settings);
        printRun(result);
    }

    private static void runComparison() throws InterruptedException {
        List<SimulationRunResult> results = StrategyComparison.compare(
                SimulationSettings.defaults().withDelay(2));
        for (SimulationRunResult result : results) {
            printRun(result);
        }
        System.out.print(StrategyComparison.formatTable(results));
    }

    private static void runVirtualExperiment() throws InterruptedException {
        List<VirtualThreadsExperiment.ExperimentResult> results =
                VirtualThreadsExperiment.compare(1_000, 20, 8);
        System.out.print(VirtualThreadsExperiment.formatTable(results));
        System.out.println();
        System.out.println("Fixed pool reuses a small number of platform threads and queues the rest.");
        System.out.println("Virtual threads overlap the sleeps because waiting is cheap;");
        System.out.println("this is not CPU acceleration, and a real database/API still limits throughput.");
    }

    private static void printRun(SimulationRunResult result) {
        DispatcherMetrics metrics = result.metrics();
        SimulationSettings settings = result.settings();

        System.out.println();
        System.out.println("=== THREAD POOL SIMULATION: "
                + settings.mode() + " ===");
        System.out.println("Orders: " + settings.orderCount()
                + " (assignment requires at least 1000)");
        System.out.println("Accounts: " + settings.accountCount()
                + ", initial balance: " + settings.initialBalance());
        System.out.println("Received: " + metrics.received());
        System.out.println("Submitted to executor: " + metrics.submitted());
        System.out.println("Completed tasks: " + metrics.completed());
        System.out.println("Resolved requests: " + metrics.resolved()
                + ", pending: " + metrics.pending());
        System.out.println("SUCCESS: " + metrics.success());
        System.out.println("REJECTED (business): " + metrics.businessRejected());
        System.out.println("ERROR (technical): " + metrics.technicalErrors());
        System.out.println("REJECTED (overload): " + metrics.overloadRejected());
        System.out.println("Unique worker threads: "
                + metrics.uniqueWorkerThreads()
                + ", sample: " + result.sampleWorkerThreads());
        System.out.println("Peak pending: " + metrics.peakPending());
        System.out.println("Bank total: initial=" + result.initialTotal()
                + ", final=" + result.finalTotal()
                + ", invariant=" + (result.invariantOk() ? "OK" : "BROKEN"));
        System.out.println("All accepted requests resolved: "
                + result.allRequestsResolved());
        System.out.println("Status counts consistent: "
                + result.statusCountsConsistent());
        System.out.println("Received = submitted + overload: "
                + result.submissionAccountingConsistent());
        System.out.println("Monitor stopped: " + result.monitorStopped());
        System.out.println("Executor terminated: "
                + result.executorTerminated());
        System.out.println("Duration: " + result.durationMillis() + " ms");
        System.out.print(result.asyncReport().format());
    }

    private static ExecutionMode parseMode(String value) {
        return switch (value) {
            case "single" -> ExecutionMode.SINGLE;
            case "fixed" -> ExecutionMode.FIXED;
            case "cached" -> ExecutionMode.CACHED;
            case "overload" -> ExecutionMode.OVERLOAD;
            case "virtual" -> ExecutionMode.VIRTUAL;
            default -> throw new IllegalArgumentException(
                    "Unknown mode: " + value);
        };
    }

    private static void printUsage(String unknown) {
        System.out.println("Unknown mode: " + unknown);
        System.out.println("Usage: java -cp target/classes "
                + ThreadPoolsApplication.class.getName()
                + " [single|fixed|cached|overload|compare|virtual|all]");
    }
}
