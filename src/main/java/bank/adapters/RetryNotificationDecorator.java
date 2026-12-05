package bank.adapters;

import bank.ports.NotificationService;

/**
 * Этап 7: декоратор с повторными попытками (без реального network I/O).
 */
public class RetryNotificationDecorator implements NotificationService {

    private final NotificationService delegate;
    private final int maxAttempts;

    public RetryNotificationDecorator(NotificationService delegate, int maxAttempts) {
        if (delegate == null) {
            throw new IllegalArgumentException("Delegate must not be null");
        }
        if (maxAttempts < 1) {
            throw new IllegalArgumentException("Max attempts must be at least 1");
        }
        this.delegate = delegate;
        this.maxAttempts = maxAttempts;
    }

    @Override
    public void notify(String message) {
        RuntimeException lastFailure = null;
        for (int attempt = 1; attempt <= maxAttempts; attempt++) {
            try {
                delegate.notify(message);
                return;
            } catch (RuntimeException failure) {
                lastFailure = failure;
            }
        }
        throw lastFailure;
    }
}
