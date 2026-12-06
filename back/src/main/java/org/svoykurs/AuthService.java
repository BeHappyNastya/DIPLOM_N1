package org.svoykurs;

import com.nimbusds.jose.*;
import com.nimbusds.jose.crypto.*;
import com.nimbusds.jwt.*;
import org.bouncycastle.crypto.generators.SCrypt;
import org.springframework.security.crypto.password.Pbkdf2PasswordEncoder;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;
import java.util.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import static org.svoykurs.Api.*;

@Service
public class AuthService {
    private final JdbcTemplate db; private final byte[] secret;
    private final Pbkdf2PasswordEncoder encoder=Pbkdf2PasswordEncoder.defaultsForSpringSecurity_v5_8();
    AuthService(JdbcTemplate db){this.db=db;secret=Application.env("JWT_SECRET","").getBytes(StandardCharsets.UTF_8);if(secret.length<32)throw new IllegalStateException("JWT_SECRET must be at least 32 bytes");}
    Map<String,Object> user(int id){var u=first(db.queryForList("SELECT u.user_id,u.first_name,u.email,u.allow_messages,u.allow_marketing,u.status,r.role_name FROM users u JOIN roles r ON r.role_id=u.role_id WHERE u.user_id=?",id));u.put("allow_messages",dbFlag(u.get("allow_messages")));u.put("allow_marketing",dbFlag(u.get("allow_marketing")));return u;}
    static ResponseStatusException unauthorized(){return new ResponseStatusException(HttpStatus.UNAUTHORIZED,"Войдите в аккаунт");}
    Map<String,Object> verify(String token,String type){try{var jwt=SignedJWT.parse(token);if(!JWSAlgorithm.HS256.equals(jwt.getHeader().getAlgorithm())||!jwt.verify(new MACVerifier(secret)))throw unauthorized();var c=jwt.getJWTClaimsSet();if(!type.equals(c.getStringClaim("type"))||c.getExpirationTime()==null||!c.getExpirationTime().after(new Date()))throw unauthorized();var u=user(id(c.getClaim("sub")));if(!"ACTIVE".equals(u.get("status")))throw unauthorized();return u;}catch(Exception e){throw unauthorized();}}
    Map<String,Object> current(String authorization){if(authorization==null||!authorization.startsWith("Bearer "))throw unauthorized();return verify(authorization.substring(7),"access");}
    private String token(int id,String type,long seconds){try{var jwt=new SignedJWT(new JWSHeader(JWSAlgorithm.HS256),new JWTClaimsSet.Builder().subject(String.valueOf(id)).claim("type",type).issueTime(new Date()).expirationTime(new Date(System.currentTimeMillis()+seconds*1000)).jwtID(UUID.randomUUID().toString()).build());jwt.sign(new MACSigner(secret));return jwt.serialize();}catch(JOSEException e){throw new IllegalStateException(e);}}
    Map<String,Object> tokens(int id){return Map.of("accessToken",token(id,"access",900),"refreshToken",token(id,"refresh",604800));}
    Map<String,Object> register(Map<String,Object> b){String name=text(b.get("first_name"),100),email=text(b.get("email"),254).toLowerCase(Locale.ROOT);if(!(b.get("password") instanceof String p)||p.length()<10||p.length()>128||!p.matches("(?s).*\\p{L}.*")||!p.matches("(?s).*\\d.*")||!p.equals(b.get("confirmPassword"))||!Boolean.TRUE.equals(b.get("terms"))||!email.matches("[^\\s@]+@[^\\s@]+\\.[^\\s@]+"))throw bad("Проверьте почту, пароль и согласие с условиями");
        int id=insertId(db,"INSERT INTO users(role_id,first_name,email,password_hash,allow_messages,allow_marketing) VALUES(1,?,?,?,?,?)",name,email,"pbkdf2:"+encoder.encode(p),Boolean.TRUE.equals(b.get("allow_messages")),Boolean.TRUE.equals(b.get("allow_marketing")));return tokens(id);}
    void changeProfile(int id,Map<String,Object> b){
        String name=text(b.get("first_name"),100);var old=first(db.queryForList("SELECT email,password_hash FROM users WHERE user_id=?",id));
        String email=b.containsKey("email")?text(b.get("email"),254).toLowerCase(Locale.ROOT):String.valueOf(old.get("email"));
        if(!email.matches("[^\\s@]+@[^\\s@]+\\.[^\\s@]+"))throw bad("Некорректная почта");
        String next=String.valueOf(b.getOrDefault("new_password","")),hash=String.valueOf(old.get("password_hash"));
        if(!email.equals(old.get("email"))||!next.isEmpty()){
            if(!matches(String.valueOf(b.getOrDefault("current_password","")),hash))throw bad("Неверный текущий пароль");
            if(!next.isEmpty()){if(next.length()<10||next.length()>128||!next.matches("(?s).*\\p{L}.*")||!next.matches("(?s).*\\d.*")||!next.equals(b.get("confirm_password")))throw bad("Проверьте новый пароль");hash="pbkdf2:"+encoder.encode(next);}
        }
        db.update("UPDATE users SET first_name=?,email=?,password_hash=?,allow_messages=?,allow_marketing=? WHERE user_id=?",name,email,hash,flag(b.get("allow_messages")),flag(b.get("allow_marketing")),id);
    }
    boolean matches(String p,String hash){try{if(hash.startsWith("pbkdf2:"))return encoder.matches(p,hash.substring(7));String[] a=hash.split(":");if(a.length!=2)return false;byte[] result=SCrypt.generate(p.getBytes(StandardCharsets.UTF_8),a[0].getBytes(StandardCharsets.UTF_8),16384,8,1,64);return MessageDigest.isEqual(result,HexFormat.of().parseHex(a[1]));}catch(Exception e){return false;}}
    Map<String,Object> login(Map<String,Object> b){String email=text(b.get("email"),254).toLowerCase(Locale.ROOT);if(!(b.get("password") instanceof String p)||p.length()>128)throw unauthorized();var rows=db.queryForList("SELECT * FROM users WHERE email=?",email);if(rows.isEmpty())throw unauthorized();var u=rows.getFirst();String hash=(String)u.get("password_hash");if(!"ACTIVE".equals(u.get("status"))||!matches(p,hash))throw unauthorized();if(!hash.startsWith("pbkdf2:"))db.update("UPDATE users SET password_hash=? WHERE user_id=? AND password_hash=?","pbkdf2:"+encoder.encode(p),uid(u),hash);return tokens(uid(u));}
}
@RestController @RequestMapping("/api/auth")
class AuthController {
    private final AuthService auth;private final JdbcTemplate db;
    AuthController(AuthService auth,JdbcTemplate db){this.auth=auth;this.db=db;}
    @PostMapping("/register") Object register(@RequestBody Map<String,Object> b){return auth.register(b);}
    @PostMapping("/login") Object login(@RequestBody Map<String,Object> b){return auth.login(b);}
    @PostMapping("/refresh") Object refresh(@RequestBody Map<String,Object> b){return auth.tokens(uid(auth.verify(String.valueOf(b.get("refreshToken")),"refresh")));}
    @GetMapping("/me") Object me(@RequestHeader(value="Authorization",required=false) String a){return auth.current(a);}
    @PatchMapping("/me") Object update(@RequestHeader(value="Authorization",required=false) String a,@RequestBody Map<String,Object> b){int id=uid(auth.current(a));auth.changeProfile(id,b);return auth.user(id);}
}
