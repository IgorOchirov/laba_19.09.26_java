package bank;

import bank.domain.*;
import bank.ports.*;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BankReportsTest {

    private final BankReports reports = new BankReports();

    @Test
    void emptyJournalProducesEmptyReports() {
        assertAll(
                () -> assertTrue(reports.countByAccount(List.of()).isEmpty()),
                () -> assertTrue(reports.totalAmountByAccount(List.of()).isEmpty())
        );
    }

    @Test
    void singleAccountIsCountedAndSummed() {
        AccountNumber number = new AccountNumber("1111111111");
        List<Transaction> transactions = List.of(transaction(number, 1_000));

        assertAll(
                () -> assertEquals(1, reports.countByAccount(transactions).get(number).intValue()),
                () -> assertEquals(1_000, reports.totalAmountByAccount(transactions).get(number), 0.0001)
        );
    }

    @Test
    void severalAccountsAreReportedSeparately() {
        AccountNumber first = new AccountNumber("1111111111");
        AccountNumber second = new AccountNumber("2222222222");
        List<Transaction> transactions = List.of(
                transaction(first, 100),
                transaction(second, 200)
        );

        Map<AccountNumber, Integer> counts = reports.countByAccount(transactions);

        assertAll(
                () -> assertEquals(2, counts.size()),
                () -> assertEquals(1, counts.get(first).intValue()),
                () -> assertEquals(1, counts.get(second).intValue())
        );
    }

    @Test
    void severalOperationsOfSameAccountAreAggregated() {
        AccountNumber number = new AccountNumber("1111111111");
        List<Transaction> transactions = List.of(
                transaction(number, 100),
                transaction(number, 200),
                transaction(number, 300)
        );

        assertAll(
                () -> assertEquals(3, reports.countByAccount(transactions).get(number).intValue()),
                () -> assertEquals(600, reports.totalAmountByAccount(transactions).get(number), 0.0001)
        );
    }

    @Test
    void equalAccountNumbersAggregateIntoOneEntry() {
        AccountNumber first = new AccountNumber("1111111111");
        AccountNumber second = new AccountNumber("1111111111");
        List<Transaction> transactions = List.of(
                transaction(first, 100),
                transaction(second, 200)
        );

        Map<AccountNumber, Integer> counts = reports.countByAccount(transactions);
        Map<AccountNumber, Double> totals = reports.totalAmountByAccount(transactions);

        assertAll(
                () -> assertEquals(1, counts.size()),
                () -> assertEquals(2, counts.get(first).intValue()),
                () -> assertEquals(1, totals.size()),
                () -> assertEquals(300, totals.get(first), 0.0001)
        );
    }

    private Transaction transaction(AccountNumber number, double amount) {
        return new Transaction(
                1L,
                TransactionType.TRANSFER,
                number,
                amount,
                TransactionStatus.SUCCESS
        );
    }
}
