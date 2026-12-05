package bank.concurrent;

import java.util.Locale;

/**
 * Единый формат суммы для консольного вывода.
 */
public final class MoneyFormat {

    private MoneyFormat() {
    }

    public static String format(double value) {
        if (Double.isFinite(value) && value == Math.rint(value)) {
            return String.format(Locale.ROOT, "%.0f", value);
        }
        return String.format(Locale.ROOT, "%.2f", value);
    }
}
