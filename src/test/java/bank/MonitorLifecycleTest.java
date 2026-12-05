package bank;

import bank.concurrent.BankMonitor;
import bank.concurrent.ConcurrentBank;
import bank.concurrent.StatisticsMonitor;
import bank.domain.AccountNumber;
import bank.domain.DebitAccount;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Этапы 7-8, 10: корректная остановка фоновых мониторов.
 */
class MonitorLifecycleTest {

    @Test
    void bankMonitorStopsAfterStopAndInterrupt() throws InterruptedException {
        ConcurrentBank bank = bankWithOneAccount();
        List<String> lines = new ArrayList<>();
        BankMonitor monitor = new BankMonitor(bank, 100_000, 10, lines::add);
        Thread thread = new Thread(monitor, "bank-monitor");
        thread.setDaemon(true);

        thread.start();
        Thread.sleep(50);
        monitor.stop();
        thread.interrupt();
        thread.join(1_000);

        assertAll(
                () -> assertFalse(thread.isAlive()),
                () -> assertFalse(monitor.isRunning()),
                () -> assertTrue(lines.stream()
                        .anyMatch(line -> line.startsWith("[MONITOR] total="))),
                () -> assertEquals("[MONITOR] stopped", lines.get(lines.size() - 1))
        );
    }

    @Test
    void statisticsMonitorStopsAfterStopAndInterrupt() throws InterruptedException {
        ConcurrentBank bank = bankWithOneAccount();
        List<String> lines = new ArrayList<>();
        StatisticsMonitor monitor = new StatisticsMonitor(bank, 10, lines::add);
        Thread thread = new Thread(monitor, "statistics-monitor");
        thread.setDaemon(true);

        thread.start();
        Thread.sleep(50);
        monitor.stop();
        thread.interrupt();
        thread.join(1_000);

        assertAll(
                () -> assertFalse(thread.isAlive()),
                () -> assertFalse(monitor.isRunning()),
                () -> assertTrue(lines.contains("[STATISTICS]")),
                () -> assertEquals("[STATISTICS] stopped", lines.get(lines.size() - 1))
        );
    }

    @Test
    void volatileStopFlagEndsMonitorWithoutInterrupt() throws InterruptedException {
        ConcurrentBank bank = bankWithOneAccount();
        BankMonitor monitor = new BankMonitor(bank, 100_000, 10, line -> {
        });
        Thread thread = new Thread(monitor, "bank-monitor");
        thread.setDaemon(true);

        thread.start();
        Thread.sleep(30);
        monitor.stop();
        thread.join(1_000);

        assertAll(
                () -> assertFalse(thread.isAlive()),
                () -> assertFalse(monitor.isRunning())
        );
    }

    private static ConcurrentBank bankWithOneAccount() {
        return new ConcurrentBank(List.of(
                new DebitAccount(new AccountNumber("1111111111"), "Иванов", 100_000)
        ));
    }
}
