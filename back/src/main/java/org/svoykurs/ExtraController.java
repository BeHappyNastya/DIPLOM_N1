package org.svoykurs;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;
import org.springframework.transaction.annotation.Transactional;
import java.util.*;
import java.time.LocalDate;
import java.io.*;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import static org.svoykurs.Api.*;

@RestController @RequestMapping("/api")
public class ExtraController {
    private final JdbcTemplate db; private final AuthService auth;
    ExtraController(JdbcTemplate db,AuthService auth){this.db=db;this.auth=auth;}
    static String image(Object input){
        if(input==null||"".equals(input))return null;
        if(!(input instanceof String s)||s.length()>1500000||!s.matches("(?s)^data:image/(jpeg|png);base64,[A-Za-z0-9+/=]+$"))throw bad("Фото: JPEG/PNG, максимум 1 МБ");
        try {byte[] bytes=Base64.getDecoder().decode(s.substring(s.indexOf(',')+1));if(bytes.length>1048576)throw bad("Фото: максимум 1 МБ");
            try(ImageInputStream stream=ImageIO.createImageInputStream(new ByteArrayInputStream(bytes))){Iterator<ImageReader> readers=ImageIO.getImageReaders(stream);if(!readers.hasNext())throw bad("Некорректное фото");ImageReader reader=readers.next();try{reader.setInput(stream);if(reader.getWidth(0)>2000||reader.getHeight(0)>2000)throw bad("Фото: максимум 2000×2000");var img=reader.read(0);var rgb=new java.awt.image.BufferedImage(img.getWidth(),img.getHeight(),java.awt.image.BufferedImage.TYPE_INT_RGB);var g=rgb.createGraphics();g.setColor(java.awt.Color.WHITE);g.fillRect(0,0,rgb.getWidth(),rgb.getHeight());g.drawImage(img,0,0,null);g.dispose();var out=new ByteArrayOutputStream();ImageIO.write(rgb,"jpeg",out);if(out.size()>1048576)throw bad("Фото: максимум 1 МБ");return "data:image/jpeg;base64,"+Base64.getEncoder().encodeToString(out.toByteArray());}finally{reader.dispose();}}
        }catch(IOException|IllegalArgumentException e){throw bad("Некорректное фото");}
    }
    @PutMapping("/profile/avatar") Object avatar(@RequestHeader(value="Authorization",required=false) String a,@RequestBody Map<String,Object> b){int u=uid(auth.current(a));String photo=image(b.get("photo"));if(photo==null)db.update("DELETE FROM user_avatars WHERE user_id=?",u);else db.update("INSERT INTO user_avatars(user_id,photo) VALUES(?,?) AS incoming ON DUPLICATE KEY UPDATE photo=incoming.photo",u,photo);return ok();}
    @GetMapping("/profile/extras") Object extras(@RequestHeader(value="Authorization",required=false) String a){int u=uid(auth.current(a));return Map.of("avatars",db.queryForList("SELECT photo FROM user_avatars WHERE user_id=?",u),"companions",db.queryForList("SELECT * FROM companions WHERE user_id=? ORDER BY companion_id",u),"reviews",db.queryForList("SELECT r.review_id,r.rating,r.review_text,r.created_at,p.title FROM reviews r JOIN attractions p ON p.attraction_id=r.attraction_id WHERE r.user_id=? ORDER BY r.review_id DESC",u),"notifications",db.queryForList("SELECT m.message_id,m.created_at,u.first_name FROM messages m JOIN users u ON u.user_id=m.sender_id WHERE m.recipient_id=? ORDER BY m.message_id DESC LIMIT 50",u));}
    @PostMapping("/profile/companions") Object companion(@RequestHeader(value="Authorization",required=false) String a,@RequestBody Map<String,Object> b){db.update("INSERT INTO companions(user_id,name,notes) VALUES(?,?,?)",uid(auth.current(a)),text(b.get("name"),100),String.valueOf(b.getOrDefault("notes", "")).substring(0,Math.min(500,String.valueOf(b.getOrDefault("notes", "")).length())));return ok();}
    @DeleteMapping("/profile/companions/{id}") Object remove(@RequestHeader(value="Authorization",required=false) String a,@PathVariable int id){db.update("DELETE FROM companions WHERE companion_id=? AND user_id=?",id,uid(auth.current(a)));return ok();}
    static LocalDate visit(Object input){try{var d=LocalDate.parse(String.valueOf(input));if(d.isAfter(LocalDate.now())||d.isBefore(LocalDate.of(1900,1,1)))throw bad("Некорректная дата посещения");return d;}catch(java.time.format.DateTimeParseException e){throw bad("Укажите дату посещения");}}
}
