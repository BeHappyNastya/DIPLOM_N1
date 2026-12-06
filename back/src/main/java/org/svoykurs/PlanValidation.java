package org.svoykurs;
import java.math.*;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;
import static org.svoykurs.Api.*;
/** Validate persisted client plan and recompute totals from the supplied leg metrics. */
final class PlanValidation {
 static BigDecimal number(Object v,String field,int max){try{var n=new BigDecimal(String.valueOf(v));if(n.signum()<0||n.compareTo(BigDecimal.valueOf(max))>0||n.scale()>12)throw new NumberFormatException();return n;}catch(Exception e){throw bad("Некорректное число: "+field);}}
 static Map<?,?> object(Object v){if(v instanceof Map<?,?> m)return m;throw bad("Некорректный маршрут");}
 static List<?> list(Object v,int size){if(v instanceof List<?> l&&l.size()==size)return l;throw bad("Некорректный маршрут");}
 static String optional(Object v,int max){if(v==null)return "";if(v instanceof String s&&s.length()<=max)return s;throw bad("Некорректный маршрут");}
 static Map<String,Object> validate(Object raw,int count){
  var p=object(raw);String start=optional(p.get("start"),10),currency=optional(p.get("currency"),3),notes=optional(p.get("notes"),2000);
  LocalDate date;try{date=LocalDate.parse(start);if(date.getYear()<1900||date.getYear()>2100)throw new IllegalArgumentException();}catch(Exception e){throw bad("Выберите дату начала");}
  if(!List.of("BYN","RUB","USD","EUR","CNY").contains(currency))throw bad("Некорректный маршрут");
  var legs=list(p.get("legs"),count-1);var stays=list(p.get("stays"),count);var checkedLegs=new ArrayList<Map<String,Object>>();var checkedStays=new ArrayList<Map<String,Object>>();
  BigDecimal fuel=BigDecimal.ZERO,fuelCost=BigDecimal.ZERO,ticketCost=BigDecimal.ZERO,km=BigDecimal.ZERO;long minutes=0;LocalDateTime arrival=null;
  for(int i=0;i<count;i++){
   if(i>0){var l=object(legs.get(i-1));String mode=optional(l.get("mode"),12);if(!List.of("car","foot","bike","plane","rail","water").contains(mode))throw bad("Выберите транспорт");
    int mins=integer(l.get("minutes"),0,525600);var distance=number(l.get("km"),"km",50000);var ticket=number(l.get("ticketPrice"),"ticketPrice",100000000);var consumption=number(l.get("consumption"),"consumption",1000);var price=number(l.get("fuelPrice"),"fuelPrice",100000);
    boolean confirmed=Boolean.TRUE.equals(l.get("confirmed"));if(List.of("plane","rail","water").contains(mode)&&(!confirmed||mins==0))throw bad("Подтвердите переезд у перевозчика и укажите время");
    minutes+=mins;km=km.add(distance);ticketCost=ticketCost.add(ticket);if("car".equals(mode)){var liters=distance.multiply(consumption).movePointLeft(2);fuel=fuel.add(liters);fuelCost=fuelCost.add(liters.multiply(price));}
    var leg=new LinkedHashMap<String,Object>();leg.put("mode",mode);leg.put("minutes",mins);leg.put("km",distance);leg.put("ticket",optional(l.get("ticket"),500));leg.put("ticketPrice",ticket);leg.put("consumption",consumption);leg.put("fuelPrice",price);leg.put("confirmed",confirmed);leg.put("stationFrom",optional(l.get("stationFrom"),200));leg.put("stationTo",optional(l.get("stationTo"),200));checkedLegs.add(leg);
    if(i==count-1)arrival=date.atStartOfDay().plusMinutes(minutes);
   }
   var stay=object(stays.get(i));int days=integer(stay.get("days"),0,30),hours=integer(stay.get("hours"),0,23);minutes+=days*1440L+hours*60L;checkedStays.add(Map.of("days",days,"hours",hours));
  }
  var totals=Map.of("minutes",minutes,"km",km,"fuel",fuel,"fuelCost",fuelCost.setScale(2,RoundingMode.HALF_UP),"ticketCost",ticketCost.setScale(2,RoundingMode.HALF_UP),"cost",fuelCost.add(ticketCost).setScale(2,RoundingMode.HALF_UP),"finalArrival",arrival.format(DateTimeFormatter.ofPattern("uuuu-MM-dd HH:mm")));
  return Map.of("start",start,"currency",currency,"notes",notes,"legs",checkedLegs,"stays",checkedStays,"summary",totals);
 }
}
