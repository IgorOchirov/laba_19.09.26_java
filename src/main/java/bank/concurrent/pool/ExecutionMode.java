package bank.concurrent.pool;

/**
 * Стратегии исполнения, которые сравниваются в практике.
 */
public enum ExecutionMode {
    SINGLE,
    FIXED,
    CACHED,
    OVERLOAD,
    VIRTUAL
}
