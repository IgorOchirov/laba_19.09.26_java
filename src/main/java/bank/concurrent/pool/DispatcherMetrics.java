package bank.concurrent.pool;

/**
 * Согласованный набор метрик диспетчера на момент вызова.
 *
 * @param received            сколько заявок поступило в диспетчер
 * @param submitted           сколько передано исполнителю
 * @param completed           сколько задач фактически завершилось (включая ошибки)
 * @param resolved            сколько заявок получило итоговый статус
 * @param success             успешные переводы
 * @param businessRejected    бизнес-отказы (недостаточно средств, плохая сумма и т.п.)
 * @param technicalErrors     технические ошибки, включая ExecutionException/timeout
 * @param overloadRejected    отказы из-за перегрузки исполнителя
 * @param uniqueWorkerThreads число уникальных имён worker threads
 * @param peakPending         максимальное наблюдённое число неразрешённых заявок
 * @param durationMillis      время от старта диспетчера до последнего сбора
 */
public record DispatcherMetrics(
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

    public int pending() {
        return received - resolved;
    }

    public int resolvedStatuses() {
        return success + businessRejected + technicalErrors + overloadRejected;
    }

    public boolean allResolved() {
        return received == resolved;
    }

    public boolean statusCountsConsistent() {
        return resolved == resolvedStatuses();
    }

    public boolean submissionAccountingConsistent() {
        return received == submitted + overloadRejected;
    }
}
