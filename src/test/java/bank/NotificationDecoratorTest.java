package bank;

import bank.adapters.*;
import bank.ports.NotificationService;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Этап 7 (Decorator): поведение добавляется обёртками, сервис не меняется.
 */
class NotificationDecoratorTest {

    @Test
    void loggingDecoratorLogsAndDelegates() {
        FakeNotificationService delegate = new FakeNotificationService();
        PrintStream originalOut = System.out;
        ByteArrayOutputStream output = new ByteArrayOutputStream();

        try {
            System.setOut(new PrintStream(output, true, StandardCharsets.UTF_8));
            new LoggingNotificationDecorator(delegate).notify("hello");
        } finally {
            System.setOut(originalOut);
        }

        assertAll(
                () -> assertEquals("[LOG] hello", output.toString(StandardCharsets.UTF_8).trim()),
                () -> assertEquals("hello", delegate.getLastMessage()),
                () -> assertEquals(1, delegate.getNotificationCount())
        );
    }

    @Test
    void countingDecoratorCountsNotifications() {
        FakeNotificationService delegate = new FakeNotificationService();
        CountingNotificationDecorator counting = new CountingNotificationDecorator(delegate);

        counting.notify("first");
        counting.notify("second");

        assertAll(
                () -> assertEquals(2, counting.getCount()),
                () -> assertEquals(2, delegate.getNotificationCount())
        );
    }

    @Test
    void prefixDecoratorChangesMessage() {
        FakeNotificationService delegate = new FakeNotificationService();

        new PrefixNotificationDecorator(delegate, "[BANK] ").notify("ok");

        assertEquals("[BANK] ok", delegate.getLastMessage());
    }

    @Test
    void retryDecoratorRetriesUntilSuccess() {
        FlakyNotificationService flaky = new FlakyNotificationService(2);

        new RetryNotificationDecorator(flaky, 3).notify("ok");

        assertAll(
                () -> assertEquals(3, flaky.getAttempts()),
                () -> assertEquals("ok", flaky.getLastMessage())
        );
    }

    @Test
    void retryDecoratorRethrowsAfterAllAttempts() {
        FlakyNotificationService flaky = new FlakyNotificationService(10);
        RetryNotificationDecorator retry = new RetryNotificationDecorator(flaky, 2);

        assertAll(
                () -> assertThrows(IllegalStateException.class, () -> retry.notify("fail")),
                () -> assertEquals(2, flaky.getAttempts())
        );
    }

    @Test
    void decoratorsCanBeChained() {
        FakeNotificationService delegate = new FakeNotificationService();
        NotificationService chain = new LoggingNotificationDecorator(
                new PrefixNotificationDecorator(delegate, "[BANK] "));
        PrintStream originalOut = System.out;
        ByteArrayOutputStream output = new ByteArrayOutputStream();

        try {
            System.setOut(new PrintStream(output, true, StandardCharsets.UTF_8));
            chain.notify("done");
        } finally {
            System.setOut(originalOut);
        }

        assertAll(
                () -> assertEquals("[BANK] done", delegate.getLastMessage()),
                () -> assertTrue(output.toString(StandardCharsets.UTF_8).contains("[LOG] done"))
        );
    }

    private static final class FlakyNotificationService implements NotificationService {

        private int failuresLeft;
        private int attempts;
        private String lastMessage;

        private FlakyNotificationService(int failuresLeft) {
            this.failuresLeft = failuresLeft;
        }

        @Override
        public void notify(String message) {
            attempts++;
            if (failuresLeft > 0) {
                failuresLeft--;
                throw new IllegalStateException("Temporary notification failure");
            }
            lastMessage = message;
        }

        private int getAttempts() {
            return attempts;
        }

        private String getLastMessage() {
            return lastMessage;
        }
    }
}
