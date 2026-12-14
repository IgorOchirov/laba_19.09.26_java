package bank.concurrent.pool;

/**
 * Банковская операция, которую диспетчер передаёт исполнителю.
 *
 * <p>Интерфейс отделяет логику перевода от организации исполнения: диспетчер
 * не знает, как именно банк выполняет перевод, а операция не знает, в каком
 * пуле она работает.</p>
 */
@FunctionalInterface
public interface TransferOperation {

    TransferResult execute(TransferOrder order) throws Exception;
}
