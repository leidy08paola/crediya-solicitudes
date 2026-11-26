package co.com.crediya.model.solicitud;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class CuotaCalculatorTest {
    @Test void zeroInterestAndMonthlyDecimalRate() {
        assertEquals(new BigDecimal("100.00"), CuotaCalculator.calcularCuota(new BigDecimal("1000"), BigDecimal.ZERO, 10));
        assertEquals(new BigDecimal("88.85"), CuotaCalculator.calcularCuota(new BigDecimal("1000"), new BigDecimal("0.01"), 12));
    }
    @Test void rejectsInvalidFinancialInputs() {
        assertThrows(IllegalArgumentException.class, () -> CuotaCalculator.calcularCuota(new BigDecimal("1000"), new BigDecimal("-0.01"), 12));
        assertThrows(IllegalArgumentException.class, () -> CuotaCalculator.calcularCuota(new BigDecimal("1000"), BigDecimal.ZERO, 0));
    }
}
