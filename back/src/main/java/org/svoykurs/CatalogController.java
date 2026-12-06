package org.svoykurs;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import java.util.*;
import static org.svoykurs.Api.*;

@RestController @RequestMapping("/api")
public class CatalogController {
    private final JdbcTemplate db;private final AuthService auth;
    CatalogController(JdbcTemplate db,AuthService auth){this.db=db;this.auth=auth;}
    @GetMapping("/health") Object health(){db.queryForObject("SELECT 1",Integer.class);return Map.of("status","ok");}
    @GetMapping("/places") Object places(@RequestParam(defaultValue="") String q,@RequestParam(defaultValue="") String category,@RequestParam(defaultValue="") String continent){return db.queryForList("SELECT a.*,(SELECT AVG(r.rating) FROM reviews r WHERE r.attraction_id=a.attraction_id) AS rating FROM attractions a WHERE a.status='PUBLISHED' AND (?='' OR CONCAT(a.title,' ',a.city,' ',a.country) LIKE ?) AND (?='' OR a.category=?) AND (?='' OR a.continent=?) ORDER BY a.title",q,"%"+q+"%",category,category,continent,continent);}
    @GetMapping("/places/{id}/reviews") Object reviews(@PathVariable int id){var rows=db.queryForList("SELECT r.*,u.first_name,d.visited,d.photo FROM reviews r JOIN users u ON u.user_id=r.user_id LEFT JOIN review_details d ON d.review_id=r.review_id WHERE r.attraction_id=? ORDER BY r.created_at DESC",id);var comments=db.queryForList("SELECT c.*,u.first_name FROM comments c JOIN users u ON u.user_id=c.user_id JOIN reviews r ON r.review_id=c.review_id WHERE r.attraction_id=? ORDER BY c.created_at",id);for(var r:rows)r.put("comments",comments.stream().filter(c->Objects.equals(c.get("review_id"),r.get("review_id"))).toList());return rows;}
    @PostMapping("/places/{id}/reviews") @Transactional Object review(@PathVariable int id,@RequestHeader(value="Authorization",required=false) String a,@RequestBody Map<String,Object> b){int u=uid(auth.current(a)),rating=integer(b.get("rating"),1,5);String body=text(b.get("review_text"),2000);first(db.queryForList("SELECT 1 AS found FROM attractions WHERE attraction_id=? AND status='PUBLISHED'",id));int rid=insertId(db,"INSERT INTO reviews(user_id,attraction_id,rating,review_text) VALUES(?,?,?,?)",u,id,rating,body);if(b.containsKey("visited"))db.update("INSERT INTO review_details(review_id,visited,photo) VALUES(?,?,?)",rid,ExtraController.visit(b.get("visited")),ExtraController.image(b.get("photo")));return ok();}
    @PostMapping("/places/reviews/{id}/comments") Object comment(@PathVariable int id,@RequestHeader(value="Authorization",required=false) String a,@RequestBody Map<String,Object> b){db.update("INSERT INTO comments(review_id,user_id,comment_text) VALUES(?,?,?)",id,uid(auth.current(a)),text(b.get("comment_text"),1000));return ok();}
    @DeleteMapping("/places/reviews/{id}") Object deleteReview(@PathVariable int id,@RequestHeader(value="Authorization",required=false) String a){db.update("DELETE FROM reviews WHERE review_id=? AND user_id=?",id,uid(auth.current(a)));return ok();}
    @GetMapping("/favorites") Object favorites(@RequestHeader(value="Authorization",required=false) String a){return db.queryForList("SELECT a.* FROM attractions a JOIN favorites f ON f.attraction_id=a.attraction_id WHERE f.user_id=?",uid(auth.current(a)));}
    @PostMapping("/favorites/{id}") @Transactional Object favorite(@PathVariable int id,@RequestHeader(value="Authorization",required=false) String a){int u=uid(auth.current(a));db.update("INSERT INTO favorites(user_id,attraction_id) VALUES(?,?) ON DUPLICATE KEY UPDATE attraction_id=favorites.attraction_id",u,id);return ok();}
    @DeleteMapping("/favorites/{id}") Object unfavorite(@PathVariable int id,@RequestHeader(value="Authorization",required=false) String a){db.update("DELETE FROM favorites WHERE user_id=? AND attraction_id=?",uid(auth.current(a)),id);return ok();}
}
