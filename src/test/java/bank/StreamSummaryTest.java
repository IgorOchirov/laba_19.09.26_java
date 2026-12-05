package bank;

import bank.domain.*;
import bank.ports.*;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Этап 3: map отделяет доменную модель от представления.
 */
class StreamSummaryTest {

    private Repository<AccountNumber, BankAccount> accounts;
    private BankService bank;

    @BeforeEach
    void setUp() {
        accounts = new InMemoryRepository<>();
        bank = new BankService(accounts, transferService());
        bank.openAccount(new DebitAccount(new AccountNumber("1111111111"), "Иванов", 1_000));
        bank.openAccount(new CreditAccount(new AccountNumber("2222222222"), "Сидоров", 5_000, 10_000));
    }

    @Test
    void convertsTypeAndBalanceCorrectly() {
        List<AccountSummary> summaries = bank.getAccountSummaries();

        assertAll(
                () -> assertEquals(2, summaries.size()),
                () -> assertTrue(summaries.contains(
                        new AccountSummary(new AccountNumber("1111111111"), "DebitAccount", 1_000))),
                () -> assertTrue(summaries.contains(
                        new AccountSummary(new AccountNumber("2222222222"), "CreditAccount", 5_000)))
        );
    }

    @Test
    void preservesSourceOrder() {
        List<String> expected = new ArrayList<>();
        for (BankAccount account : accounts.findAll()) {
            expected.add(account.getNumber().value() + ":" + account.getClass().getSimpleName());
        }

        List<String> actual = new ArrayList<>();
        for (AccountSummary summary : bank.getAccountSummaries()) {
            actual.add(summary.number().value() + ":" + summary.type());
        }

        assertEquals(expected, actual);
    }

    @Test
    void emptyRepositoryProducesEmptySummaryList() {
        BankService emptyBank = new BankService(new InMemoryRepository<>(), transferService());

        assertTrue(emptyBank.getAccountSummaries().isEmpty());
    }

    @Test
    void sourceRepositoryIsNotChanged() {
        bank.getAccountSummaries();

        assertEquals(2, accounts.size());
    }

    private TransferService transferService() {
        return new TransferService(
                new NoCommission(),
                new FakeNotificationService(),
                new BlockedAccountRegistry(),
                new TransactionJournal()
        );
    }
}
