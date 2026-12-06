package org.svoykurs;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.zaxxer.hikari.HikariDataSource;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.servlet.config.annotation.*;
import javax.sql.DataSource;

@SpringBootApplication
public class Application implements WebMvcConfigurer {
    public static void main(String[] args) throws Exception { if(!CatalogTools.run(args)) SpringApplication.run(Application.class,args); }
    static String env(String name,String fallback){ return System.getenv().getOrDefault(name,fallback); }
    static String jdbcUrl(){return "jdbc:mysql://"+env("DB_HOST","localhost")+":"+env("DB_PORT","3306")+"/"+env("DB_NAME","svoy_kurs")+"?sslMode=DISABLED&allowPublicKeyRetrieval=true&connectionTimeZone=UTC&forceConnectionTimeZoneToSession=true&characterEncoding=UTF-8&connectTimeout=5000";}
    static String dbUser(){return env("DB_USER","svoy_app");}
    @Override public void addCorsMappings(CorsRegistry registry){registry.addMapping("/api/**").allowedOrigins(env("FRONT_ORIGIN","http://localhost:3000")).allowedMethods("GET","POST","PATCH","PUT","DELETE","OPTIONS").allowedHeaders("*");}
    @Bean(destroyMethod="close") DataSource dataSource(ObjectMapper json) throws Exception {
        HikariDataSource ds=new HikariDataSource();
        ds.setJdbcUrl(jdbcUrl()); ds.setUsername(dbUser()); ds.setPassword(env("DB_PASSWORD",""));
        ds.setMaximumPoolSize(10); ds.setConnectionTimeout(10000); ds.setInitializationFailTimeout(60000);
        try {
            var schema=new ResourceDatabasePopulator(new ClassPathResource("schema.sql"));
            schema.setSqlScriptEncoding("UTF-8"); schema.execute(ds);
            var db=new JdbcTemplate(ds);
            try(var in=new ClassPathResource("places.json").getInputStream()) {
                var rows=json.readTree(in);
                new TransactionTemplate(new DataSourceTransactionManager(ds)).executeWithoutResult(status->{
                    if(db.queryForObject("SELECT COUNT(*) FROM attractions",Integer.class)==0){
                        for(var row:rows) db.update("INSERT INTO attractions(title,description,country,city,category,continent,latitude,longitude,source_url) VALUES(?,?,?,?, 'ATTRACTION',?,?,?,?)",row.get(0).asText(),row.get(1).asText(),row.get(2).asText(),row.get(3).asText(),row.get(4).asText(),row.get(5).asDouble(),row.get(6).asDouble(),row.get(7).asText());
                    }
                });
            }
            new TransactionTemplate(new DataSourceTransactionManager(ds)).executeWithoutResult(status->{try{SeedV05.apply(db,json);}catch(Exception e){throw new IllegalStateException(e);}});
            return ds;
        }catch(Exception e){ds.close();throw new IllegalStateException("MySQL startup failed: check database, credentials and logs",e);}
    }
}
