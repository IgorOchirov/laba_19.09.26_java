package bank;

import bank.concurrent.MiniBankApplication;
import bank.concurrent.SimulationConfig;
import bank.concurrent.SimulationReport;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Этапы 1-2, 7-11: полная симуляция сохраняет инвариант и завершает потоки.
 */
class ConcurrencySimulationTest {

    @Test
    void simulationPreservesInvariantAndStopsAllWorkers() throws InterruptedException {
        SimulationReport report = MiniBankApplication.runSimulation(
                new SimulationConfig(2_000, 10, 20));

        assertAll(
                () -> assertEquals(500_000, report.initialTotal(), 0.0001),
                () -> assertEquals(500_000, report.finalTotal(), 0.0001),
                () -> assertTrue(report.invariantOk()),
                () -> assertTrue(report.allWorkersStopped()),
                () -> assertTrue(report.successfulTransfers() > 0),
                () -> assertTrue(report.failedTransfers() > 0),
                () -> assertEquals(
                        report.totalAttempts(),
                        report.successfulTransfers() + report.failedTransfers())
        );
    }
}
