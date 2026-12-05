package bank.domain;

/**
 * Этап 3 (OCP): фиксированная комиссия.
 */
public class FixedCommissionPolicy implements CommissionPolicy {

    private final double fee;

    public FixedCommissionPolicy(double fee) {
        if (fee < 0) {
            throw new IllegalArgumentException("Fee must not be negative");
        }
        this.fee = fee;
    }

    @Override
    public double calculate(double amount) {
        return fee;
    }
}
