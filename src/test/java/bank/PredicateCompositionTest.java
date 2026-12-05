package bank;

import bank.domain.*;
import bank.ports.*;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.Predicate;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Этап 4: сложные запросы собираются из простых Predicate,
 * а фильтрация выполняется тем же BankService.findAccounts.
 */
class PredicateCompositionTest {

    private BlockedAccountRegistry blockedAccounts;
    private BankService bank;

    private Predicate<BankAccount> rich;
    private Predicate<BankAccount> notBlocked;
    private Predicate<BankAccount> debit;
    private Predicate<BankAccount> credit;

    @BeforeEach
    void setUp() {
        Repository<AccountNumber, BankAccount> accounts = new InMemoryRepository<>();
        blockedAccounts = new BlockedAccountRegistry();
        TransferService transfers = new TransferService(
                new NoCommission(),
                new FakeNotificationService(),
                blockedAccounts,
                new TransactionJournal()
        );
        bank = new BankService(accounts, transfers);

        bank.openAccount(new DebitAccount(new AccountNumber("1111111111"), "Иванов", 150_000));
        bank.openAccount(new DebitAccount(new AccountNumber("2222222222"), "Петров", 50_000));
        bank.openAccount(new CreditAccount(new AccountNumber("3333333333"), "Сидоров", 200_000, 10_000));
        bank.openAccount(new DebitAccount(new AccountNumber("4444444444"), "Смирнов", 120_000));
        blockedAccounts.block(new AccountNumber("4444444444"));

        rich = account -> account.getBalance() >= 100_000;
        notBlocked = account -> !blockedAccounts.isBlocked(account.getId());
        debit = DebitAccount.class::isInstance;
        credit = CreditAccount.class::isInstance;
    }

    @Test
    void accountsWithBalanceAtLeastGivenAmount() {
        Predicate<BankAccount> minimumBalance = account -> account.getBalance() >= 100_000;

        assertEquals(List.of("1111111111", "3333333333", "4444444444"),
                numbers(bank.findAccounts(minimumBalance)));
    }

    @Test
    void unblockedAccounts() {
        assertEquals(List.of("1111111111", "2222222222", "3333333333"),
                numbers(bank.findAccounts(notBlocked)));
    }

    @Test
    void onlyDebitAccounts() {
        assertEquals(List.of("1111111111", "2222222222", "4444444444"),
                numbers(bank.findAccounts(debit)));
    }

    @Test
    void richAndUnblockedAccounts() {
        assertEquals(List.of("1111111111", "3333333333"),
                numbers(bank.findAccounts(rich.and(notBlocked))));
    }

    @Test
    void accountsThatAreNotDebit() {
        assertEquals(List.of("3333333333"),
                numbers(bank.findAccounts(debit.negate())));
    }

    @Test
    void richOrCreditAccounts() {
        assertEquals(List.of("1111111111", "3333333333", "4444444444"),
                numbers(bank.findAccounts(rich.or(credit))));
    }

    @Test
    void composedCandidatesCombineThreeConditions() {
        Predicate<BankAccount> candidates = rich.and(notBlocked).and(debit);

        assertEquals(List.of("1111111111"),
                numbers(bank.findAccounts(candidates)));
    }

    private List<String> numbers(List<BankAccount> accounts) {
        List<String> numbers = new ArrayList<>();
        for (BankAccount account : accounts) {
            numbers.add(account.getNumber().value());
        }
        Collections.sort(numbers);
        return numbers;
    }
}
