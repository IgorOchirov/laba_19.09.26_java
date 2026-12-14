package bank.persistence.app;

import bank.domain.BankAccount;
import bank.domain.Transaction;

import java.util.List;
import java.util.Locale;

/**
 * Единое консольное представление счетов и журнала.
 */
public final class ConsolePrinter {

    private ConsolePrinter() {
    }

    public static void accounts(List<BankAccount> accounts) {
        if (accounts.isEmpty()) {
            System.out.println("  (no accounts)");
            return;
        }
        System.out.printf(Locale.ROOT, "  %-12s %-10s %-18s %12s %8s%n",
                "NUMBER", "TYPE", "OWNER", "BALANCE", "CLOSED");
        for (BankAccount account : accounts) {
            System.out.printf(Locale.ROOT, "  %-12s %-10s %-18s %12.2f %8s%n",
                    account.getNumber().value(),
                    account.getClass().getSimpleName(),
                    account.getOwner(),
                    account.getBalance(),
                    account.isClosed() ? "yes" : "no");
        }
    }

    public static void transactions(List<Transaction> transactions) {
        if (transactions.isEmpty()) {
            System.out.println("  (journal is empty)");
            return;
        }
        System.out.printf(Locale.ROOT, "  %-5s %-12s %-12s %-12s %10s %-9s %s%n",
                "ID", "TYPE", "FROM", "TO", "AMOUNT", "STATUS", "CREATED_AT");
        for (Transaction transaction : transactions) {
            System.out.printf(Locale.ROOT, "  %-5s %-12s %-12s %-12s %10.2f %-9s %s%n",
                    transaction.id(),
                    transaction.type(),
                    transaction.account() == null ? "-" : transaction.account().value(),
                    transaction.counterparty() == null ? "-" : transaction.counterparty().value(),
                    transaction.amount(),
                    transaction.status(),
                    transaction.createdAt());
        }
    }

    public static void account(BankAccount account) {
        accounts(List.of(account));
    }
}
