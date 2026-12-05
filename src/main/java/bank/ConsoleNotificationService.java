package bank;

import bank.domain.*;
import bank.ports.*;

public class ConsoleNotificationService implements NotificationService {

    @Override
    public void notify(String message) {
        System.out.println(message);
    }
}
