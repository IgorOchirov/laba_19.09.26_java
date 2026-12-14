package bank.persistence;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class SqlMoneyTest {

    @Test
    void roundsToTwoDecimalPlaces() {
        assertAll(
                () -> assertEquals(new BigDecimal("10.56"), SqlMoney.toDecimal(10.556)),
                () -> assertEquals(new BigDecimal("0.01"), SqlMoney.toDecimal(0.005)),
                () -> assertEquals(10.56, SqlMoney.toDouble(new BigDecimal("10.56")), 0.0001)
        );
    }

    @Test
    void rejectsNonFiniteAmounts() {
        assertAll(
                () -> assertThrows(IllegalArgumentException.class,
                        () -> SqlMoney.toDecimal(Double.NaN)),
                () -> assertThrows(IllegalArgumentException.class,
                        () -> SqlMoney.toDecimal(Double.POSITIVE_INFINITY)),
                () -> assertThrows(IllegalArgumentException.class,
                        () -> SqlMoney.toDouble(null))
        );
    }
}
