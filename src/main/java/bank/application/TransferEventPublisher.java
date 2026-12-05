package bank.application;

import bank.domain.Transaction;
import bank.ports.TransferListener;

import java.util.ArrayList;
import java.util.List;

/**
 * Этап 8: издатель событий перевода (Observer).
 */
public class TransferEventPublisher {

    private final List<TransferListener> listeners = new ArrayList<>();

    public void subscribe(TransferListener listener) {
        if (listener == null) {
            throw new IllegalArgumentException("Listener must not be null");
        }
        listeners.add(listener);
    }

    public void unsubscribe(TransferListener listener) {
        listeners.remove(listener);
    }

    public void publish(Transaction transaction) {
        for (TransferListener listener : new ArrayList<>(listeners)) {
            listener.onTransferCompleted(transaction);
        }
    }

    public int listenerCount() {
        return listeners.size();
    }
}
