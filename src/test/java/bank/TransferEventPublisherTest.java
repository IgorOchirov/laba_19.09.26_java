package bank;

import bank.application.TransferEventPublisher;
import bank.domain.*;
import bank.ports.TransferListener;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * Этап 8 (Observer): событие перевода получают несколько подписчиков.
 */
class TransferEventPublisherTest {

    @Test
    void allSubscribersReceiveEvent() {
        TransferEventPublisher publisher = new TransferEventPublisher();
        List<Transaction> first = new ArrayList<>();
        List<Transaction> second = new ArrayList<>();
        publisher.subscribe(first::add);
        publisher.subscribe(second::add);
        Transaction transaction = transaction();

        publisher.publish(transaction);

        assertAll(
                () -> assertEquals(2, publisher.listenerCount()),
                () -> assertEquals(1, first.size()),
                () -> assertEquals(1, second.size()),
                () -> assertSame(transaction, first.get(0)),
                () -> assertSame(transaction, second.get(0))
        );
    }

    @Test
    void unsubscribedListenerDoesNotReceiveEvent() {
        TransferEventPublisher publisher = new TransferEventPublisher();
        List<Transaction> first = new ArrayList<>();
        List<Transaction> second = new ArrayList<>();
        TransferListener listener = first::add;
        publisher.subscribe(listener);
        publisher.subscribe(second::add);

        publisher.unsubscribe(listener);
        publisher.publish(transaction());

        assertAll(
                () -> assertEquals(0, first.size()),
                () -> assertEquals(1, second.size()),
                () -> assertEquals(1, publisher.listenerCount())
        );
    }

    @Test
    void publishWithoutListenersDoesNothing() {
        TransferEventPublisher publisher = new TransferEventPublisher();

        publisher.publish(transaction());

        assertEquals(0, publisher.listenerCount());
    }

    @Test
    void nullListenerIsRejected() {
        TransferEventPublisher publisher = new TransferEventPublisher();

        assertThrows(IllegalArgumentException.class, () -> publisher.subscribe(null));
    }

    private Transaction transaction() {
        return new Transaction(
                1L,
                TransactionType.TRANSFER,
                new AccountNumber("1111111111"),
                5_000,
                TransactionStatus.SUCCESS
        );
    }
}
