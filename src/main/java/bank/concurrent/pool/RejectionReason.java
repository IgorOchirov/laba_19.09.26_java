package bank.concurrent.pool;

/**
 * Причина статуса REJECTED. Перегрузка исполнителя учитывается отдельно
 * от бизнес-отказа банковской логики.
 */
public enum RejectionReason {
    BUSINESS,
    OVERLOAD
}
