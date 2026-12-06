package org.svoykurs;

import org.springframework.stereotype.Service;
import org.springframework.web.bind.annotation.*;
import com.fasterxml.jackson.databind.*;
import java.math.*;
import java.net.URI;
import java.net.http.*;
import java.time.*;
import java.util.*;
import static org.svoykurs.Api.*;

@Service
class CurrencyService {
    static final Set<String> CODES=Set.of("BYN","RUB","USD","EUR","CNY");
    record Snapshot(Map<String,BigDecimal> rates,String date,Instant fetchedAt){}
    private Snapshot cache;
    private final ObjectMapper json;
    private final HttpClient http=HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
    CurrencyService(ObjectMapper json){this.json=json;}
    synchronized Snapshot rates(){if(cache!=null&&cache.fetchedAt().plusSeconds(3600).isAfter(Instant.now()))return cache;
        try{var req=HttpRequest.newBuilder(URI.create("https://api.nbrb.by/exrates/rates?periodicity=0")).timeout(Duration.ofSeconds(10)).header("Accept","application/json").build();var res=http.send(req,HttpResponse.BodyHandlers.ofString());if(res.statusCode()!=200)throw new IllegalStateException();var data=json.readTree(res.body());var rates=new TreeMap<String,BigDecimal>();rates.put("BYN",BigDecimal.ONE);String date=null;for(var row:data){String c=row.path("Cur_Abbreviation").asText();if(!CODES.contains(c)||c.equals("BYN"))continue;var scale=row.path("Cur_Scale").decimalValue();var rate=row.path("Cur_OfficialRate").decimalValue();String d=row.path("Date").asText().substring(0,10);LocalDate.parse(d);if(date!=null&&!date.equals(d))throw new IllegalStateException();date=d;if(scale.signum()<=0||rate.signum()<=0)throw new IllegalStateException();rates.put(c,rate.divide(scale,MathContext.DECIMAL128));}if(!rates.keySet().containsAll(CODES))throw new IllegalStateException();cache=new Snapshot(Map.copyOf(rates),date,Instant.now());return cache;
        }catch(Exception e){if(cache!=null)return cache;throw unavailable("Курсы валют временно недоступны");}}
    static BigDecimal convert(BigDecimal amount,BigDecimal from,BigDecimal to){return amount.multiply(from).divide(to,2,RoundingMode.HALF_UP);}
    static String code(String c){if(!CODES.contains(c))throw bad("Неподдерживаемая валюта");return c;}
    Map<String,Object> metadata(Snapshot s){return Map.of("rates",s.rates(),"base","BYN","date",s.date(),"source","NBRB","stale",s.fetchedAt().plusSeconds(3600).isBefore(Instant.now()));}
}
@RestController @RequestMapping("/api/currency")
public class CurrencyController {
    private final CurrencyService service;CurrencyController(CurrencyService service){this.service=service;}
    @GetMapping("/rates") Object rates(){return service.metadata(service.rates());}
    @GetMapping("/convert") Object convert(@RequestParam BigDecimal amount,@RequestParam String from,@RequestParam String to){if(amount.signum()<0||amount.compareTo(new BigDecimal("1000000000"))>0||amount.scale()>8)throw bad("Некорректная сумма");CurrencyService.code(from);CurrencyService.code(to);var s=service.rates();var result=new LinkedHashMap<>(service.metadata(s));result.put("amount",amount);result.put("from",from);result.put("to",to);result.put("result",CurrencyService.convert(amount,s.rates().get(from),s.rates().get(to)));return result;}
}
