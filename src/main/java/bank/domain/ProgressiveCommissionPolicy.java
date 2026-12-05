package bank.domain;

/**
 * Этап 3 (OCP): прогрессивная комиссия.
 * До 100 000 — 0.5%, сумма свыше 100 000 — 1%.
 */
public class ProgressiveCommissionPolicy implements CommissionPolicy {

    private static final double THRESHOLD = 100_000;
    private static final double BASE_RATE = 0.005;
    private static final double HIGH_RATE = 0.01;

    @Override
    public double calculate(double amount) {
        if (amount <= 0) {
            return 0;
        }
        if (amount <= THRESHOLD) {
            return amount * BASE_RATE;
        }
        return THRESHOLD * BASE_RATE + (amount - THRESHOLD) * HIGH_RATE;
    }
}
