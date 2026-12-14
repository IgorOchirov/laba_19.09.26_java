package bank.persistence.jdbc;

import bank.domain.AccountNumber;

/**
 * Управляемая точка имитации сбоя после списания, но до зачисления.
 *
 * <p>В рабочем режиме используется {@link #none()}. Тест подставляет
 * реализацию, которая бросает исключение, и проверяет, что rollback вернул оба
 * баланса и не оставил успешной записи в журнале.</p>
 */
@FunctionalInterface
public interface TransferFailureInjector {

    void afterDebit(AccountNumber from, AccountNumber to, double amount);

    static TransferFailureInjector none() {
        return (from, to, amount) -> {
        };
    }
}
