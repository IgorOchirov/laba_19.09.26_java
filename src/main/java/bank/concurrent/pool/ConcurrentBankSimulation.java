package bank.concurrent.pool;

import bank.concurrent.AmountMath;
import bank.concurrent.ConcurrentBank;
import bank.domain.AccountNumber;
import bank.domain.DebitAccount;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

/**
 * Оркестратор симуляции: создаёт банк и пул, принимает заявки, собирает
 * результаты, останавливает монитор и все исполнители.
 */
public final class ConcurrentBankSimulation {

    private ConcurrentBankSimulation() {
    }

    public static SimulationRunResult run(SimulationSettings settings)
            throws InterruptedException {
        List<AccountNumber> accountNumbers =
                accountNumbers(settings.accountCount());
        ConcurrentBank bank = createBank(
                accountNumbers,
                settings.initialBalance());
        double initialTotal = bank.totalBalance();
        List<TransferOrder> orders = OrderGenerator.generate(
                accountNumbers,
                settings);

        ExecutorService executor = ExecutorFactory.create(
                settings.mode(),
                settings.fixedPoolSize(),
                settings.overloadWorkers(),
                settings.overloadQueueCapacity());

        TransferDispatcher dispatcher = new TransferDispatcher(
                new ConcurrentBankTransferOperation(bank),
                executor);

        DispatcherMonitor monitor = null;
        if (settings.monitorEnabled()) {
            monitor = new DispatcherMonitor(
                    dispatcher,
                    bank,
                    initialTotal,
                    settings.monitorIntervalMillis(),
                    System.out::println);
        }

        long started = System.nanoTime();
        dispatcher.start();
        if (monitor != null) {
            monitor.start();
        }

        boolean[] executorTerminated = {false};
        try {
            for (TransferOrder order : orders) {
                dispatcher.submit(order);
            }
        } finally {
            dispatcher.stopAccepting();
            try {
                dispatcher.collectResults(settings.collectTimeoutMillis());
            } finally {
                if (monitor != null) {
                    monitor.stop();
                }
                executorTerminated[0] = shutdown(executor);
            }
        }

        long durationMillis = TimeUnit.NANOSECONDS.toMillis(
                System.nanoTime() - started);
        double finalTotal = bank.totalBalance();
        DispatcherMetrics metrics = dispatcher.metrics();

        List<String> sampleWorkers = orders.stream()
                .map(order -> dispatcher.result(order.id()))
                .flatMap(Optional::stream)
                .map(TransferResult::workerThread)
                .filter(worker -> !worker.isBlank())
                .distinct()
                .limit(5)
                .toList();

        boolean monitorStopped = monitor == null
                || (monitor.isTaskCancelled() && monitor.isTerminated());

        CombinedReport asyncReport = buildAsyncReport(dispatcher, bank);

        return new SimulationRunResult(
                settings,
                initialTotal,
                finalTotal,
                metrics,
                sampleWorkers,
                AmountMath.approximatelyEqual(initialTotal, finalTotal),
                metrics.allResolved(),
                metrics.statusCountsConsistent(),
                metrics.submissionAccountingConsistent(),
                monitorStopped,
                executorTerminated[0],
                durationMillis,
                asyncReport);
    }

    private static CombinedReport buildAsyncReport(
            TransferDispatcher dispatcher,
            ConcurrentBank bank) {
        ExecutorService reportExecutor = Executors.newFixedThreadPool(
                4,
                new NamedThreadFactory("report-worker-", true));
        try {
            return new AsyncReportService()
                    .combinedReport(dispatcher, bank, reportExecutor)
                    .join();
        } catch (RuntimeException failure) {
            return CombinedReport.failed(
                    "report generation failed: "
                            + failure.getClass().getSimpleName()
                            + (failure.getMessage() == null
                            ? ""
                            : ": " + failure.getMessage()));
        } finally {
            reportExecutor.shutdownNow();
            try {
                reportExecutor.awaitTermination(2, TimeUnit.SECONDS);
            } catch (InterruptedException interrupted) {
                Thread.currentThread().interrupt();
            }
        }
    }

    public static List<AccountNumber> accountNumbers(int count) {
        if (count < 2) {
            throw new IllegalArgumentException(
                    "At least two accounts are required");
        }
        List<AccountNumber> numbers = new ArrayList<>(count);
        for (int index = 0; index < count; index++) {
            numbers.add(new AccountNumber(String.format(
                    Locale.ROOT,
                    "1%09d",
                    index)));
        }
        return List.copyOf(numbers);
    }

    public static ConcurrentBank createBank(
            List<AccountNumber> accountNumbers,
            double initialBalance) {
        ConcurrentBank bank = new ConcurrentBank();
        for (int index = 0; index < accountNumbers.size(); index++) {
            bank.addAccount(new DebitAccount(
                    accountNumbers.get(index),
                    "Client " + (index + 1),
                    initialBalance));
        }
        return bank;
    }

    private static boolean shutdown(ExecutorService executor) {
        executor.shutdown();
        try {
            if (!executor.awaitTermination(10, TimeUnit.SECONDS)) {
                executor.shutdownNow();
                return executor.awaitTermination(5, TimeUnit.SECONDS);
            }
            return true;
        } catch (InterruptedException interrupted) {
            executor.shutdownNow();
            Thread.currentThread().interrupt();
            return false;
        }
    }
}
