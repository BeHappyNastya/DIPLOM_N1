package org.svoykurs;

import com.fasterxml.jackson.databind.*;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.sql.*;
import java.time.Duration;
import java.util.*;
import java.util.regex.Pattern;

/** Explicit local operator commands; no public administrative endpoint. */
final class CatalogTools {
    static boolean run(String[] args) throws Exception {
        if(args.length==0||!List.of("make-admin","import-catalog","import-hospitality").contains(args[0]))return false;
        String url=Application.jdbcUrl();
        Class.forName("com.mysql.cj.jdbc.Driver");
        try(var c=DriverManager.getConnection(url,Application.dbUser(),Application.env("DB_PASSWORD",""))){
            if(args[0].equals("make-admin")){
                if(args.length!=2)throw new IllegalArgumentException("Usage: make-admin EMAIL");
                try(var p=c.prepareStatement("UPDATE users SET role_id=3 WHERE email=? AND status='ACTIVE'")){p.setString(1,args[1].toLowerCase(Locale.ROOT));System.out.println("Updated accounts: "+p.executeUpdate());}
            }else if(args[0].equals("import-hospitality")) HospitalityImport.run(c); else importCatalog(c);
        }
        return true;
    }
    private static void importCatalog(Connection c)throws Exception{
        var json=new ObjectMapper();var client=HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
        var continents=Map.of("Q46","Europe","Q48","Asia","Q15","Africa","Q49","North America","Q18","South America","Q538","Oceania","Q51","Antarctica");
        for(var spec:List.of(new String[]{"ATTRACTION","Q570116","300"},new String[]{"HOTEL","Q27686","100"})){
            int target=Integer.parseInt(spec[2]),existing;
            try(var p=c.prepareStatement("SELECT COUNT(*) FROM attractions WHERE category=?")){p.setString(1,spec[0]);try(var r=p.executeQuery()){r.next();existing=r.getInt(1);}}
            if(existing>=target)continue;
            String sparql="SELECT ?item ?itemLabel ?itemDescription ?coord ?countryLabel ?continent WHERE { ?item wdt:P31 wd:"+spec[1]+"; wdt:P625 ?coord; wdt:P17 ?country. ?country wdt:P30 ?continent. SERVICE wikibase:label { bd:serviceParam wikibase:language \"ru,en\". } } LIMIT "+target*3;
            var req=HttpRequest.newBuilder(URI.create("https://query.wikidata.org/sparql?format=json&query="+URLEncoder.encode(sparql,StandardCharsets.UTF_8))).timeout(Duration.ofSeconds(60)).header("User-Agent","SvoyKurs-StudentDemo/0.3 (manual catalog import)").header("Accept","application/sparql-results+json").build();
            var res=client.send(req,HttpResponse.BodyHandlers.ofString());if(res.statusCode()!=200)throw new IllegalStateException("Wikidata HTTP "+res.statusCode());
            int count=existing;
            for(var row:json.readTree(res.body()).path("results").path("bindings")){
                if(count>=target)break;var m=Pattern.compile("^Point\\(([-\\d.]+) ([-\\d.]+)\\)$").matcher(value(row,"coord"));String region=continents.get(value(row,"continent").replaceFirst(".*/",""));String title=value(row,"itemLabel");if(!m.matches()||region==null||title.isBlank()||title.matches("Q\\d+"))continue;
                double lon=Double.parseDouble(m.group(1)),lat=Double.parseDouble(m.group(2));String source=value(row,"item").replace("http://","https://");if(source.isBlank())continue;
                try(var p=c.prepareStatement("INSERT INTO attractions(title,description,country,city,category,continent,latitude,longitude,source_url) SELECT ?,?,?,'',?,?,?,?,? FROM DUAL WHERE NOT EXISTS(SELECT 1 FROM attractions WHERE source_url=? OR (category=? AND ABS(latitude-?)<0.0001 AND ABS(longitude-?)<0.0001))")){
                    p.setString(1,trim(title,200));p.setString(2,trim(value(row,"itemDescription"),2000));p.setString(3,trim(value(row,"countryLabel"),100));p.setString(4,spec[0]);p.setString(5,region);p.setDouble(6,lat);p.setDouble(7,lon);p.setString(8,source);p.setString(9,source);p.setString(10,spec[0]);p.setDouble(11,lat);p.setDouble(12,lon);count+=p.executeUpdate();
                }
            }
            System.out.printf("%s: %d / %d%n",spec[0],count,target);
        }
    }
    private static String value(JsonNode row,String name){return row.path(name).path("value").asText("");}
    private static String trim(String s,int max){return s.substring(0,Math.min(s.length(),max));}
}
