package bank.persistence.jpa;

import bank.persistence.SqlMoney;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * JPA-сущность отдельной истории отклонённых и технически неуспешных попыток.
 */
@Entity
@Table(name = "transfer_attempts")
public class TransferAttemptEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "from_account_number", length = 20)
    private String fromAccountNumber;

    @Column(name = "to_account_number", length = 20)
    private String toAccountNumber;

    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal amount;

    @Column(nullable = false, length = 20)
    private String status;

    @Column(nullable = false, length = 500)
    private String reason;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    public TransferAttemptEntity() {
    }

    public static TransferAttemptEntity create(
            String from,
            String to,
            double amount,
            String status,
            String reason) {
        TransferAttemptEntity entity = new TransferAttemptEntity();
        entity.fromAccountNumber = from;
        entity.toAccountNumber = to;
        entity.amount = SqlMoney.toDecimal(amount);
        entity.status = status;
        entity.reason = reason == null || reason.isBlank() ? "Rejected" : reason;
        if (entity.reason.length() > 500) {
            entity.reason = entity.reason.substring(0, 500);
        }
        return entity;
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

    public String getFromAccountNumber() {
        return fromAccountNumber;
    }

    public String getToAccountNumber() {
        return toAccountNumber;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public String getStatus() {
        return status;
    }

    public String getReason() {
        return reason;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
