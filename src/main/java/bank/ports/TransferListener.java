package bank.ports;

import bank.domain.Transaction;

/**
 * Порт-наблюдатель: получает событие о завершённом переводе (Observer).
 */
@FunctionalInterface
public interface TransferListener {

    void onTransferCompleted(Transaction transaction);
}
