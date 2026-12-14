package bank.concurrent.pool;

import bank.concurrent.ConcurrentBank;

import java.util.List;

/**
 * Согласованное состояние банка — вторая независимая часть отчёта.
 */
public record BankSnapshot(
        double totalBalance,
        List<AccountBalance> accounts,
        long capturedAtMillis) {

    public BankSnapshot {
        accounts = List.copyOf(accounts);
    }

    public static BankSnapshot from(ConcurrentBank bank) {
        List<ConcurrentBank.AccountSnapshot> snapshot = bank.consistentSnapshot();
        List<AccountBalance> balances = snapshot.stream()
                .map(account -> new AccountBalance(
                        account.number(),
                        account.owner(),
                        account.balance()))
                .toList();

        double total = 0.0;
        for (AccountBalance account : balances) {
            total += account.balance();
        }
        return new BankSnapshot(total, balances, System.currentTimeMillis());
    }

    public int accountCount() {
        return accounts.size();
    }
}
