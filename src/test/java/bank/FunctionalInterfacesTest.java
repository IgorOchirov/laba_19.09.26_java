package bank;

import bank.domain.*;
import bank.ports.*;

import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FunctionalInterfacesTest {

    @Test
    void transferWithoutCommissionUsingLambda() {
        CommissionPolicy noCommission = amount -> 0.0;
        FakeNotificationService notifications = new FakeNotificationService();
        TransferService service = service(noCommission, notifications);
        BankAccount from = new DebitAccount(new AccountNumber("1111111111"), "Иванов", 10_000);
        BankAccount to = new DebitAccount(new AccountNumber("2222222222"), "Петров", 0);

        service.transfer(from, to, 3_000);

        assertAll(
                () -> assertEquals(7_000, from.getBalance(), 0.0001),
                () -> assertEquals(3_000, to.getBalance(), 0.0001)
        );
    }

    @Test
    void transferWithOnePercentCommissionUsingLambda() {
        CommissionPolicy onePercent = amount -> amount * 0.01;
        FakeNotificationService notifications = new FakeNotificationService();
        TransferService service = service(onePercent, notifications);
        BankAccount from = new DebitAccount(new AccountNumber("1111111111"), "Иванов", 10_100);
        BankAccount to = new DebitAccount(new AccountNumber("2222222222"), "Петров", 0);

        service.transfer(from, to, 10_000);

        assertAll(
                () -> assertEquals(0, from.getBalance(), 0.0001),
                () -> assertEquals(10_000, to.getBalance(), 0.0001)
        );
    }

    @Test
    void notificationThroughLambda() {
        List<String> messages = new ArrayList<>();
        NotificationService lambda = message -> messages.add(message);
        TransferService service = service(amount -> 0.0, lambda);
        BankAccount from = new DebitAccount(new AccountNumber("1111111111"), "Иванов", 10_000);
        BankAccount to = new DebitAccount(new AccountNumber("2222222222"), "Петров", 0);

        service.transfer(from, to, 3_000);

        assertEquals(List.of("Transfer 3000.0 completed"), messages);
    }

    @Test
    void notificationThroughMethodReference() {
        PrintStream originalOut = System.out;
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        BankAccount from = new DebitAccount(new AccountNumber("1111111111"), "Иванов", 10_000);
        BankAccount to = new DebitAccount(new AccountNumber("2222222222"), "Петров", 0);

        try {
            System.setOut(new PrintStream(output, true, StandardCharsets.UTF_8));
            // method reference захватывает System.out в момент создания,
            // поэтому создаём его уже после перенаправления потока
            NotificationService console = System.out::println;
            TransferService service = service(amount -> 0.0, console);
            service.transfer(from, to, 3_000);
        } finally {
            System.setOut(originalOut);
        }

        assertEquals("Transfer 3000.0 completed",
                output.toString(StandardCharsets.UTF_8).trim());
    }

    @Test
    void existingServiceClassesStillWork() {
        assertAll(
                () -> assertTrue(new NoCommission() instanceof CommissionPolicy),
                () -> assertTrue(new PercentCommission(1) instanceof CommissionPolicy),
                () -> assertTrue(new ConsoleNotificationService() instanceof NotificationService)
        );
    }

    private TransferService service(
            CommissionPolicy commissionPolicy,
            NotificationService notificationService) {
        return new TransferService(
                commissionPolicy,
                notificationService,
                new BlockedAccountRegistry(),
                new TransactionJournal()
        );
    }
}
