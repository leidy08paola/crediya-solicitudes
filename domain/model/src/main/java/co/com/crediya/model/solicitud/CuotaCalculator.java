package co.com.crediya.model.solicitud;
import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
public final class CuotaCalculator {
    private CuotaCalculator() { }
    public static BigDecimal calcularCuota(BigDecimal monto, BigDecimal tasaMensual, int plazoMeses) {
        if (monto == null || monto.signum() <= 0 || tasaMensual == null || tasaMensual.signum() < 0 || plazoMeses <= 0)
            throw new IllegalArgumentException("Datos inválidos para calcular cuota");
        if (tasaMensual.signum() == 0) return monto.divide(BigDecimal.valueOf(plazoMeses), 2, RoundingMode.HALF_UP);
        BigDecimal potencia = BigDecimal.ONE.add(tasaMensual).pow(plazoMeses, MathContext.DECIMAL64);
        return monto.multiply(tasaMensual, MathContext.DECIMAL64)
                .divide(BigDecimal.ONE.subtract(BigDecimal.ONE.divide(potencia, MathContext.DECIMAL64)), MathContext.DECIMAL64)
                .setScale(2, RoundingMode.HALF_UP);
    }
}
