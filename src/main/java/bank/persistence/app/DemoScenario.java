package bank.persistence.app;

import bank.application.PersistentBank;
import bank.domain.AccountNumber;
import bank.domain.AccountType;
import bank.domain.BankAccount;
import bank.domain.DefaultAccountFactory;

/**
 * Сценарий демонстрации этапов 3–7: счета, пополнение, списание, перевод,
 * отказ, закрытие и журнал.
 */
public final class DemoScenario {

    private static final AccountNumber DEBIT =
            new AccountNumber("3000000001");
    private static final AccountNumber SAVINGS =
            new AccountNumber("3000000002");
    private static final AccountNumber CREDIT =
            new AccountNumber("3000000003");
    private static final AccountNumber UNKNOWN =
            new AccountNumber("3999999999");

    private final PersistentBank bank;
    private final DefaultAccountFactory factory = new DefaultAccountFactory();

    public DemoScenario(PersistentBank bank) {
        if (bank == null) {
            throw new IllegalArgumentException("Bank must not be null");
        }
        this.bank = bank;
    }

    public void run() {
        System.out.println("== Demo: accounts and operations ==");
        ensure(AccountType.DEBIT, DEBIT, "Demo Debit", 1_000);
        ensure(AccountType.SAVINGS, SAVINGS, "Demo Savings", 2_000);
        ensure(AccountType.CREDIT, CREDIT, "Demo Credit", 0);

        System.out.println("\nBalances before operations:");
        ConsolePrinter.accounts(bank.findAll());

        System.out.println("\nDeposit 200 to " + DEBIT.value());
        bank.deposit(DEBIT, 200);
        System.out.println("Withdraw 300 from " + DEBIT.value());
        bank.withdraw(DEBIT, 300);

        System.out.println("Transfer 100 from " + DEBIT.value()
                + " to " + SAVINGS.value());
        bank.transfer(DEBIT, SAVINGS, 100);

        System.out.println("\nExpected business rejection: withdraw 10 000 from debit");
        try {
            bank.withdraw(DEBIT, 10_000);
            System.out.println("  UNEXPECTED: withdrawal succeeded");
        } catch (RuntimeException failure) {
            System.out.println("  rejected: " + failure.getClass().getSimpleName()
                    + " — " + failure.getMessage());
        }

        System.out.println("\nExpected business rejection: transfer to unknown account");
        try {
            bank.transfer(DEBIT, UNKNOWN, 10);
            System.out.println("  UNEXPECTED: transfer succeeded");
        } catch (RuntimeException failure) {
            System.out.println("  rejected: " + failure.getClass().getSimpleName()
                    + " — " + failure.getMessage());
        }

        System.out.println("\nClose credit account " + CREDIT.value());
        boolean closed = bank.closeAccount(CREDIT);
        System.out.println("  closed=" + closed);

        System.out.println("Expected rejection: deposit to closed account");
        try {
            bank.deposit(CREDIT, 100);
            System.out.println("  UNEXPECTED: deposit to closed account succeeded");
        } catch (RuntimeException failure) {
            System.out.println("  rejected: " + failure.getClass().getSimpleName()
                    + " — " + failure.getMessage());
        }

        System.out.println("\nBalances after operations:");
        ConsolePrinter.accounts(bank.findAll());

        System.out.println("\nJournal (successful operations only):");
        ConsolePrinter.transactions(bank.history());

        System.out.println("\nJournal for " + DEBIT.value() + ":");
        ConsolePrinter.transactions(bank.history(DEBIT));

        System.out.printf(java.util.Locale.ROOT,
                "%nTotal balance (SQL SUM, including closed accounts): %.2f%n",
                bank.totalBalance());
    }

    private void ensure(
            AccountType type,
            AccountNumber number,
            String owner,
            double initialBalance) {
        BankAccount existing = bank.find(number).orElse(null);
        if (existing != null) {
            System.out.println("Account already exists: " + number.value()
                    + " (" + existing.getClass().getSimpleName() + ")");
            return;
        }
        BankAccount account = factory.create(type, number, owner, initialBalance);
        bank.open(account);
        System.out.println("Opened " + type + " account " + number.value()
                + " with balance " + initialBalance);
    }
}
