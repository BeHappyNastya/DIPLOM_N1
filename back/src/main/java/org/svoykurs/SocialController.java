package org.svoykurs;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import java.util.*;
import static org.svoykurs.Api.*;

@RestController @RequestMapping("/api")
public class SocialController {
    private final JdbcTemplate db;private final AuthService auth;private final ChatSocket chat;
    SocialController(JdbcTemplate db,AuthService auth,ChatSocket chat){this.db=db;this.auth=auth;this.chat=chat;}
    @GetMapping("/messages") Object messages(@RequestHeader(value="Authorization",required=false) String a){int u=uid(auth.current(a));return db.queryForList("SELECT m.*,s.first_name AS sender_name,t.first_name AS recipient_name FROM messages m JOIN users s ON s.user_id=m.sender_id JOIN users t ON t.user_id=m.recipient_id WHERE sender_id=? OR recipient_id=? ORDER BY message_id DESC",u,u);}
    @PostMapping("/messages") Object send(@RequestHeader(value="Authorization",required=false) String a,@RequestBody Map<String,Object> b){int u=uid(auth.current(a)),target=id(b.get("recipient_id"));if(u==target)throw bad("Нельзя написать себе");var rows=db.queryForList("SELECT allow_messages FROM users WHERE user_id=? AND status='ACTIVE'",target);if(rows.isEmpty()||!dbFlag(rows.getFirst().get("allow_messages")))throw forbidden();int mid=insertId(db,"INSERT INTO messages(sender_id,recipient_id,message_text) VALUES(?,?,?)",u,target,text(b.get("message_text"),2000));var msg=first(db.queryForList("SELECT * FROM messages WHERE message_id=?",mid));chat.notifyUser(target);return msg;}
    @PostMapping("/partners") Object apply(@RequestHeader(value="Authorization",required=false) String a,@RequestBody Map<String,Object> b){int u=uid(auth.current(a));String type=String.valueOf(b.get("company_type"));if(!List.of("HOTEL","AGENCY").contains(type))throw bad("Выберите тип");db.update("INSERT INTO partner_requests(user_id,company_name,company_type,phone,details) VALUES(?,?,?,?,?)",u,text(b.get("company_name"),200),type,text(b.get("phone"),60),text(b.get("details"),2000));return ok();}
    @GetMapping("/partners") Object partners(@RequestHeader(value="Authorization",required=false) String a){var u=auth.current(a);return "ADMIN".equals(u.get("role_name"))?db.queryForList("SELECT * FROM partner_requests"):db.queryForList("SELECT * FROM partner_requests WHERE user_id=?",uid(u));}
    @PostMapping("/partners/{id}/approve") @Transactional Object approve(@RequestHeader(value="Authorization",required=false) String a,@PathVariable int id){role(auth.current(a),"ADMIN");var p=first(db.queryForList("SELECT user_id FROM partner_requests WHERE request_id=? AND status='PENDING' FOR UPDATE",id));db.update("UPDATE partner_requests SET status='APPROVED' WHERE request_id=?",id);db.update("UPDATE users SET role_id=2 WHERE user_id=? AND role_id=1",uid(p));return ok();}
    @GetMapping("/news") Object news(){return db.queryForList("SELECT news_id,title,body,source_url FROM news WHERE status='PUBLISHED' ORDER BY news_id DESC");}
    @PostMapping("/news") Object create(@RequestHeader(value="Authorization",required=false) String a,@RequestBody Map<String,Object> b){var u=auth.current(a);role(u,"ADMIN","MANAGER");db.update("INSERT INTO news(title,body,user_id) VALUES(?,?,?)",text(b.get("title"),200),text(b.get("body"),2000),uid(u));return ok();}
    @GetMapping("/news/pending") Object pending(@RequestHeader(value="Authorization",required=false) String a){role(auth.current(a),"ADMIN");return db.queryForList("SELECT * FROM news WHERE status='PENDING'");}
    @PostMapping("/news/{id}/publish") Object publish(@RequestHeader(value="Authorization",required=false) String a,@PathVariable int id){role(auth.current(a),"ADMIN");db.update("UPDATE news SET status='PUBLISHED' WHERE news_id=?",id);return ok();}
}
