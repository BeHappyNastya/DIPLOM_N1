package org.svoykurs;

import org.springframework.stereotype.Component;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.socket.*;
import org.springframework.web.socket.handler.TextWebSocketHandler;
import org.springframework.web.socket.config.annotation.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import jakarta.annotation.PreDestroy;
import static org.svoykurs.Api.*;

@Component
public class ChatSocket extends TextWebSocketHandler {
    private record Client(WebSocketSession session,String token,int userId){}
    private final ConcurrentHashMap<String,Client> clients=new ConcurrentHashMap<>();
    private final ScheduledExecutorService scheduler=Executors.newSingleThreadScheduledExecutor();
    @PreDestroy void shutdown(){scheduler.shutdownNow();}
    private final AuthService auth;private final ObjectMapper json;
    ChatSocket(AuthService auth,ObjectMapper json){this.auth=auth;this.json=json;}
    @Override public void afterConnectionEstablished(WebSocketSession s){s.setTextMessageSizeLimit(8192);scheduler.schedule(()->{if(!clients.containsKey(s.getId()))try{s.close(CloseStatus.POLICY_VIOLATION);}catch(Exception ignored){}},10,TimeUnit.SECONDS);}
    @Override protected void handleTextMessage(WebSocketSession s,TextMessage message)throws Exception{try{if(clients.containsKey(s.getId()))return;String token=json.readTree(message.getPayload()).path("token").asText();int u=uid(auth.verify(token,"access"));clients.put(s.getId(),new Client(s,token,u));}catch(Exception e){s.close(CloseStatus.POLICY_VIOLATION);}}
    @Override public void afterConnectionClosed(WebSocketSession s,CloseStatus status){clients.remove(s.getId());}
    void notifyUser(int u){for(var c:clients.values())if(c.userId()==u){try{auth.verify(c.token(),"access");synchronized(c.session()){if(c.session().isOpen())c.session().sendMessage(new TextMessage("{\"event\":\"message:new\"}"));}}catch(Exception e){clients.remove(c.session().getId());try{c.session().close();}catch(Exception ignored){}}}}
}
@Configuration @EnableWebSocket
class SocketConfig implements WebSocketConfigurer {
    private final ChatSocket chat;SocketConfig(ChatSocket chat){this.chat=chat;}
    @Override public void registerWebSocketHandlers(WebSocketHandlerRegistry registry){registry.addHandler(chat,"/ws/chat").setAllowedOrigins(Application.env("FRONT_ORIGIN","http://localhost:3000"));}
}
