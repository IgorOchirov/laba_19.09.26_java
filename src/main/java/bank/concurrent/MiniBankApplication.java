package bank.concurrent;

import bank.domain.AccountNumber;
import bank.domain.BankAccount;
import bank.domain.DebitAccount;

import java.util.List;

/**
 * Этапы 1-11: запуск многопоточной симуляции банка.
 */
public final class MiniBankApplication {

    private static final double INITIAL_BALANCE = 100_000;

    private static final AccountNumber A = new AccountNumber("1000000001");
    private static final AccountNumber B = new AccountNumber("1000000002");
    private static final AccountNumber C = new AccountNumber("1000000003");
    private static final AccountNumber D = new AccountNumber("1000000004");
    private static final AccountNumber E = new AccountNumber("1000000005");

    private MiniBankApplication() {
    }

    public static void main(String[] args) throws InterruptedException {
        SimulationReport report = runSimulation(SimulationConfig.defaults());
        printReport(report);
    }

    public static SimulationReport runSimulation(SimulationConfig config) throws InterruptedException {
        ConcurrentBank bank = createBank();
        double initialTotal = bank.totalBalance();

        BankMonitor bankMonitor = new BankMonitor(
                bank, initialTotal, config.bankMonitorIntervalMillis());
        StatisticsMonitor statisticsMonitor = new StatisticsMonitor(
                bank, config.statisticsMonitorIntervalMillis());

        Thread bankThread = new Thread(bankMonitor, "bank-monitor");
        Thread statisticsThread = new Thread(statisticsMonitor, "statistics-monitor");
        List<Thread> clients = createClients(bank, config.operationsPerClient());

        long started = System.nanoTime();

        bankThread.start();
        statisticsThread.start();

        try {
            for (Thread client : clients) {
                client.start();
            }
            for (Thread client : clients) {
                client.join();
            }
        } finally {
            try {
                for (Thread client : clients) {
                    if (client.isAlive()) {
                        client.interrupt();
                    }
                }
                for (Thread client : clients) {
                    client.join();
                }
            } finally {
                bankMonitor.stop();
                statisticsMonitor.stop();
                bankThread.interrupt();
                statisticsThread.interrupt();
                bankThread.join();
                statisticsThread.join();
            }
        }

        long durationMillis = (System.nanoTime() - started) / 1_000_000;
        double finalTotal = bank.totalBalance();
        boolean allWorkersStopped = !bankThread.isAlive()
                && !statisticsThread.isAlive()
                && clients.stream().noneMatch(Thread::isAlive);

        return new SimulationReport(
                initialTotal,
                finalTotal,
                bank.successfulTransfers(),
                bank.failedTransfers(),
                bank.totalAttempts(),
                Double.compare(initialTotal, finalTotal) == 0,
                allWorkersStopped,
                durationMillis
        );
    }

    private static ConcurrentBank createBank() {
        ConcurrentBank bank = new ConcurrentBank();
        add(bank, A, "Client A");
        add(bank, B, "Client B");
        add(bank, C, "Client C");
        add(bank, D, "Client D");
        add(bank, E, "Client E");
        return bank;
    }

    private static void add(ConcurrentBank bank, AccountNumber number, String owner) {
        BankAccount account = new DebitAccount(number, owner, INITIAL_BALANCE);
        bank.addAccount(account);
    }

    private static List<Thread> createClients(ConcurrentBank bank, int operations) {
        return List.of(
                new Thread(new BankClient(bank, A, B, operations, 1L), "client-1"),
                new Thread(new BankClient(bank, B, A, operations, 2L), "client-2"),
                new Thread(new BankClient(bank, C, D, operations, 3L), "client-3"),
                new Thread(new BankClient(bank, D, E, operations, 4L), "client-4"),
                new Thread(new BankClient(bank, E, C, operations, 5L), "client-5")
        );
    }

    private static void printReport(SimulationReport report) {
        System.out.println();
        System.out.println("=== FINAL REPORT ===");
        System.out.println("Initial total: " + MoneyFormat.format(report.initialTotal()));
        System.out.println("Final total: " + MoneyFormat.format(report.finalTotal()));
        System.out.println("Successful transfers: " + report.successfulTransfers());
        System.out.println("Failed transfers: " + report.failedTransfers());
        System.out.println("Total attempts: " + report.totalAttempts());
        System.out.println("Bank invariant: " + (report.invariantOk() ? "OK" : "BROKEN"));
        System.out.println(report.allWorkersStopped()
                ? "All workers stopped."
                : "Some workers are still running.");
        System.out.println("Duration: " + report.durationMillis() + " ms");
    }
}
