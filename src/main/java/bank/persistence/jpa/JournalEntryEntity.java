package bank.persistence.jpa;

import bank.domain.AccountNumber;
import bank.domain.Transaction;
import bank.domain.TransactionStatus;
import bank.domain.TransactionType;
import bank.persistence.SqlMoney;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * JPA-сущность журнала успешных операций (таблица transactions).
 */
@Entity
@Table(name = "transactions")
public class JournalEntryEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(name = "transaction_type", nullable = false, length = 20)
    private TransactionType type;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private TransactionStatus status;

    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal amount;

    @Column(name = "from_account_number", length = 20)
    private String fromAccountNumber;

    @Column(name = "to_account_number", length = 20)
    private String toAccountNumber;

    @Column(length = 500)
    private String description;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    public JournalEntryEntity() {
    }

    public static JournalEntryEntity create(
            TransactionType type,
            AccountNumber account,
            AccountNumber counterparty,
            double amount,
            TransactionStatus status,
            String description) {
        if (type == null || account == null) {
            throw new IllegalArgumentException("Type and account must not be null");
        }
        if (type == TransactionType.TRANSFER && counterparty == null) {
            throw new IllegalArgumentException("Transfer requires a counterparty");
        }
        JournalEntryEntity entity = new JournalEntryEntity();
        entity.type = type;
        entity.status = status;
        entity.amount = SqlMoney.toDecimal(amount);
        entity.description = description;
        entity.fromAccountNumber = type == TransactionType.DEPOSIT
                ? null
                : account.value();
        entity.toAccountNumber = type == TransactionType.WITHDRAWAL
                ? null
                : (type == TransactionType.TRANSFER
                        ? counterparty.value()
                        : account.value());
        return entity;
    }

    public Transaction toDomain() {
        AccountNumber account;
        AccountNumber counterparty;
        switch (type) {
            case DEPOSIT -> {
                account = new AccountNumber(toAccountNumber);
                counterparty = null;
            }
            case WITHDRAWAL -> {
                account = new AccountNumber(fromAccountNumber);
                counterparty = null;
            }
            case TRANSFER -> {
                account = new AccountNumber(fromAccountNumber);
                counterparty = new AccountNumber(toAccountNumber);
            }
            default -> throw new IllegalStateException("Unknown transaction type: " + type);
        }
        return new Transaction(
                id,
                type,
                account,
                SqlMoney.toDouble(amount),
                status,
                counterparty,
                createdAt,
                description);
    }

    @PrePersist
    void beforeInsert() {
        if (createdAt == null) {
            createdAt = Instant.now();
        }
    }

    public Long getId() {
        return id;
    }

    public TransactionType getType() {
        return type;
    }

    public TransactionStatus getStatus() {
        return status;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public String getFromAccountNumber() {
        return fromAccountNumber;
    }

    public String getToAccountNumber() {
        return toAccountNumber;
    }

    public String getDescription() {
        return description;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
