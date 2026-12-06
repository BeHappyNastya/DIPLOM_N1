package org.svoykurs;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.core.io.ClassPathResource;
import com.fasterxml.jackson.databind.ObjectMapper;
import static org.svoykurs.Api.*;
final class SeedV05 {
 static void apply(JdbcTemplate db,ObjectMapper json)throws Exception{
   try(var in=new ClassPathResource("places-v05.json").getInputStream()){
    for(var r:json.readTree(in)){
     String key=r.get(8).asText(),title=r.get(0).asText();
     if(db.queryForObject("SELECT COUNT(*) FROM catalog_seed WHERE seed_key=?",Integer.class,key)>0)continue;
     var old=db.queryForList("SELECT attraction_id FROM attractions WHERE category='ATTRACTION' AND (title=? OR (ABS(latitude-?)<0.0002 AND ABS(longitude-?)<0.0002)) LIMIT 1",title,r.get(5).asDouble(),r.get(6).asDouble());
     int id=old.isEmpty()?insertId(db,"INSERT INTO attractions(title,description,country,city,category,continent,latitude,longitude,source_url) VALUES(?,?,?,?,'ATTRACTION',?,?,?,?)",title,r.get(1).asText(),r.get(2).asText(),r.get(3).asText(),r.get(4).asText(),r.get(5).asDouble(),r.get(6).asDouble(),r.get(7).asText()):id(old.getFirst().get("attraction_id"));
     db.update("INSERT INTO catalog_seed(seed_key,attraction_id) VALUES(?,?)",key,id);
    }
   }
   try(var in=new ClassPathResource("news-v05.json").getInputStream()){
    for(var r:json.readTree(in))db.update("INSERT INTO news(title,body,source_url,status) SELECT ?,?,?,'PUBLISHED' FROM DUAL WHERE NOT EXISTS(SELECT 1 FROM news WHERE title=?)",r.get("title").asText(),r.get("body").asText(),r.get("source").asText(),r.get("title").asText());
   }
 }
}
