package org.svoykurs;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class CurrencyServiceTest {
    @Test void convertsThroughByn(){assertEquals(new BigDecimal("150.00"),CurrencyService.convert(new BigDecimal("100"),new BigDecimal("3"),new BigDecimal("2")));}
    @Test void roundsHalfUp(){assertEquals(new BigDecimal("0.33"),CurrencyService.convert(BigDecimal.ONE,BigDecimal.ONE,new BigDecimal("3")));}
    @Test void rejectsUnsupportedCurrency(){assertThrows(org.springframework.web.server.ResponseStatusException.class,()->CurrencyService.code("GBP"));}
    @Test void sameCurrency(){assertEquals(new BigDecimal("123.45"),CurrencyService.convert(new BigDecimal("123.45"),new BigDecimal("0.035"),new BigDecimal("0.035")));}
}
