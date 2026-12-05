package bank.concurrent;

import bank.domain.AccountNumber;
import bank.domain.BankAccount;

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
        totalAttempts.incrementAndGet();

        boolean success;
        try {
            success = doTransfer(fromNumber, toNumber, amount);
        } catch (RuntimeException failure) {
            success = false;
        }

        if (success) {
            successfulTransfers.incrementAndGet();
        } else {
            failedTransfers.incrementAndGet();
        }
        return success;
    }

    private boolean doTransfer(
            AccountNumber fromNumber,
            AccountNumber toNumber,
            double amount) {
        if (fromNumber == null || toNumber == null) {
            return false;
        }
        if (fromNumber.equals(toNumber)) {
            return false;
        }
        if (!Double.isFinite(amount) || amount <= 0) {
            return false;
        }

        BankAccount from = findAccount(fromNumber);
        BankAccount to = findAccount(toNumber);
        if (from == null || to == null) {
            return false;
        }
        if (from.getId().equals(to.getId())) {
            return false;
        }

        BankAccount first = ACCOUNT_ORDER.compare(from, to) <= 0 ? from : to;
        BankAccount second = first == from ? to : from;

        synchronized (first) {
            synchronized (second) {
                from.withdraw(amount);
                try {
                    to.deposit(amount);
                } catch (RuntimeException failure) {
                    // откат, чтобы не потерять деньги при сбое зачисления
                    from.deposit(amount);
                    throw failure;
                }
                return true;
            }
        }
    }

    /**
     * Согласованный итог: все счета блокируются в том же глобальном порядке,
     * что и при переводе, поэтому монитор не видит промежуточное состояние.
     */
    public double totalBalance() {
        List<BankAccount> snapshot = accountsSnapshot();
        snapshot.sort(ACCOUNT_ORDER);
        return totalBalanceLocked(snapshot, 0);
    }

    private double totalBalanceLocked(List<BankAccount> snapshot, int index) {
        if (index == snapshot.size()) {
            return 0.0;
        }
        BankAccount account = snapshot.get(index);
        synchronized (account) {
            return account.getBalance() + totalBalanceLocked(snapshot, index + 1);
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
