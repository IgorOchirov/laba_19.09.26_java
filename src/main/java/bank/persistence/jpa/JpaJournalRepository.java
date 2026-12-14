package bank.persistence.jpa;

import bank.domain.AccountNumber;
import bank.domain.Transaction;
import bank.persistence.PersistenceException;
import bank.persistence.SqlMoney;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/**
 * Чтение журнала успешных операций через JPA.
 */
public class JpaJournalRepository {

    private final EntityManagerFactory entityManagerFactory;

    public JpaJournalRepository(EntityManagerFactory entityManagerFactory) {
        if (entityManagerFactory == null) {
            throw new IllegalArgumentException("EntityManagerFactory must not be null");
        }
        this.entityManagerFactory = entityManagerFactory;
    }

    public List<Transaction> findAll() {
        EntityManager entityManager = entityManagerFactory.createEntityManager();
        try {
            List<JournalEntryEntity> entries = entityManager
                    .createQuery("select t from JournalEntryEntity t"
                            + " order by t.createdAt, t.id", JournalEntryEntity.class)
                    .getResultList();
            List<Transaction> result = new ArrayList<>(entries.size());
            for (JournalEntryEntity entry : entries) {
                result.add(entry.toDomain());
            }
            return result;
        } catch (RuntimeException failure) {
            throw JpaAccountRepository.translate("Failed to read the journal", failure);
        } finally {
            entityManager.close();
        }
    }

    public List<Transaction> findByAccount(AccountNumber number) {
        if (number == null) {
            throw new IllegalArgumentException("Account number must not be null");
        }
        EntityManager entityManager = entityManagerFactory.createEntityManager();
        try {
            List<JournalEntryEntity> entries = entityManager
                    .createQuery("select t from JournalEntryEntity t"
                            + " where t.fromAccountNumber = :number"
                            + " or t.toAccountNumber = :number"
                            + " order by t.createdAt, t.id", JournalEntryEntity.class)
                    .setParameter("number", number.value())
                    .getResultList();
            List<Transaction> result = new ArrayList<>(entries.size());
            for (JournalEntryEntity entry : entries) {
                result.add(entry.toDomain());
            }
            return result;
        } catch (RuntimeException failure) {
            throw JpaAccountRepository.translate(
                    "Failed to read the journal for " + number.value(), failure);
        } finally {
            entityManager.close();
        }
    }

    public double totalAmountForAccount(AccountNumber number) {
        if (number == null) {
            throw new IllegalArgumentException("Account number must not be null");
        }
        EntityManager entityManager = entityManagerFactory.createEntityManager();
        try {
            BigDecimal total = (BigDecimal) entityManager
                    .createQuery("select coalesce(sum(t.amount), 0) from JournalEntryEntity t"
                            + " where t.fromAccountNumber = :number"
                            + " or t.toAccountNumber = :number")
                    .setParameter("number", number.value())
                    .getSingleResult();
            return SqlMoney.toDouble(total);
        } catch (RuntimeException failure) {
            throw JpaAccountRepository.translate(
                    "Failed to calculate journal total for " + number.value(), failure);
        } finally {
            entityManager.close();
        }
    }

    public long count() {
        EntityManager entityManager = entityManagerFactory.createEntityManager();
        try {
            return entityManager
                    .createQuery("select count(t) from JournalEntryEntity t", Long.class)
                    .getSingleResult();
        } catch (RuntimeException failure) {
            throw JpaAccountRepository.translate("Failed to count journal entries", failure);
        } finally {
            entityManager.close();
        }
    }
}
