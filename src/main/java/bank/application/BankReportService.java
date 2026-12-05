package bank.application;

import bank.BankReports;
import bank.domain.AccountNumber;
import bank.domain.BankAccount;
import bank.domain.Transaction;

import java.util.List;
import java.util.Map;

/**
 * Этап 2: отдельный сервис аналитики. Не участвует в переводах.
 */
public class BankReportService {

    private final BankReports reports;

    public BankReportService() {
        this(new BankReports());
    }

    public BankReportService(BankReports reports) {
        if (reports == null) {
            throw new IllegalArgumentException("Reports must not be null");
        }
        this.reports = reports;
    }

    public Map<AccountNumber, Integer> countByAccount(List<Transaction> transactions) {
        return reports.countByAccount(transactions);
    }

    public Map<AccountNumber, Double> totalAmountByAccount(List<Transaction> transactions) {
        return reports.totalAmountByAccount(transactions);
    }

    public double totalBalance(List<? extends BankAccount> accounts) {
        return accounts.stream()
                .mapToDouble(BankAccount::getBalance)
                .sum();
    }
}
