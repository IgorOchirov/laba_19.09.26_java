package bank.persistence.jpa;

import bank.domain.AccountNotFoundException;
import bank.domain.AccountNumber;
import bank.domain.BankAccount;
import bank.persistence.PersistenceException;
import bank.persistence.SqlMoney;
import bank.ports.AccountRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.EntityTransaction;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * JPA-реализация того же порта {@link AccountRepository}, что и JDBC.
 * Использует отдельный EntityManager на единицу работы.
 */
public class JpaAccountRepository implements AccountRepository {

    private final EntityManagerFactory entityManagerFactory;

    public JpaAccountRepository(EntityManagerFactory entityManagerFactory) {
        if (entityManagerFactory == null) {
            throw new IllegalArgumentException("EntityManagerFactory must not be null");
        }
        this.entityManagerFactory = entityManagerFactory;
    }

    @Override
    public Optional<BankAccount> findById(AccountNumber number) {
        if (number == null) {
            throw new IllegalArgumentException("Account number must not be null");
        }
        EntityManager entityManager = entityManagerFactory.createEntityManager();
        try {
            return findEntity(entityManager, number).map(AccountEntity::toDomain);
        } catch (RuntimeException failure) {
            throw translate("Failed to find account " + number.value(), failure);
        } finally {
            entityManager.close();
        }
    }

    @Override
    public void save(BankAccount account) {
        if (account == null) {
            throw new IllegalArgumentException("Account must not be null");
        }
        EntityManager entityManager = entityManagerFactory.createEntityManager();
        EntityTransaction transaction = entityManager.getTransaction();
        try {
            transaction.begin();
            AccountEntity entity = findEntity(entityManager, account.getNumber())
                    .orElse(null);
            if (entity == null) {
                entityManager.persist(AccountEntity.fromDomain(account));
            } else {
                entity.applyDomain(account);
            }
            transaction.commit();
        } catch (RuntimeException failure) {
            rollback(transaction, failure);
            throw translate("Failed to save account " + account.getNumber().value(), failure);
        } finally {
            entityManager.close();
        }
    }

    @Override
    public boolean deleteById(AccountNumber number) {
        if (number == null) {
            throw new IllegalArgumentException("Account number must not be null");
        }
        EntityManager entityManager = entityManagerFactory.createEntityManager();
        EntityTransaction transaction = entityManager.getTransaction();
        try {
            transaction.begin();
            AccountEntity entity = findEntity(entityManager, number).orElse(null);
            if (entity == null || entity.isClosed()) {
                transaction.commit();
                return false;
            }
            entity.setClosed(true);
            transaction.commit();
            return true;
        } catch (RuntimeException failure) {
            rollback(transaction, failure);
            throw translate("Failed to close account " + number.value(), failure);
        } finally {
            entityManager.close();
        }
    }

    @Override
    public List<BankAccount> findAll() {
        EntityManager entityManager = entityManagerFactory.createEntityManager();
        try {
            List<AccountEntity> entities = entityManager
                    .createQuery("select a from AccountEntity a order by a.id",
                            AccountEntity.class)
                    .getResultList();
            List<BankAccount> result = new ArrayList<>(entities.size());
            for (AccountEntity entity : entities) {
                result.add(entity.toDomain());
            }
            return result;
        } catch (RuntimeException failure) {
            throw translate("Failed to list accounts", failure);
        } finally {
            entityManager.close();
        }
    }

    public double totalBalance() {
        EntityManager entityManager = entityManagerFactory.createEntityManager();
        try {
            BigDecimal total = (BigDecimal) entityManager
                    .createNativeQuery("SELECT COALESCE(SUM(balance), 0) FROM accounts")
                    .getSingleResult();
            return SqlMoney.toDouble(total);
        } catch (RuntimeException failure) {
            throw translate("Failed to calculate total balance", failure);
        } finally {
            entityManager.close();
        }
    }

    /**
     * Демонстрация Dirty Checking: managed-сущность меняется в транзакции без
     * явного UPDATE/save. Hibernate сам выполняет UPDATE при flush/commit.
     *
     * @return значение, прочитанное новым EntityManager после commit
     */
    public double demonstrateDirtyChecking(AccountNumber number, double newBalance) {
        if (number == null) {
            throw new IllegalArgumentException("Account number must not be null");
        }

        EntityManager writer = entityManagerFactory.createEntityManager();
        EntityTransaction transaction = writer.getTransaction();
        try {
            transaction.begin();
            AccountEntity entity = findEntity(writer, number)
                    .orElseThrow(() -> new AccountNotFoundException(number));
            entity.setBalance(SqlMoney.toDecimal(newBalance));
            // Никакого entityManager.merge()/UPDATE: работает Dirty Checking.
            transaction.commit();
        } catch (RuntimeException failure) {
            rollback(transaction, failure);
            throw translate("Dirty checking update failed", failure);
        } finally {
            writer.close();
        }

        EntityManager reader = entityManagerFactory.createEntityManager();
        try {
            AccountEntity fresh = findEntity(reader, number)
                    .orElseThrow(() -> new AccountNotFoundException(number));
            return SqlMoney.toDouble(fresh.getBalance());
        } finally {
            reader.close();
        }
    }

    public EntityManagerFactory entityManagerFactory() {
        return entityManagerFactory;
    }

    static Optional<AccountEntity> findEntity(
            EntityManager entityManager,
            AccountNumber number) {
        return entityManager
                .createQuery("select a from AccountEntity a where a.accountNumber = :number",
                        AccountEntity.class)
                .setParameter("number", number.value())
                .getResultStream()
                .findFirst();
    }

    static void rollback(EntityTransaction transaction, RuntimeException failure) {
        if (transaction.isActive()) {
            try {
                transaction.rollback();
            } catch (RuntimeException rollbackFailure) {
                failure.addSuppressed(rollbackFailure);
            }
        }
    }

    static RuntimeException translate(String action, RuntimeException failure) {
        if (failure instanceof IllegalArgumentException
                || failure instanceof IllegalStateException
                || failure instanceof AccountNotFoundException
                || failure instanceof bank.domain.InsufficientFundsException
                || failure instanceof bank.domain.TransferLimitExceededException
                || failure instanceof PersistenceException) {
            return failure;
        }
        return new PersistenceException(action + ": " + failure.getMessage(), failure);
    }
}
