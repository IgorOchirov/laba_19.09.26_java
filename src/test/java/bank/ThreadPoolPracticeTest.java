package bank;

import bank.concurrent.ConcurrentBank;
import bank.concurrent.pool.AsyncReportService;
import bank.concurrent.pool.BankSnapshot;
import bank.concurrent.pool.CombinedReport;
import bank.concurrent.pool.ConcurrentBankSimulation;
import bank.concurrent.pool.DispatcherMetrics;
import bank.concurrent.pool.DispatcherMonitor;
import bank.concurrent.pool.ExecutionMode;
import bank.concurrent.pool.ExecutionStatistics;
import bank.concurrent.pool.ReportPart;
import bank.concurrent.pool.SimulationRunResult;
import bank.concurrent.pool.SimulationSettings;
import bank.concurrent.pool.StrategyComparison;
import bank.concurrent.pool.TransferDispatcher;
import bank.concurrent.pool.TransferOperation;
import bank.concurrent.pool.TransferOrder;
import bank.concurrent.pool.TransferResult;
import bank.concurrent.pool.VirtualThreadsExperiment;
import bank.domain.AccountNumber;
import bank.domain.DebitAccount;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Практика 27–28: диспетчер, пулы, Future, перегрузка, отчёт и virtual threads.
 */
class ThreadPoolPracticeTest {

    private static final AccountNumber A = new AccountNumber("1111111111");
    private static final AccountNumber B = new AccountNumber("2222222222");

    @Test
    void dispatcherProcessesThousandOrdersAndResolvesEachOnce() throws Exception {
        SimulationSettings settings = SimulationSettings.defaults()
                .withMode(ExecutionMode.FIXED)
                .withOrderCount(1_000)
                .withDelay(0)
                .withMonitor(false)
                .withCollectTimeout(20_000);

        SimulationRunResult result = ConcurrentBankSimulation.run(settings);
        DispatcherMetrics metrics = result.metrics();

        assertAll(
                () -> assertEquals(1_000, metrics.received()),
                () -> assertEquals(1_000, metrics.resolved()),
                () -> assertTrue(metrics.allResolved()),
                () -> assertTrue(metrics.statusCountsConsistent()),
                () -> assertEquals(
                        metrics.received(),
                        metrics.submitted() + metrics.overloadRejected()),
                () -> assertTrue(metrics.success() > 0),
                () -> assertTrue(metrics.businessRejected() > 0),
                () -> assertTrue(metrics.technicalErrors() >= 1),
                () -> assertEquals(0, metrics.overloadRejected()),
                () -> assertTrue(metrics.uniqueWorkerThreads() >= 1),
                () -> assertTrue(metrics.uniqueWorkerThreads() <= 4),
                () -> assertEquals(0, metrics.pending()),
                () -> assertEquals(
                        result.initialTotal(),
                        result.finalTotal(),
                        0.0001),
                () -> assertTrue(result.invariantOk()),
                () -> assertTrue(result.allRequestsResolved()),
                () -> assertTrue(result.statusCountsConsistent()),
                () -> assertTrue(result.submissionAccountingConsistent()),
                () -> assertTrue(result.monitorStopped()),
                () -> assertTrue(result.executorTerminated()),
                () -> assertTrue(result.asyncReport().complete()),
                () -> assertTrue(result.successful())
        );
    }

    @Test
    void overloadRejectionsStaySeparateFromBusinessRejections() throws Exception {
        SimulationSettings settings = SimulationSettings.defaults()
                .withMode(ExecutionMode.OVERLOAD)
                .withOrderCount(60)
                .withDelay(20)
                .withMonitor(false)
                .withCollectTimeout(10_000);

        SimulationRunResult result = ConcurrentBankSimulation.run(settings);
        DispatcherMetrics metrics = result.metrics();

        assertAll(
                () -> assertTrue(metrics.overloadRejected() > 0),
                () -> assertTrue(metrics.submitted() >= 1),
                () -> assertTrue(metrics.businessRejected() > 0),
                () -> assertEquals(
                        metrics.received(),
                        metrics.submitted() + metrics.overloadRejected()),
                () -> assertEquals(metrics.received(), metrics.resolved()),
                () -> assertTrue(metrics.statusCountsConsistent()),
                () -> assertEquals(
                        metrics.resolved(),
                        metrics.success()
                                + metrics.businessRejected()
                                + metrics.technicalErrors()
                                + metrics.overloadRejected()),
                () -> assertTrue(result.invariantOk()),
                () -> assertTrue(result.executorTerminated())
        );
    }

    @Test
    void executionExceptionIsStoredAsTechnicalError() throws Exception {
        ExecutorService executor = Executors.newFixedThreadPool(2);
        TransferOperation failing = order -> {
            throw new IllegalStateException("boom");
        };
        TransferDispatcher dispatcher = new TransferDispatcher(failing, executor);

        try {
            dispatcher.start();
            dispatcher.submit(TransferOrder.of("ERR-1", A, B, 10.0));
            dispatcher.stopAccepting();
            dispatcher.collectResults(5_000);

            TransferResult result = dispatcher.result("ERR-1").orElseThrow();
            assertAll(
                    () -> assertEquals(
                            bank.concurrent.pool.RequestStatus.ERROR,
                            result.status()),
                    () -> assertTrue(result.message().contains("ExecutionException")),
                    () -> assertTrue(result.message().contains("boom")),
                    () -> assertEquals(
                            1,
                            dispatcher.metrics().technicalErrors()),
                    () -> assertTrue(dispatcher.metrics().allResolved())
            );
        } finally {
            executor.shutdownNow();
        }
    }

    @Test
    void timeoutIsStoredAsTechnicalErrorAndTaskIsCancelled() throws Exception {
        ExecutorService executor = Executors.newSingleThreadExecutor();
        TransferOperation slow = order -> {
            Thread.sleep(500);
            return TransferResult.success(order.id(), "late");
        };
        TransferDispatcher dispatcher = new TransferDispatcher(slow, executor);

        try {
            dispatcher.start();
            dispatcher.submit(TransferOrder.of("SLOW-1", A, B, 10.0));
            dispatcher.stopAccepting();

            long started = System.nanoTime();
            dispatcher.collectResults(50);
            long elapsedMillis = TimeUnit.NANOSECONDS.toMillis(
                    System.nanoTime() - started);

            TransferResult result = dispatcher.result("SLOW-1").orElseThrow();
            assertAll(
                    () -> assertEquals(
                            bank.concurrent.pool.RequestStatus.ERROR,
                            result.status()),
                    () -> assertTrue(result.message().contains("Timeout")),
                    () -> assertTrue(elapsedMillis < 1_000),
                    () -> assertTrue(dispatcher.metrics().allResolved())
            );
        } finally {
            executor.shutdownNow();
        }
    }

    @Test
    void scheduledMonitorReportsAndStops() throws Exception {
        ConcurrentBank bank = bankWithTwoAccounts();
        ExecutorService executor = Executors.newFixedThreadPool(2);
        TransferDispatcher dispatcher = new TransferDispatcher(
                new bank.concurrent.pool.ConcurrentBankTransferOperation(bank),
                executor);
        List<String> lines = Collections.synchronizedList(new ArrayList<>());
        DispatcherMonitor monitor = new DispatcherMonitor(
                dispatcher,
                bank,
                bank.totalBalance(),
                20,
                lines::add);

        try {
            dispatcher.start();
            monitor.start();
            for (int index = 0; index < 10; index++) {
                dispatcher.submit(TransferOrder.delayed(
                        "MON-" + index,
                        A,
                        B,
                        100.0,
                        5));
            }
            dispatcher.stopAccepting();
            dispatcher.collectResults(5_000);
            monitor.stop();

            assertAll(
                    () -> assertTrue(lines.stream()
                            .anyMatch(line -> line.startsWith(
                                    "[MONITOR] received="))),
                    () -> assertTrue(lines.stream()
                            .anyMatch(line -> line.contains("invariant=OK"))),
                    () -> assertTrue(monitor.isTaskCancelled()),
                    () -> assertTrue(monitor.isTerminated()),
                    () -> assertEquals(
                            "[MONITOR] stopped",
                            lines.get(lines.size() - 1))
            );
        } finally {
            monitor.stop();
            executor.shutdownNow();
        }
    }

    @Test
    void dispatcherRejectsOrdersAfterStopAccepting() {
        ExecutorService executor = Executors.newSingleThreadExecutor();
        TransferDispatcher dispatcher = new TransferDispatcher(
                order -> TransferResult.success(order.id(), "ok"),
                executor);

        try {
            dispatcher.start();
            dispatcher.stopAccepting();

            assertThrows(
                    IllegalStateException.class,
                    () -> dispatcher.submit(TransferOrder.of(
                            "STOP-1",
                            A,
                            B,
                            1.0)));
        } finally {
            executor.shutdownNow();
        }
    }

    @Test
    void virtualThreadsUseMoreThreadsThanFixedPool() throws Exception {
        List<VirtualThreadsExperiment.ExperimentResult> results =
                VirtualThreadsExperiment.compare(40, 10, 2);
        VirtualThreadsExperiment.ExperimentResult fixed = results.get(0);
        VirtualThreadsExperiment.ExperimentResult virtual = results.get(1);

        assertAll(
                () -> assertEquals("FIXED", fixed.mode()),
                () -> assertEquals("VIRTUAL", virtual.mode()),
                () -> assertEquals(40, fixed.completed()),
                () -> assertEquals(40, virtual.completed()),
                () -> assertTrue(fixed.uniqueThreads() >= 1),
                () -> assertTrue(fixed.uniqueThreads() <= 2),
                () -> assertEquals(40, virtual.uniqueThreads()),
                () -> assertTrue(
                        virtual.uniqueThreads() > fixed.uniqueThreads())
        );
    }

    @Test
    void strategyComparisonKeepsInvariantsAndPoolProperties() throws Exception {
        SimulationSettings base = SimulationSettings.defaults()
                .withOrderCount(60)
                .withDelay(0)
                .withMonitor(false)
                .withCollectTimeout(10_000);

        List<SimulationRunResult> results = StrategyComparison.compare(base);

        assertEquals(3, results.size());
        for (SimulationRunResult result : results) {
            assertAll(
                    () -> assertTrue(result.invariantOk()),
                    () -> assertTrue(result.allRequestsResolved()),
                    () -> assertTrue(result.statusCountsConsistent()),
                    () -> assertTrue(result.executorTerminated())
            );
        }

        SimulationRunResult single = results.get(0);
        SimulationRunResult fixed = results.get(1);
        SimulationRunResult cached = results.get(2);

        assertAll(
                () -> assertEquals(ExecutionMode.SINGLE,
                        single.settings().mode()),
                () -> assertEquals(1,
                        single.metrics().uniqueWorkerThreads()),
                () -> assertTrue(
                        fixed.metrics().uniqueWorkerThreads() >= 1
                                && fixed.metrics().uniqueWorkerThreads() <= 4),
                () -> assertTrue(cached.metrics().uniqueWorkerThreads() >= 1)
        );
    }

    @Test
    void combinedReportMarksMissingPartWithoutFakeZeroBalance() {
        ConcurrentBank bank = bankWithTwoAccounts();
        BankSnapshot snapshot = BankSnapshot.from(bank);
        ExecutionStatistics statistics = new ExecutionStatistics(
                10, 10, 10, 10, 7, 1, 1, 1, 2, 10, 15);
        AsyncReportService service = new AsyncReportService();

        CompletableFuture<ReportPart<ExecutionStatistics>> failedStatistics =
                CompletableFuture.completedFuture(
                        ReportPart.failure("statistics source unavailable"));
        CompletableFuture<ReportPart<BankSnapshot>> bankPart =
                CompletableFuture.completedFuture(ReportPart.success(snapshot));

        CombinedReport incomplete = service
                .combine(failedStatistics, bankPart)
                .join();

        assertAll(
                () -> assertFalse(incomplete.complete()),
                () -> assertFalse(incomplete.statistics().present()),
                () -> assertTrue(incomplete.bank().present()),
                () -> assertTrue(incomplete.format().contains(
                        "Statistics: UNAVAILABLE")),
                () -> assertTrue(incomplete.format().contains(
                        "REPORT IS INCOMPLETE")),
                () -> assertFalse(incomplete.format().contains("total=0"))
        );

        CombinedReport complete = service.combine(
                        CompletableFuture.completedFuture(
                                ReportPart.success(statistics)),
                        bankPart)
                .join();

        assertAll(
                () -> assertTrue(complete.complete()),
                () -> assertNotNull(complete.statistics().value()),
                () -> assertEquals(
                        200_000.0,
                        complete.bank().value().totalBalance(),
                        0.0001)
        );
    }

    @Test
    void detailedTransferClassifiesFailuresAndKeepsInvariant() {
        ConcurrentBank bank = bankWithTwoAccounts();

        ConcurrentBank.TransferExecution success = bank.transferDetailed(
                A, B, 1_000);
        ConcurrentBank.TransferExecution insufficient = bank.transferDetailed(
                A, B, 1_000_000);
        ConcurrentBank.TransferExecution unknown = bank.transferDetailed(
                A, new AccountNumber("9999999999"), 1);
        ConcurrentBank.TransferExecution invalid = bank.transferDetailed(
                A, B, 0);
        ConcurrentBank.TransferExecution same = bank.transferDetailed(
                A, A, 1);
        ConcurrentBank.TransferExecution nullAccount = bank.transferDetailed(
                null, B, 1);

        assertAll(
                () -> assertEquals(
                        ConcurrentBank.TransferFailure.NONE,
                        success.failure()),
                () -> assertEquals(
                        ConcurrentBank.TransferFailure.INSUFFICIENT_FUNDS,
                        insufficient.failure()),
                () -> assertEquals(
                        ConcurrentBank.TransferFailure.UNKNOWN_ACCOUNT,
                        unknown.failure()),
                () -> assertEquals(
                        ConcurrentBank.TransferFailure.INVALID_AMOUNT,
                        invalid.failure()),
                () -> assertEquals(
                        ConcurrentBank.TransferFailure.SAME_ACCOUNT,
                        same.failure()),
                () -> assertEquals(
                        ConcurrentBank.TransferFailure.NULL_ACCOUNT,
                        nullAccount.failure()),
                () -> assertEquals(6, bank.totalAttempts()),
                () -> assertEquals(1, bank.successfulTransfers()),
                () -> assertEquals(5, bank.failedTransfers()),
                () -> assertEquals(200_000, bank.totalBalance(), 0.0001),
                () -> assertEquals(2, bank.consistentSnapshot().size())
        );
    }

    @Test
    void countersRemainConsistentUnderManyDispatchedOrders() throws Exception {
        AtomicInteger executed = new AtomicInteger();
        SimulationSettings settings = SimulationSettings.defaults()
                .withMode(ExecutionMode.FIXED)
                .withOrderCount(200)
                .withDelay(0)
                .withMonitor(false);
        SimulationRunResult result = ConcurrentBankSimulation.run(settings);
        executed.set(result.metrics().completed());

        assertAll(
                () -> assertEquals(200, result.metrics().received()),
                () -> assertEquals(200, result.metrics().resolved()),
                () -> assertEquals(
                        result.metrics().submitted(),
                        executed.get()),
                () -> assertEquals(
                        result.metrics().resolved(),
                        result.metrics().resolvedStatuses())
        );
    }

    private static ConcurrentBank bankWithTwoAccounts() {
        return new ConcurrentBank(List.of(
                new DebitAccount(A, "Иванов", 100_000),
                new DebitAccount(B, "Петров", 100_000)
        ));
    }
}
