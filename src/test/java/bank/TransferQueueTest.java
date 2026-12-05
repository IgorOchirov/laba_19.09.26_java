package bank;

import bank.domain.*;
import bank.ports.*;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TransferQueueTest {

    @Test
    void nextReturnsRequestsInFifoOrder() {
        TransferQueue queue = new TransferQueue();
        TransferRequest first = request("0000000001", "0000000002", 100);
        TransferRequest second = request("0000000002", "0000000003", 200);
        TransferRequest third = request("0000000003", "0000000001", 300);

        queue.add(first);
        queue.add(second);
        queue.add(third);

        assertAll(
                () -> assertSame(first, queue.next()),
                () -> assertSame(second, queue.next()),
                () -> assertSame(third, queue.next())
        );
    }

    @Test
    void peekDoesNotRemoveFirstRequest() {
        TransferQueue queue = new TransferQueue();
        TransferRequest first = request("0000000001", "0000000002", 100);

        queue.add(first);

        assertAll(
                () -> assertSame(first, queue.peek()),
                () -> assertEquals(1, queue.size()),
                () -> assertSame(first, queue.next())
        );
    }

    @Test
    void nextAndPeekReturnNullOnEmptyQueue() {
        TransferQueue queue = new TransferQueue();

        assertAll(
                () -> assertNull(queue.next()),
                () -> assertNull(queue.peek()),
                () -> assertTrue(queue.isEmpty())
        );
    }

    @Test
    void sizeDecreasesAfterNext() {
        TransferQueue queue = new TransferQueue();
        queue.add(request("0000000001", "0000000002", 100));
        queue.add(request("0000000002", "0000000003", 200));

        queue.next();

        assertAll(
                () -> assertEquals(1, queue.size()),
                () -> assertFalse(queue.isEmpty())
        );
    }

    private TransferRequest request(String from, String to, double amount) {
        return new TransferRequest(
                new AccountNumber(from),
                new AccountNumber(to),
                amount
        );
    }
}
