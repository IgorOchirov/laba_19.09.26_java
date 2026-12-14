package bank.persistence.jpa;

import bank.domain.AccountNumber;
import bank.domain.Transaction;
import bank.domain.TransactionStatus;
import bank.domain.TransactionType;
import jakarta.persistence.EntityManager;

/**
 * Общая вставка записи журнала в текущую JPA-транзакцию.
 */
final class JpaJournalWriter {

    private JpaJournalWriter() {
    }

    static Transaction append(
            EntityManager entityManager,
            TransactionType type,
            AccountNumber account,
            AccountNumber counterparty,
            double amount,
            TransactionStatus status,
            String description) {
        JournalEntryEntity entity = JournalEntryEntity.create(
                type, account, counterparty, amount, status, description);
        entityManager.persist(entity);
        entityManager.flush();
        return entity.toDomain();
    }
}
