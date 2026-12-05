package bank;

import bank.domain.*;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Этап 3 (OCP): новые стратегии комиссии без изменения TransferService.
 */
class CommissionStrategyTest {

    @Test
    void vipCommissionIsZeroPointTwoPercent() {
        assertEquals(20, new VipCommissionPolicy().calculate(10_000), 0.0001);
    }

    @Test
    void fixedCommissionDoesNotDependOnAmount() {
        CommissionPolicy policy = new FixedCommissionPolicy(50);

        assertAll(
                () -> assertEquals(50, policy.calculate(10_000), 0.0001),
                () -> assertEquals(50, policy.calculate(1_000_000), 0.0001)
        );
    }

    @Test
    void progressiveCommissionUsesTiers() {
        ProgressiveCommissionPolicy policy = new ProgressiveCommissionPolicy();

        assertAll(
                () -> assertEquals(50, policy.calculate(10_000), 0.0001),
                () -> assertEquals(500, policy.calculate(100_000), 0.0001),
                () -> assertEquals(1_000, policy.calculate(150_000), 0.0001)
        );
    }

    @Test
    void weekendCommissionIsHigherOnSaturday() {
        Clock saturday = Clock.fixed(
                Instant.parse("2026-12-05T10:00:00Z"), ZoneOffset.UTC);

        assertEquals(100, new WeekendCommissionPolicy(saturday).calculate(10_000), 0.0001);
    }

    @Test
    void weekendCommissionIsLowerOnMonday() {
        Clock monday = Clock.fixed(
                Instant.parse("2026-12-07T10:00:00Z"), ZoneOffset.UTC);

        assertEquals(30, new WeekendCommissionPolicy(monday).calculate(10_000), 0.0001);
    }

    @Test
    void transferServiceWorksWithNewPolicyWithoutChanges() {
        TransferService service = new TransferService(
                new VipCommissionPolicy(),
                new FakeNotificationService(),
                new BlockedAccountRegistry(),
                new TransactionJournal()
        );
        BankAccount from = new DebitAccount(new AccountNumber("1111111111"), "Иванов", 10_100);
        BankAccount to = new DebitAccount(new AccountNumber("2222222222"), "Петров", 0);

        service.transfer(from, to, 10_000);

        assertAll(
                () -> assertEquals(80, from.getBalance(), 0.0001),
                () -> assertEquals(10_000, to.getBalance(), 0.0001)
        );
    }
}
