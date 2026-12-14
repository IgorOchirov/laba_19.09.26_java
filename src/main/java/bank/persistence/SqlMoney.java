package bank.persistence;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Преобразование денег между доменным {@code double} и SQL {@code NUMERIC(19,2)}.
 *
 * <p>Доменная модель исторически использует double, чтобы не ломать прежние
 * практики и тесты. На границе с БД суммы фиксируются до двух знаков через
 * {@link BigDecimal}, а в PostgreSQL хранятся в NUMERIC(19,2). Это не заменяет
 * полноценный Money-тип, но не позволяет двоичному представлению double
 * протекать в БД.</p>
 */
public final class SqlMoney {

    private SqlMoney() {
    }

    public static BigDecimal toDecimal(double amount) {
        if (!Double.isFinite(amount)) {
            throw new IllegalArgumentException("Amount must be finite: " + amount);
        }
        return BigDecimal.valueOf(amount).setScale(2, RoundingMode.HALF_UP);
    }

    public static double toDouble(BigDecimal amount) {
        if (amount == null) {
            throw new IllegalArgumentException("Amount must not be null");
        }
        return amount.doubleValue();
    }

    public static double toDouble(BigDecimal amount, double fallback) {
        return amount == null ? fallback : amount.doubleValue();
    }
}
