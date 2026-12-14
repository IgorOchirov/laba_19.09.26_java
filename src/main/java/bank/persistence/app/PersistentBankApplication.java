package bank.persistence.app;

import bank.application.PersistentBank;
import bank.domain.AccountNumber;
import bank.domain.AccountType;
import bank.domain.BankAccount;
import bank.domain.DefaultAccountFactory;
import bank.domain.Transaction;
import bank.persistence.config.DatabaseConfig;
import bank.persistence.config.DatabaseSchema;

import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * CLI практики 29–30.
 *
 * <pre>
 * java -cp target/classes bank.persistence.app.PersistentBankApplication \
 *      [jdbc|jpa] &lt;command&gt; [args]
 * </pre>
 */
public final class PersistentBankApplication {

    private static final DatabaseConfig CONFIG = DatabaseConfig.fromEnvironment();

    public static void main(String[] args) {
        try {
            new PersistentBankApplication().run(args);
        } catch (RuntimeException failure) {
            System.err.println("ERROR: " + failure.getMessage());
            Throwable cause = failure.getCause();
            if (cause != null) {
                System.err.println("Caused by: " + cause.getMessage());
            }
        }
    }

    public void run(String[] args) {
        if (args == null || args.length == 0 || isHelp(args[0])) {
            usage();
            return;
        }

        if ("init-schema".equalsIgnoreCase(args[0])) {
            PersistentBankFactory.initializeSchema(CONFIG);
            System.out.println("Schema applied: " + DatabaseSchema.SCHEMA_RESOURCE);
            return;
        }
        if ("reset".equalsIgnoreCase(args[0])) {
            PersistentBankFactory.resetDemoData(CONFIG);
            System.out.println("Demo tables truncated. Do not use reset on a real database.");
            return;
        }

        int index = 0;
        PersistenceMode mode = PersistenceMode.parse(
                System.getenv().getOrDefault("BANK_PERSISTENCE", "jdbc"));
        if (isMode(args[index])) {
            mode = PersistenceMode.parse(args[index]);
            index++;
        }
        if (index >= args.length) {
            usage();
            return;
        }
        String command = args[index++].toLowerCase(Locale.ROOT);

        try (PersistentBank bank = PersistentBankFactory.create(mode, CONFIG)) {
            System.out.println("Mode: " + mode + " | DB: " + CONFIG.describe());
            switch (command) {
                case "health" -> System.out.println("PostgreSQL health check: OK");
                case "create" -> create(bank, args, index);
                case "list", "accounts" -> {
                    System.out.println("Accounts:");
                    ConsolePrinter.accounts(bank.findAll());
                }
                case "find" -> find(bank, args, index);
                case "deposit" -> deposit(bank, args, index);
                case "withdraw" -> withdraw(bank, args, index);
                case "close" -> close(bank, args, index);
                case "transfer" -> transfer(bank, args, index);
                case "history", "journal" -> history(bank, args, index);
                case "demo" -> new DemoScenario(bank).run();
                case "concurrent" -> concurrent(bank, args, index);
                case "dirty" -> dirty(bank, args, index);
                case "info" -> info(bank);
                default -> {
                    System.out.println("Unknown command: " + command);
                    usage();
                }
            }
        }
    }

    private static void create(PersistentBank bank, String[] args, int index) {
        require(args, index + 3, "create <number> <owner> <DEBIT|CREDIT|SAVINGS> <balance>");
        AccountNumber number = new AccountNumber(args[index]);
        String owner = args[index + 1];
        AccountType type = AccountType.valueOf(args[index + 2].toUpperCase(Locale.ROOT));
        double balance = parseAmount(args[index + 3]);
        BankAccount account = new DefaultAccountFactory()
                .create(type, number, owner, balance);
        bank.open(account);
        System.out.println("Opened " + type + " account " + number.value());
        ConsolePrinter.account(bank.find(number).orElse(account));
    }

    private static void find(PersistentBank bank, String[] args, int index) {
        require(args, index + 1, "find <number>");
        AccountNumber number = new AccountNumber(args[index]);
        Optional<BankAccount> account = bank.find(number);
        if (account.isEmpty()) {
            System.out.println("Account not found: " + number.value());
            return;
        }
        ConsolePrinter.account(account.get());
    }

    private static void deposit(PersistentBank bank, String[] args, int index) {
        require(args, index + 2, "deposit <number> <amount>");
        printTransaction(bank.deposit(
                new AccountNumber(args[index]), parseAmount(args[index + 1])));
    }

    private static void withdraw(PersistentBank bank, String[] args, int index) {
        require(args, index + 2, "withdraw <number> <amount>");
        printTransaction(bank.withdraw(
                new AccountNumber(args[index]), parseAmount(args[index + 1])));
    }

    private static void close(PersistentBank bank, String[] args, int index) {
        require(args, index + 1, "close <number>");
        boolean closed = bank.closeAccount(new AccountNumber(args[index]));
        System.out.println(closed
                ? "Account closed (history is kept)"
                : "Account was not found or was already closed");
    }

    private static void transfer(PersistentBank bank, String[] args, int index) {
        require(args, index + 3, "transfer <from> <to> <amount>");
        printTransaction(bank.transfer(
                new AccountNumber(args[index]),
                new AccountNumber(args[index + 1]),
                parseAmount(args[index + 2])));
    }

    private static void history(PersistentBank bank, String[] args, int index) {
        List<Transaction> transactions = index < args.length
                ? bank.history(new AccountNumber(args[index]))
                : bank.history();
        ConsolePrinter.transactions(transactions);
    }

    private static void concurrent(PersistentBank bank, String[] args, int index) {
        int attempts = index < args.length ? Integer.parseInt(args[index]) : 1_000;
        new ConcurrentTransferDemo(bank).run(attempts);
    }

    private static void dirty(PersistentBank bank, String[] args, int index) {
        require(args, index + 2, "dirty <number> <newBalance> (JPA only)");
        AccountNumber number = new AccountNumber(args[index]);
        double balance = parseAmount(args[index + 1]);
        bank.demonstrateDirtyChecking(number, balance);
        BankAccount reloaded = bank.find(number)
                .orElseThrow(() -> new IllegalStateException("Account disappeared"));
        System.out.printf(Locale.ROOT,
                "Dirty Checking committed without explicit UPDATE; fresh read: %.2f%n",
                reloaded.getBalance());
    }

    private static void info(PersistentBank bank) {
        List<BankAccount> accounts = bank.findAll();
        System.out.println("Accounts: " + accounts.size());
        System.out.println("Journal entries: " + bank.history().size());
        System.out.printf(Locale.ROOT, "Total balance (SQL SUM): %.2f%n", bank.totalBalance());
    }

    private static void printTransaction(Transaction transaction) {
        System.out.println("OK: " + transaction);
    }

    private static boolean isMode(String value) {
        return "jdbc".equalsIgnoreCase(value)
                || "jpa".equalsIgnoreCase(value)
                || "hibernate".equalsIgnoreCase(value);
    }

    private static boolean isHelp(String value) {
        return "help".equalsIgnoreCase(value) || "--help".equalsIgnoreCase(value)
                || "-h".equalsIgnoreCase(value);
    }

    private static double parseAmount(String value) {
        try {
            return Double.parseDouble(value);
        } catch (NumberFormatException failure) {
            throw new IllegalArgumentException("Invalid amount: " + value, failure);
        }
    }

    private static void require(String[] args, int needed, String usage) {
        if (args.length < needed) {
            throw new IllegalArgumentException("Usage: " + usage);
        }
    }

    private static void usage() {
        System.out.println("""
                Persistent Bank (practice 29-30)
                Usage:
                  java -cp target/classes bank.persistence.app.PersistentBankApplication [jdbc|jpa] <command> [args]

                Commands:
                  health
                  init-schema
                  reset
                  create <number> <owner> <DEBIT|CREDIT|SAVINGS> <balance>
                  list
                  find <number>
                  deposit <number> <amount>
                  withdraw <number> <amount>
                  close <number>
                  transfer <from> <to> <amount>
                  history [number]
                  demo
                  concurrent [attempts]
                  dirty <number> <newBalance>     (JPA mode only)
                  info

                Environment:
                  BANK_DB_URL      default jdbc:postgresql://localhost:55432/bank
                  BANK_DB_USER     default bank
                  BANK_DB_PASSWORD default bank (training compose only)
                  BANK_PERSISTENCE default jdbc; can be jdbc or jpa
                """);
    }
}
