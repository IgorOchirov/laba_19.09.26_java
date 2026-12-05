package bank;

import bank.adapters.RepositoryAccountAdapter;
import bank.annotations.RequiresRole;
import bank.application.AccountService;
import bank.application.TransferApplicationService;
import bank.domain.*;
import bank.ports.*;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.function.Predicate;

public class BankService {

    private final Repository<AccountNumber, BankAccount> accounts;
    private final TransferService transferService;
    private final AccountService accountService;
    private final TransferApplicationService transferApplicationService;

    public BankService(
            Repository<AccountNumber, BankAccount> accounts,
            TransferService transferService) {
        if (accounts == null) {
            throw new IllegalArgumentException("Репозиторий счетов не может быть null");
        }
        if (transferService == null) {
            throw new IllegalArgumentException("Сервис переводов не может быть null");
        }
        this.accounts = accounts;
        this.transferService = transferService;
        AccountRepository accountRepository = new RepositoryAccountAdapter(accounts);
        this.accountService = new AccountService(accountRepository);
        this.transferApplicationService =
                new TransferApplicationService(accountRepository, transferService);
    }

    public void openAccount(BankAccount account) {
        accountService.open(account);
    }

    public BankAccount findAccount(AccountNumber number) {
        return accountService.find(number).orElse(null);
    }

    @RequiresRole("ADMIN")
    public boolean closeAccount(AccountNumber number) {
        return accountService.close(number);
    }

    public void transfer(AccountNumber fromNumber, AccountNumber toNumber, double amount) {
        transferApplicationService.transfer(fromNumber, toNumber, amount);
    }

    public List<BankAccount> findAccounts(Predicate<? super BankAccount> condition) {
        return CollectionFunctions.filter(accounts.findAll(), condition);
    }

    public List<BankAccount> sortedAccounts(Comparator<? super BankAccount> comparator) {
        List<BankAccount> result = new ArrayList<>(accounts.findAll());
        result.sort(comparator);
        return result;
    }

    public List<BankAccount> findRichAccounts(double minBalance) {
        return accounts.findAll().stream()
                .filter(account -> account.getBalance() >= minBalance)
                .toList();
    }

    public List<BankAccount> findDebitAccounts() {
        return accounts.findAll().stream()
                .filter(DebitAccount.class::isInstance)
                .toList();
    }

    public List<BankAccount> findAccountsByOwner(String owner) {
        return accounts.findAll().stream()
                .filter(account -> account.getOwner().equals(owner))
                .toList();
    }

    public List<AccountSummary> getAccountSummaries() {
        return accounts.findAll().stream()
                .map(this::toSummary)
                .toList();
    }

    private AccountSummary toSummary(BankAccount account) {
        return new AccountSummary(
                account.getId(),
                account.getClass().getSimpleName(),
                account.getBalance()
        );
    }

    public List<BankAccount> richestFirst() {
        return accounts.findAll().stream()
                .sorted(Comparator
                        .comparingDouble(BankAccount::getBalance)
                        .reversed())
                .toList();
    }

    public List<BankAccount> sortedByNumber() {
        return accounts.findAll().stream()
                .sorted(Comparator.comparing(account -> account.getId().value()))
                .toList();
    }

    public List<BankAccount> sortedByTypeThenBalance() {
        return accounts.findAll().stream()
                .sorted(Comparator
                        .comparing((BankAccount account) -> account.getClass().getSimpleName())
                        .thenComparingDouble(BankAccount::getBalance))
                .toList();
    }

    public List<BankAccount> sortedByOwnerThenNumber() {
        return accounts.findAll().stream()
                .sorted(Comparator
                        .comparing(BankAccount::getOwner)
                        .thenComparing(account -> account.getId().value()))
                .toList();
    }

    public boolean hasBlockedAccounts() {
        return accounts.findAll().stream()
                .anyMatch(transferService::isBlocked);
    }

    public boolean allAccountsPositive() {
        return accounts.findAll().stream()
                .allMatch(account -> account.getBalance() > 0);
    }

    public boolean noCreditAccounts() {
        return accounts.findAll().stream()
                .noneMatch(CreditAccount.class::isInstance);
    }

    public Optional<BankAccount> findFirstRichAccount(double minBalance) {
        return accounts.findAll().stream()
                .filter(account -> account.getBalance() >= minBalance)
                .findFirst();
    }

    public double totalBalance() {
        return accounts.findAll().stream()
                .mapToDouble(BankAccount::getBalance)
                .sum();
    }

    public OptionalDouble averageBalance() {
        return accounts.findAll().stream()
                .mapToDouble(BankAccount::getBalance)
                .average();
    }

    public Optional<BankAccount> richestAccount() {
        return accounts.findAll().stream()
                .max(Comparator.comparingDouble(BankAccount::getBalance));
    }
}
