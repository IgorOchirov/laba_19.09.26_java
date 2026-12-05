package bank.adapters;

import bank.ports.NotificationService;

/**
 * Этап 5: адаптер порта NotificationService, выводящий сообщения в консоль.
 */
public class ConsoleNotificationAdapter implements NotificationService {

    @Override
    public void notify(String message) {
        System.out.println(message);
    }
}
