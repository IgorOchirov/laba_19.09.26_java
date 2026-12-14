package bank.concurrent.pool;

import bank.domain.AccountNumber;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Random;

/**
 * Генератор воспроизводимой нагрузки: корректные переводы, бизнес-ошибки и
 * одна техническая ошибка. Все ID уникальны, но пары счетов и суммы могут
 * повторяться.
 */
public final class OrderGenerator {

    private static final AccountNumber UNKNOWN_ACCOUNT =
            new AccountNumber("9999999999");

    private OrderGenerator() {
    }

    public static List<TransferOrder> generate(
            List<AccountNumber> accounts,
            SimulationSettings settings) {
        if (accounts == null || accounts.size() < 2) {
            throw new IllegalArgumentException(
                    "At least two accounts are required");
        }
        Random random = new Random(settings.randomSeed());
        List<TransferOrder> orders = new ArrayList<>(settings.orderCount());

        for (int index = 0; index < settings.orderCount(); index++) {
            String id = String.format(
                    Locale.ROOT,
                    "ORD-%06d",
                    index + 1);
            AccountNumber from = accounts.get(
                    random.nextInt(accounts.size()));
            AccountNumber to = differentAccount(accounts, from, random);
            double amount = 10.0 + random.nextDouble() * 490.0;
            long delay = settings.simulatedDelayMillis();

            TransferOrder order;
            if (index == 3) {
                order = new TransferOrder(
                        id,
                        from,
                        to,
                        amount,
                        delay,
                        true);
            } else {
                int category = index % settings.invalidEveryNth();
                order = switch (category) {
                    case 0 -> new TransferOrder(
                            id,
                            from,
                            to,
                            settings.initialBalance() * 10.0 + 1.0,
                            delay,
                            false);
                    case 1 -> new TransferOrder(
                            id,
                            from,
                            to,
                            invalidAmount(index, settings.invalidEveryNth()),
                            delay,
                            false);
                    case 2 -> new TransferOrder(
                            id,
                            from,
                            UNKNOWN_ACCOUNT,
                            amount,
                            delay,
                            false);
                    case 3 -> new TransferOrder(
                            id,
                            from,
                            from,
                            amount,
                            delay,
                            false);
                    default -> new TransferOrder(
                            id,
                            from,
                            to,
                            amount,
                            delay,
                            false);
                };
            }
            orders.add(order);
        }
        return List.copyOf(orders);
    }

    private static AccountNumber differentAccount(
            List<AccountNumber> accounts,
            AccountNumber from,
            Random random) {
        AccountNumber candidate;
        do {
            candidate = accounts.get(random.nextInt(accounts.size()));
        } while (candidate.equals(from));
        return candidate;
    }

    private static double invalidAmount(int index, int invalidEveryNth) {
        int variant = (index / invalidEveryNth) % 3;
        return switch (variant) {
            case 0 -> 0.0;
            case 1 -> -100.0;
            default -> Double.NaN;
        };
    }
}
