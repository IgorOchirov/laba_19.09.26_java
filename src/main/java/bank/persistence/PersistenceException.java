package bank.persistence;

/**
 * Инфраструктурная ошибка работы с БД. Клиентский код не должен путать её с
 * бизнес-отказом «счёт не найден» или «недостаточно средств».
 */
public class PersistenceException extends RuntimeException {

    public PersistenceException(String message) {
        super(message);
    }

    public PersistenceException(String message, Throwable cause) {
        super(message, cause);
    }
}
