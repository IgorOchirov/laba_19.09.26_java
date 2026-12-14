package bank.concurrent.pool;

import bank.domain.AccountNumber;

import java.util.Objects;

/**
 * Заявка на банковский перевод.
 *
 * <p>{@code from} и {@code to} могут быть {@code null}, а сумма — некорректной:
 * такие заявки нужны, чтобы проверить бизнес-отказы. Поля
 * {@code simulatedDelayMillis} и {@code failWithException} — управляемые
 * имитации I/O-задержки и технической ошибки для демонстрационных сценариев.</p>
 */
public record TransferOrder(
        String id,
        AccountNumber from,
        AccountNumber to,
        double amount,
        long simulatedDelayMillis,
        boolean failWithException) {

    public TransferOrder {
        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException("Request id must not be blank");
        }
        if (simulatedDelayMillis < 0) {
            throw new IllegalArgumentException("Simulated delay must not be negative");
        }
    }

    public static TransferOrder of(
            String id,
            AccountNumber from,
            AccountNumber to,
            double amount) {
        return new TransferOrder(id, from, to, amount, 0, false);
    }

    public static TransferOrder delayed(
            String id,
            AccountNumber from,
            AccountNumber to,
            double amount,
            long delayMillis) {
        return new TransferOrder(id, from, to, amount, delayMillis, false);
    }

    public static TransferOrder failing(
            String id,
            AccountNumber from,
            AccountNumber to,
            double amount) {
        return new TransferOrder(
                id,
                from,
                to,
                amount,
                0,
                true);
    }

    public TransferOrder withDelay(long delayMillis) {
        return new TransferOrder(
                id,
                from,
                to,
                amount,
                delayMillis,
                failWithException);
    }

    public boolean validShape() {
        return from != null
                && to != null
                && !from.equals(to)
                && Double.isFinite(amount)
                && amount > 0;
    }

    @Override
    public String toString() {
        return "TransferOrder{" +
                "id='" + id + '\'' +
                ", from=" + (from == null ? "null" : from.value()) +
                ", to=" + (to == null ? "null" : to.value()) +
                ", amount=" + amount +
                ", delay=" + simulatedDelayMillis +
                ", fail=" + failWithException +
                '}';
    }

    /**
     * Удобная проверка на непустой номер счёта без раскрытия деталей записи.
     */
    public static boolean hasAccount(AccountNumber number) {
        return Objects.nonNull(number);
    }
}
