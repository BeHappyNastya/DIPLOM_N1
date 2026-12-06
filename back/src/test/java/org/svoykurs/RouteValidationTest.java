package org.svoykurs;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class RouteValidationTest {
    @Test void readsStops(){var p=Map.of("attraction_id",1,"day_number",2);assertEquals(2,RouteController.points(Map.of("points",List.of(p,p))).size());}
    @Test void refusesSingleStop(){assertThrows(org.springframework.web.server.ResponseStatusException.class,()->RouteController.points(Map.of("points",List.of(Map.of("attraction_id",1,"day_number",1)))));}
    @Test void refusesUnimplementedTransport(){assertThrows(org.springframework.web.server.ResponseStatusException.class,()->RouteController.mode("plane"));}
}
