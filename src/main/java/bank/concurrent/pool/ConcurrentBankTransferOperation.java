package bank.concurrent.pool;

import bank.concurrent.ConcurrentBank;

/**
 * Банковская операция поверх потокобезопасного {@link ConcurrentBank}.
 *
 * <p>Имитация задержки выполняется до обращения к банку, чтобы все стратегии
 * исполнения получали одинаковую нагрузку. Техническая ошибка выбрасывается
 * намеренно — её должен поймать сборщик результатов через
 * {@code ExecutionException}.</p>
 */
public final class ConcurrentBankTransferOperation implements TransferOperation {

    private final ConcurrentBank bank;

    public ConcurrentBankTransferOperation(ConcurrentBank bank) {
        this.bank = bank;
    }

    @Override
    public TransferResult execute(TransferOrder order) throws Exception {
        if (order == null) {
            throw new IllegalArgumentException("Order must not be null");
        }
        if (order.simulatedDelayMillis() > 0) {
            Thread.sleep(order.simulatedDelayMillis());
        }
        if (order.failWithException()) {
            throw new IllegalStateException(
                    "Simulated technical failure for " + order.id());
        }

        ConcurrentBank.TransferExecution execution = bank.transferDetailed(
                order.from(),
                order.to(),
                order.amount());

        return switch (execution.failure()) {
            case NONE -> TransferResult.success(order.id(), execution.message());
            case TECHNICAL_ERROR -> TransferResult.error(order.id(), execution.message());
            default -> TransferResult.businessRejected(order.id(), execution.message());
        };
    }
}
