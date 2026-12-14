package bank.concurrent.pool;

import bank.concurrent.ConcurrentBank;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.Executor;

/**
 * Асинхронное построение итогового отчёта.
 *
 * <p>Две независимые операции запускаются через {@code supplyAsync} на явно
 * переданном executor. Объединение выполняется через
 * {@code thenCombineAsync} на том же executor. Внутри вычислений нет
 * последовательных блокирующих {@code get()}.</p>
 */
public final class AsyncReportService {

    public CompletableFuture<ReportPart<ExecutionStatistics>> statisticsAsync(
            TransferDispatcher dispatcher,
            Executor executor) {
        return CompletableFuture
                .supplyAsync(
                        () -> ExecutionStatistics.from(dispatcher.metrics()),
                        executor)
                .handle((value, error) -> error == null
                        ? ReportPart.success(value)
                        : ReportPart.failure(
                                "statistics failed: " + describe(error)));
    }

    public CompletableFuture<ReportPart<BankSnapshot>> bankSnapshotAsync(
            ConcurrentBank bank,
            Executor executor) {
        return CompletableFuture
                .supplyAsync(() -> BankSnapshot.from(bank), executor)
                .handle((value, error) -> error == null
                        ? ReportPart.success(value)
                        : ReportPart.failure(
                                "bank snapshot failed: " + describe(error)));
    }

    public CompletableFuture<CombinedReport> combinedReport(
            TransferDispatcher dispatcher,
            ConcurrentBank bank,
            Executor executor) {
        CompletableFuture<ReportPart<ExecutionStatistics>> statistics =
                statisticsAsync(dispatcher, executor);
        CompletableFuture<ReportPart<BankSnapshot>> snapshot =
                bankSnapshotAsync(bank, executor);

        return statistics.thenCombineAsync(
                snapshot,
                CombinedReport::new,
                executor);
    }

    /**
     * Объединение уже подготовленных частей. Нужно для проверки сценария,
     * когда один источник недоступен.
     */
    public CompletableFuture<CombinedReport> combine(
            CompletableFuture<ReportPart<ExecutionStatistics>> statistics,
            CompletableFuture<ReportPart<BankSnapshot>> bank) {
        return statistics.thenCombine(bank, CombinedReport::new);
    }

    private static String describe(Throwable error) {
        Throwable cause = error instanceof CompletionException
                && error.getCause() != null
                ? error.getCause()
                : error;
        String message = cause.getMessage();
        return cause.getClass().getSimpleName()
                + (message == null ? "" : ": " + message);
    }
}
