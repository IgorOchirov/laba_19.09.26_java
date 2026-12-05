package bank.domain;

import java.time.Clock;
import java.time.DayOfWeek;
import java.time.LocalDate;

/**
 * Этап 3 (OCP): комиссия зависит от дня недели.
 * Clock передаётся снаружи, поэтому поведение тестируется без реального времени.
 */
public class WeekendCommissionPolicy implements CommissionPolicy {

    private static final double WEEKEND_RATE = 0.01;
    private static final double WEEKDAY_RATE = 0.003;

    private final Clock clock;
    private final double weekendRate;
    private final double weekdayRate;

    public WeekendCommissionPolicy(Clock clock) {
        this(clock, WEEKEND_RATE, WEEKDAY_RATE);
    }

    public WeekendCommissionPolicy(Clock clock, double weekendRate, double weekdayRate) {
        if (clock == null) {
            throw new IllegalArgumentException("Clock must not be null");
        }
        if (weekendRate < 0 || weekdayRate < 0) {
            throw new IllegalArgumentException("Rates must not be negative");
        }
        this.clock = clock;
        this.weekendRate = weekendRate;
        this.weekdayRate = weekdayRate;
    }

    @Override
    public double calculate(double amount) {
        return amount * rateFor(LocalDate.now(clock).getDayOfWeek());
    }

    private double rateFor(DayOfWeek day) {
        boolean weekend = day == DayOfWeek.SATURDAY || day == DayOfWeek.SUNDAY;
        return weekend ? weekendRate : weekdayRate;
    }
}
