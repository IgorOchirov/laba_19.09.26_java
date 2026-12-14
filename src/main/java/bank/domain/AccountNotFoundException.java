package bank.domain;

/**
 * Бизнес-ошибка: счёт с указанным номером не найден в хранилище.
 * Отличается от инфраструктурной ошибки подключения к БД.
 */
public class AccountNotFoundException extends RuntimeException {

    public AccountNotFoundException(String message) {
        super(message);
    }

    public AccountNotFoundException(AccountNumber number) {
        this("Account not found: " + number.value());
    }
}
