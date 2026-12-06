package org.svoykurs;
import java.util.*;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class PlanValidationTest {
 @Test void calculatesFuelAndTickets(){var leg=Map.of("mode","car","minutes",120,"km",200,"consumption",8,"fuelPrice",2,"ticketPrice",10);var stay=Map.of("days",0,"hours",3);var p=PlanValidation.validate(Map.of("start","2026-12-10","currency","BYN","notes","","legs",List.of(leg),"stays",List.of(stay,stay)),2);var s=(Map<?,?>)p.get("summary");assertEquals(new BigDecimal("42.00"),s.get("cost"));assertEquals("2026-12-10 05:00",s.get("finalArrival"));}
 @Test void refusesMissingLegs(){assertThrows(org.springframework.web.server.ResponseStatusException.class,()->PlanValidation.validate(Map.of("start","2026-12-10","currency","BYN","legs",List.of(),"stays",List.of()),2));}
}
