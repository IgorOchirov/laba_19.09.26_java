package bank.concurrent;

import bank.domain.AccountNumber;
import bank.domain.BankAccount;
import bank.domain.InsufficientFundsException;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Банк для многопоточной симуляции.
 *
 * <p>Счета защищены монитором самого {@link BankAccount} (deposit/withdraw/
 * getBalance synchronized). Перевод захватывает два счёта в едином глобальном
 * порядке — по строковому номеру счёта. Это исключает circular wait.</p>
 *
 * <p>Счётчики успешных/неуспешных операций — {@link AtomicInteger}, поэтому
 * обновления из клиентских потоков не теряются.</p>
 */
public class ConcurrentBank {

    /**
     * Причина, по которой перевод не был выполнен. Нужна диспетчеру заявок,
     * чтобы отличать бизнес-отказ от технической ошибки.
     */
    public enum TransferFailure {
        NONE,
        NULL_ACCOUNT,
        SAME_ACCOUNT,
        INVALID_AMOUNT,
        UNKNOWN_ACCOUNT,
        INSUFFICIENT_FUNDS,
        TECHNICAL_ERROR
    }

    /**
     * Подробный итог одной попытки перевода.
     */
    public record TransferExecution(TransferFailure failure, String message) {

        public TransferExecution {
            Objects.requireNonNull(failure, "Failure must not be null");
            Objects.requireNonNull(message, "Message must not be null");
        }

        public boolean success() {
            return failure == TransferFailure.NONE;
        }
    }

    /**
     * Согласованный снимок одного счёта.
     */
    public record AccountSnapshot(
            AccountNumber number,
            String owner,
            double balance) {

        public AccountSnapshot {
            Objects.requireNonNull(number, "Number must not be null");
            Objects.requireNonNull(owner, "Owner must not be null");
        }
    }

    private static final Comparator<BankAccount> ACCOUNT_ORDER =
            Comparator.comparing(account -> account.getId().value());

    private final Map<AccountNumber, BankAccount> accounts = new HashMap<>();
    private final Object accountsLock = new Object();

    private final AtomicInteger successfulTransfers = new AtomicInteger();
    private final AtomicInteger failedTransfers = new AtomicInteger();
    private final AtomicInteger totalAttempts = new AtomicInteger();

    public ConcurrentBank() {
    }

    public ConcurrentBank(Collection<BankAccount> initialAccounts) {
        Objects.requireNonNull(initialAccounts, "Accounts must not be null");
        initialAccounts.forEach(this::addAccount);
    }

    public void addAccount(BankAccount account) {
        Objects.requireNonNull(account, "Account must not be null");
        synchronized (accountsLock) {
            BankAccount previous = accounts.putIfAbsent(account.getId(), account);
            if (previous != null) {
                throw new IllegalArgumentException(
                        "Duplicate account number: " + account.getId().value());
            }
        }
    }

    public BankAccount findAccount(AccountNumber number) {
        if (number == null) {
            return null;
        }
        synchronized (accountsLock) {
            return accounts.get(number);
        }
    }

    public List<BankAccount> accountsSnapshot() {
        synchronized (accountsLock) {
            return new ArrayList<>(accounts.values());
        }
    }

    /**
     * Атомарный перевод: либо деньги списаны и зачислены, либо не изменено
     * ничего. Оба счёта блокируются в глобальном порядке.
     */
    public boolean transfer(
            AccountNumber fromNumber,
            AccountNumber toNumber,
            double amount) {
        return transferDetailed(fromNumber, toNumber, amount).success();
    }

    /**
     * Атомарный перевод с подробной причиной отказа. Счётчики попыток
     * обновляются здесь же, поэтому {@link #transfer} и этот метод можно
     * использовать взаимозаменяемо.
     */
    public TransferExecution transferDetailed(
            AccountNumber fromNumber,
            AccountNumber toNumber,
            double amount) {
        totalAttempts.incrementAndGet();

        TransferFailure failure;
        try {
            failure = doTransfer(fromNumber, toNumber, amount);
        } catch (RuntimeException technicalError) {
            failure = TransferFailure.TECHNICAL_ERROR;
        }

        if (failure == TransferFailure.NONE) {
            successfulTransfers.incrementAndGet();
        } else {
            failedTransfers.incrementAndGet();
        }
        return new TransferExecution(failure, messageFor(failure));
    }

    private TransferFailure doTransfer(
            AccountNumber fromNumber,
            AccountNumber toNumber,
            double amount) {
        if (fromNumber == null || toNumber == null) {
            return TransferFailure.NULL_ACCOUNT;
        }
        if (fromNumber.equals(toNumber)) {
            return TransferFailure.SAME_ACCOUNT;
        }
        if (!Double.isFinite(amount) || amount <= 0) {
            return TransferFailure.INVALID_AMOUNT;
        }

        BankAccount from = findAccount(fromNumber);
        BankAccount to = findAccount(toNumber);
        if (from == null || to == null) {
            return TransferFailure.UNKNOWN_ACCOUNT;
        }
        if (from.getId().equals(to.getId())) {
            return TransferFailure.SAME_ACCOUNT;
        }

        BankAccount first = ACCOUNT_ORDER.compare(from, to) <= 0 ? from : to;
        BankAccount second = first == from ? to : from;

        synchronized (first) {
            synchronized (second) {
                try {
                    from.withdraw(amount);
                } catch (InsufficientFundsException insufficientFunds) {
                    return TransferFailure.INSUFFICIENT_FUNDS;
                }
                try {
                    to.deposit(amount);
                } catch (RuntimeException failure) {
                    // откат, чтобы не потерять деньги при сбое зачисления
                    from.deposit(amount);
                    throw failure;
                }
                return TransferFailure.NONE;
            }
        }
    }

    private static String messageFor(TransferFailure failure) {
        return switch (failure) {
            case NONE -> "Transfer completed";
            case NULL_ACCOUNT -> "Source and target accounts are required";
            case SAME_ACCOUNT -> "Source and target accounts must differ";
            case INVALID_AMOUNT -> "Amount must be a positive finite number";
            case UNKNOWN_ACCOUNT -> "Account not found";
            case INSUFFICIENT_FUNDS -> "Insufficient funds";
            case TECHNICAL_ERROR -> "Technical error during transfer";
        };
    }

    /**
     * Согласованный итог: все счета блокируются в том же глобальном порядке,
     * что и при переводе, поэтому монитор не видит промежуточное состояние.
     */
    public double totalBalance() {
        double total = 0.0;
        for (AccountSnapshot account : consistentSnapshot()) {
            total += account.balance();
        }
        return total;
    }

    /**
     * Атомарный снимок всех счетов. Счета блокируются в глобальном порядке,
     * поэтому сумма снимка всегда согласована с переводами.
     */
    public List<AccountSnapshot> consistentSnapshot() {
        List<BankAccount> snapshot = accountsSnapshot();
        snapshot.sort(ACCOUNT_ORDER);

        List<AccountSnapshot> result = new ArrayList<>(snapshot.size());
        collectSnapshot(snapshot, 0, result);
        return List.copyOf(result);
    }

    private void collectSnapshot(
            List<BankAccount> snapshot,
            int index,
            List<AccountSnapshot> result) {
        if (index == snapshot.size()) {
            return;
        }
        BankAccount account = snapshot.get(index);
        synchronized (account) {
            result.add(new AccountSnapshot(
                    account.getId(),
                    account.getOwner(),
                    account.getBalance()));
            collectSnapshot(snapshot, index + 1, result);
        }
    }

    public int successfulTransfers() {
        return successfulTransfers.get();
    }

    public int failedTransfers() {
        return failedTransfers.get();
    }

    public int totalAttempts() {
        return totalAttempts.get();
    }
}
