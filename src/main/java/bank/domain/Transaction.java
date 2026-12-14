package bank.domain;

import java.time.Instant;

/**
 * Запись журнала успешных операций.
 *
 * <p>{@code account} — счёт, к которому относится операция: для пополнения это
 * получатель, для списания и перевода — отправитель. Для перевода
 * {@code counterparty} — получатель. Поля {@code createdAt} и
 * {@code description} появились в практике 29–30, когда журнал переехал в
 * PostgreSQL; пятиаргументный конструктор сохранён для обратной совместимости
 * с прежними тестами и демонстрациями.</p>
 */
public record Transaction(
        Long id,
        TransactionType type,
        AccountNumber account,
        double amount,
        TransactionStatus status,
        AccountNumber counterparty,
        Instant createdAt,
        String description)
        implements Identifiable<Long> {

    public Transaction(
            Long id,
            TransactionType type,
            AccountNumber account,
            double amount,
            TransactionStatus status) {
        this(id, type, account, amount, status, null, Instant.now(), null);
    }

    public Transaction(
            Long id,
            TransactionType type,
            AccountNumber account,
            double amount,
            TransactionStatus status,
            AccountNumber counterparty,
            Instant createdAt) {
        this(id, type, account, amount, status, counterparty, createdAt, null);
    }

    @Override
    public Long getId() {
        return id;
    }

    public Transaction withId(Long newId) {
        return new Transaction(
                newId, type, account, amount, status, counterparty, createdAt, description);
    }

    public Transaction withDescription(String newDescription) {
        return new Transaction(
                id, type, account, amount, status, counterparty, createdAt, newDescription);
    }
}
