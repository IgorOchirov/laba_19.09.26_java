package bank.concurrent;

/**
 * Сравнение денежных сумм с допуском на ошибку округления double.
 *
 * <p>Инвариант банка проверяется по сумме многих дробных значений: даже при
 * корректных переводах итоговая сумма может отличаться от начальной на
 * несколько ULP. Точное сравнение {@code Double.compare} здесь даёт ложные
 * срабатывания.</p>
 */
public final class AmountMath {

    private static final double RELATIVE_EPSILON = 1e-6;

    private AmountMath() {
    }

    public static boolean approximatelyEqual(double first, double second) {
        if (!Double.isFinite(first) || !Double.isFinite(second)) {
            return Double.compare(first, second) == 0;
        }
        double scale = Math.max(
                1.0,
                Math.max(Math.abs(first), Math.abs(second)));
        return Math.abs(first - second) <= RELATIVE_EPSILON * scale;
    }
}
