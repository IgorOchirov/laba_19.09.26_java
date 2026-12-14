package bank.persistence.jpa;

import bank.domain.AccountNumber;
import bank.domain.AccountType;
import bank.domain.BankAccount;
import bank.domain.CreditAccount;
import bank.domain.DebitAccount;
import bank.domain.SavingsAccount;
import bank.persistence.SqlMoney;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * JPA-сущность, отображённая на ту же таблицу accounts, что и JDBC-репозиторий.
 * Доменная модель остаётся отдельной: сущность преобразуется в BankAccount.
 */
@Entity
@Table(name = "accounts")
public class AccountEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "account_number", nullable = false, unique = true, length = 20)
    private String accountNumber;

    @Column(nullable = false, length = 200)
    private String owner;

    @Enumerated(EnumType.STRING)
    @Column(name = "account_type", nullable = false, length = 20)
    private AccountType accountType;

    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal balance;

    @Column(name = "credit_limit", precision = 19, scale = 2)
    private BigDecimal creditLimit;

    @Column(name = "minimum_balance", precision = 19, scale = 2)
    private BigDecimal minimumBalance;

    @Column(nullable = false)
    private boolean closed;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Version
    @Column(nullable = false)
    private long version;

    public AccountEntity() {
    }

    public static AccountEntity fromDomain(BankAccount account) {
        AccountEntity entity = new AccountEntity();
        entity.applyDomain(account);
        return entity;
    }

    public void applyDomain(BankAccount account) {
        this.accountNumber = account.getNumber().value();
        this.owner = account.getOwner();
        this.closed = account.isClosed();
        this.balance = SqlMoney.toDecimal(account.getBalance());

        if (account instanceof DebitAccount) {
            this.accountType = AccountType.DEBIT;
            this.creditLimit = null;
            this.minimumBalance = null;
        } else if (account instanceof CreditAccount credit) {
            this.accountType = AccountType.CREDIT;
            this.creditLimit = SqlMoney.toDecimal(credit.getCreditLimit());
            this.minimumBalance = null;
        } else if (account instanceof SavingsAccount savings) {
            this.accountType = AccountType.SAVINGS;
            this.creditLimit = null;
            this.minimumBalance = SqlMoney.toDecimal(savings.getMinimumBalance());
        } else {
            throw new IllegalArgumentException(
                    "Unsupported account type: " + account.getClass().getName());
        }
    }

    public BankAccount toDomain() {
        AccountNumber number = new AccountNumber(accountNumber);
        double amount = SqlMoney.toDouble(balance);
        return switch (accountType) {
            case DEBIT -> DebitAccount.restore(number, owner, amount, closed);
            case CREDIT -> CreditAccount.restore(
                    number,
                    owner,
                    amount,
                    SqlMoney.toDouble(creditLimit),
                    closed);
            case SAVINGS -> SavingsAccount.restore(
                    number,
                    owner,
                    amount,
                    SqlMoney.toDouble(minimumBalance),
                    closed);
        };
    }

    @PrePersist
    void beforeInsert() {
        Instant now = Instant.now();
        if (createdAt == null) {
            createdAt = now;
        }
        updatedAt = now;
    }

    @PreUpdate
    void beforeUpdate() {
        updatedAt = Instant.now();
    }

    public Long getId() {
        return id;
    }

    public String getAccountNumber() {
        return accountNumber;
    }

    public void setAccountNumber(String accountNumber) {
        this.accountNumber = accountNumber;
    }

    public String getOwner() {
        return owner;
    }

    public void setOwner(String owner) {
        this.owner = owner;
    }

    public AccountType getAccountType() {
        return accountType;
    }

    public void setAccountType(AccountType accountType) {
        this.accountType = accountType;
    }

    public BigDecimal getBalance() {
        return balance;
    }

    public void setBalance(BigDecimal balance) {
        this.balance = balance;
    }

    public BigDecimal getCreditLimit() {
        return creditLimit;
    }

    public void setCreditLimit(BigDecimal creditLimit) {
        this.creditLimit = creditLimit;
    }

    public BigDecimal getMinimumBalance() {
        return minimumBalance;
    }

    public void setMinimumBalance(BigDecimal minimumBalance) {
        this.minimumBalance = minimumBalance;
    }

    public boolean isClosed() {
        return closed;
    }

    public void setClosed(boolean closed) {
        this.closed = closed;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Instant createdAt) {
        this.createdAt = createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(Instant updatedAt) {
        this.updatedAt = updatedAt;
    }

    public long getVersion() {
        return version;
    }

    public void setVersion(long version) {
        this.version = version;
    }
}
