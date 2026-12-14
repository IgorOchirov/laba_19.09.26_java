package bank.domain;

public abstract class BankAccount implements Identifiable<AccountNumber> {

    private final AccountNumber number;
    private final String owner;
    private double balance;
    private boolean closed;

    protected BankAccount(AccountNumber number, String owner, double initialBalance) {
        this(number, owner, initialBalance, false, false);
    }

    /**
     * Конструктор для восстановления счёта из БД. В отличие от обычного
     * создания, он не запрещает отрицательный баланс (у кредитного счёта
     * баланс может уйти в минус в пределах лимита) и принимает признак
     * закрытия.
     */
    protected BankAccount(
            AccountNumber number,
            String owner,
            double balance,
            boolean closed,
            boolean restoring) {
        if (number == null) {
            throw new IllegalArgumentException("Номер счёта не может быть null");
        }
        if (owner == null || owner.isBlank()) {
            throw new IllegalArgumentException("Владелец счёта не может быть пустым");
        }
        if (!restoring && balance < 0) {
            throw new IllegalArgumentException("Начальный баланс не может быть отрицательным");
        }

        this.number = number;
        this.owner = owner;
        this.balance = balance;
        this.closed = closed;
    }

    public synchronized void deposit(double amount) {
        ensureOpen();
        if (amount <= 0) {
            throw new IllegalArgumentException("Amount must be positive");
        }
        increaseBalance(amount);
    }

    public synchronized void withdraw(double amount) {
        ensureOpen();
        if (amount <= 0) {
            throw new IllegalArgumentException("Amount must be positive");
        }
        if (amount > getAvailableAmount()) {
            throw new InsufficientFundsException("Insufficient funds");
        }
        decreaseBalance(amount);
    }

    public synchronized boolean isClosed() {
        return closed;
    }

    /**
     * Помечает счёт закрытым. История операций при этом сохраняется, а счёт
     * перестаёт принимать пополнения и списания.
     */
    public synchronized void markClosed() {
        closed = true;
    }

    private void ensureOpen() {
        if (closed) {
            throw new IllegalStateException("Account is closed");
        }
    }

    protected abstract double getAvailableAmount();

    public synchronized double getBalance() {
        return balance;
    }

    @Override
    public AccountNumber getId() {
        return number;
    }

    public AccountNumber getNumber() {
        return number;
    }

    public String getOwner() {
        return owner;
    }

    @Override
    public synchronized String toString() {
        return getClass().getSimpleName() + "{\n" +
                " number='" + number.value() + "',\n" +
                " owner='" + owner + "',\n" +
                " balance=" + balance + "\n" +
                "}";
    }

    @Override
    public boolean equals(Object obj) {
        // instanceof, а не getClass: счета разных типов с одним номером равны
        if (this == obj) {
            return true;
        }
        if (!(obj instanceof BankAccount)) {
            return false;
        }
        BankAccount other = (BankAccount) obj;
        return number.equals(other.number);
    }

    @Override
    public int hashCode() {
        return number.hashCode();
    }

    protected synchronized void increaseBalance(double amount) {
        balance += amount;
    }

    protected synchronized void decreaseBalance(double amount) {
        balance -= amount;
    }
}
