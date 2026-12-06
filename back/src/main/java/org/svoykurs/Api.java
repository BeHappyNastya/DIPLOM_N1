package org.svoykurs;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.bind.annotation.*;
import org.springframework.http.ResponseEntity;
import org.springframework.dao.DataIntegrityViolationException;
import java.util.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import java.sql.Statement;

final class Api {
    static ResponseStatusException bad(String s){return new ResponseStatusException(HttpStatus.BAD_REQUEST,s);}
    static ResponseStatusException forbidden(){return new ResponseStatusException(HttpStatus.FORBIDDEN,"Доступ запрещён");}
    static ResponseStatusException missing(){return new ResponseStatusException(HttpStatus.NOT_FOUND,"Объект не найден");}
    static ResponseStatusException unavailable(String s){return new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,s);}
    static String text(Object v,int max){if(!(v instanceof String s)||s.trim().isEmpty()||s.trim().length()>max)throw bad("Некорректное текстовое поле");return s.trim();}
    static int integer(Object v,int min,int max){try{int n=new java.math.BigDecimal(String.valueOf(v)).intValueExact();if(n>=min&&n<=max)return n;}catch(Exception ignored){}throw bad("Некорректное число");}
    static int id(Object v){return integer(v,1,Integer.MAX_VALUE);}
    static boolean flag(Object v){if(v instanceof Boolean b)return b;throw bad("Ожидается логическое значение");}
    static Map<String,Object> ok(){return Map.of("ok",true);}
    static Map<String,Object> first(List<Map<String,Object>> rows){if(rows.isEmpty())throw missing();return rows.getFirst();}
    static int insertId(JdbcTemplate db,String sql,Object... args){
        var keys=new GeneratedKeyHolder();
        db.update(connection->{var statement=connection.prepareStatement(sql,Statement.RETURN_GENERATED_KEYS);for(int i=0;i<args.length;i++)statement.setObject(i+1,args[i]);return statement;},keys);
        Number key=keys.getKey();if(key==null)throw new IllegalStateException("Missing generated key");return id(key);
    }
    static boolean dbFlag(Object value){return Boolean.TRUE.equals(value)||(value instanceof Number n&&n.intValue()==1);}
    static int uid(Map<String,Object> u){return id(u.get("user_id"));}
    static void role(Map<String,Object> u,String... roles){if(!Arrays.asList(roles).contains(u.get("role_name")))throw forbidden();}
}
@RestControllerAdvice
class ApiErrors {
    @ExceptionHandler(ResponseStatusException.class) ResponseEntity<Map<String,Object>> error(ResponseStatusException e){return ResponseEntity.status(e.getStatusCode()).body(Map.of("message",e.getReason()==null?"Ошибка запроса":e.getReason()));}
    @ExceptionHandler(DataIntegrityViolationException.class) ResponseEntity<Map<String,Object>> conflict(){return ResponseEntity.status(409).body(Map.of("message","Конфликт данных"));}
}
