package bank.persistence.jpa;

import bank.domain.AccountNumber;
import bank.domain.TransactionStatus;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.EntityTransaction;

/**
 * Отдельная история неуспешных попыток перевода для JPA-режима.
 */
public class JpaTransferAttemptRepository {

    private final EntityManagerFactory entityManagerFactory;

    public JpaTransferAttemptRepository(EntityManagerFactory entityManagerFactory) {
        if (entityManagerFactory == null) {
            throw new IllegalArgumentException("EntityManagerFactory must not be null");
        }
        this.entityManagerFactory = entityManagerFactory;
    }

    public void record(
            AccountNumber from,
            AccountNumber to,
            double amount,
            TransactionStatus status,
            String reason) {
        if (status != TransactionStatus.REJECTED && status != TransactionStatus.ERROR) {
            throw new IllegalArgumentException(
                    "Attempt status must be REJECTED or ERROR, but was " + status);
        }
        EntityManager entityManager = entityManagerFactory.createEntityManager();
        EntityTransaction transaction = entityManager.getTransaction();
        try {
            transaction.begin();
            entityManager.persist(TransferAttemptEntity.create(
                    from == null ? null : from.value(),
                    to == null ? null : to.value(),
                    amount,
                    status.name(),
                    reason));
            transaction.commit();
        } catch (RuntimeException failure) {
            JpaAccountRepository.rollback(transaction, failure);
            throw JpaAccountRepository.translate("Failed to record a transfer attempt", failure);
        } finally {
            entityManager.close();
        }
    }

    public long countByStatus(TransactionStatus status) {
        EntityManager entityManager = entityManagerFactory.createEntityManager();
        try {
            return entityManager
                    .createQuery("select count(a) from TransferAttemptEntity a"
                            + " where a.status = :status", Long.class)
                    .setParameter("status", status.name())
                    .getSingleResult();
        } catch (RuntimeException failure) {
            throw JpaAccountRepository.translate(
                    "Failed to count transfer attempts", failure);
        } finally {
            entityManager.close();
        }
    }
}
