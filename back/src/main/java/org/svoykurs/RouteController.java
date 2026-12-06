package org.svoykurs;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.net.URI;
import java.net.http.*;
import java.time.Duration;
import java.util.*;
import static org.svoykurs.Api.*;

@RestController @RequestMapping("/api/routes")
public class RouteController {
    private final JdbcTemplate db;private final AuthService auth;private final ObjectMapper json;
    private final HttpClient http=HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
    RouteController(JdbcTemplate db,AuthService auth,ObjectMapper json){this.db=db;this.auth=auth;this.json=json;}
    record Point(int attractionId,int dayNumber){}
    static String mode(Object v){if(!List.of("car","foot","bike").contains(String.valueOf(v)))throw bad("Выберите транспорт");return String.valueOf(v);}
    static List<Point> points(Map<String,Object> b){if(!(b.get("points") instanceof List<?> p)||p.size()<2||p.size()>25)throw bad("Добавьте от 2 до 25 точек");return p.stream().map(x->{if(!(x instanceof Map<?,?> m))throw bad("Некорректная точка");return new Point(id(m.get("attraction_id")),integer(m.get("day_number"),1,365));}).toList();}
    @GetMapping Object list(@RequestHeader(value="Authorization",required=false) String a){int u=uid(auth.current(a));var routes=db.queryForList("SELECT r.*,d.plan FROM routes r LEFT JOIN route_details d ON d.route_id=r.route_id WHERE r.user_id=? ORDER BY r.route_id DESC",u);var pts=db.queryForList("SELECT p.*,a.title,a.latitude,a.longitude,a.category,a.continent,a.country,a.city,a.description,a.source_url FROM route_points p JOIN routes r ON r.route_id=p.route_id JOIN attractions a ON a.attraction_id=p.attraction_id WHERE r.user_id=? ORDER BY p.`position`",u);for(var r:routes)r.put("points",pts.stream().filter(p->Objects.equals(p.get("route_id"),r.get("route_id"))).toList());return routes;}
    @PostMapping("/calculate") Object calculate(@RequestHeader(value="Authorization",required=false) String a,@RequestBody Map<String,Object> b){auth.current(a);String mode=mode(b.get("transport"));var coords=new StringJoiner(";");for(var p:points(b)){var loc=first(db.queryForList("SELECT latitude,longitude FROM attractions WHERE attraction_id=? AND status='PUBLISHED'",p.attractionId()));coords.add(loc.get("longitude")+","+loc.get("latitude"));}String base=Application.env("OSRM_"+mode.toUpperCase(Locale.ROOT)+"_URL","https://routing.openstreetmap.de/routed-"+mode);try{var req=HttpRequest.newBuilder(URI.create(base+"/route/v1/driving/"+coords+"?overview=full&geometries=geojson&steps=false")).timeout(Duration.ofSeconds(15)).header("User-Agent","SvoyKurs-StudentDemo/0.3").build();var res=http.send(req,HttpResponse.BodyHandlers.ofString());var data=json.readTree(res.body());if("NoRoute".equals(data.path("code").asText()))throw bad("Маршрут недоступен для этого транспорта");if(res.statusCode()!=200)throw new IllegalStateException();var r=data.path("routes").path(0);if(r.isMissingNode())throw bad("Маршрут недоступен для этого транспорта");return Map.of("distance",r.path("distance"),"duration",r.path("duration"),"geometry",r.path("geometry"),"source","OSRM / OpenStreetMap");}catch(ResponseStatusException e){throw e;}catch(Exception e){throw unavailable("Сервис маршрутизации временно недоступен");}}
    private Object save(Map<String,Object> b,int u,Integer id){var pp=points(b);String title=text(b.get("title"),200),mode=mode(b.get("transport"));int rid;if(id==null)rid=insertId(db,"INSERT INTO routes(user_id,title,transport) VALUES(?,?,?)",u,title,mode);else{if(db.update("UPDATE routes SET title=?,transport=? WHERE route_id=? AND user_id=?",title,mode,id,u)==0)throw missing();rid=id;db.update("DELETE FROM route_points WHERE route_id=?",rid);}int pos=0;for(var p:pp){first(db.queryForList("SELECT 1 AS found FROM attractions WHERE attraction_id=? AND status='PUBLISHED'",p.attractionId()));db.update("INSERT INTO route_points(route_id,`position`,attraction_id,day_number) VALUES(?,?,?,?)",rid,pos++,p.attractionId(),p.dayNumber());}if(b.get("plan")!=null){try{String plan=json.writeValueAsString(PlanValidation.validate(b.get("plan"),pp.size()));if(plan.length()>100000)throw bad("Слишком большой маршрут");db.update("INSERT INTO route_details(route_id,plan) VALUES(?,?) AS incoming ON DUPLICATE KEY UPDATE plan=incoming.plan",rid,plan);}catch(com.fasterxml.jackson.core.JsonProcessingException e){throw bad("Некорректный маршрут");}}return Map.of("route_id",rid);}
    @PostMapping @Transactional Object create(@RequestHeader(value="Authorization",required=false) String a,@RequestBody Map<String,Object> b){return save(b,uid(auth.current(a)),null);}
    @PutMapping("/{id}") @Transactional Object update(@PathVariable int id,@RequestHeader(value="Authorization",required=false) String a,@RequestBody Map<String,Object> b){return save(b,uid(auth.current(a)),id);}
    @DeleteMapping("/{id}") Object delete(@PathVariable int id,@RequestHeader(value="Authorization",required=false) String a){db.update("DELETE FROM routes WHERE route_id=? AND user_id=?",id,uid(auth.current(a)));return ok();}
}
