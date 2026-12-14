package bank.dto;

import bank.domain.Transaction;

/**
 * Этап 1: DTO транзакции для внешнего представления.
 * Поля from/to являются строковыми, потому что внешний формат не обязан
 * совпадать с доменной моделью Transaction (у неё есть только один account).
 */
public record TransactionDto(
        long id,
        String from,
        String to,
        double amount,
        String status) {

    public static TransactionDto fromDomain(Transaction transaction) {
        if (transaction == null) {
            throw new IllegalArgumentException("Transaction must not be null");
        }
        String account = transaction.account() == null
                ? ""
                : transaction.account().value();
        String counterparty = transaction.counterparty() == null
                ? ""
                : transaction.counterparty().value();
        return new TransactionDto(
                transaction.id() == null ? 0L : transaction.id(),
                account,
                counterparty,
                transaction.amount(),
                transaction.status() == null ? "" : transaction.status().name()
        );
    }

    public static TransactionDto fromDomain(
            Transaction transaction,
            String from,
            String to) {
        if (transaction == null) {
            throw new IllegalArgumentException("Transaction must not be null");
        }
        return new TransactionDto(
                transaction.id() == null ? 0L : transaction.id(),
                from == null ? "" : from,
                to == null ? "" : to,
                transaction.amount(),
                transaction.status() == null ? "" : transaction.status().name()
        );
    }
}
