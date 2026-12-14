package bank.concurrent.pool;

/**
 * Итоговый статус заявки. Требование практики: SUCCESS, REJECTED или ERROR.
 */
public enum RequestStatus {
    SUCCESS,
    REJECTED,
    ERROR
}
