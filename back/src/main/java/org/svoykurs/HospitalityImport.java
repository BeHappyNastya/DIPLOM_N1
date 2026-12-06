package org.svoykurs;
import java.sql.*;
import java.net.*;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.*;
import java.util.regex.Pattern;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.JsonNode;
final class HospitalityImport {
 static String val(JsonNode r,String k){return r.path(k).path("value").asText("");}
 static String trim(String s,int n){return s.substring(0,Math.min(n,s.length()));}
 static void run(Connection c)throws Exception{
  var regions=Map.of("Q46","Europe","Q48","Asia","Q15","Africa","Q49","North America","Q18","South America","Q538","Oceania");
  var http=HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();var json=new ObjectMapper();
  for(var region:regions.entrySet())for(var spec:List.of(new String[]{"HOTEL","Q27686","15"},new String[]{"FOOD","Q11707","20"})){
   String category=spec[0],continent=region.getValue();int target=Integer.parseInt(spec[2]),count;
   try(var p=c.prepareStatement("SELECT COUNT(*) FROM attractions WHERE category=? AND continent=?")){p.setString(1,category);p.setString(2,continent);try(var rs=p.executeQuery()){rs.next();count=rs.getInt(1);}}
   if(count>=target)continue;
   String query="SELECT DISTINCT ?item ?itemLabel ?itemDescription ?coord ?countryLabel ?article WHERE { ?item wdt:P31 wd:"+spec[1]+"; wdt:P625 ?coord; wdt:P17 ?country. ?country wdt:P30 wd:"+region.getKey()+". ?article schema:about ?item; schema:isPartOf <https://en.wikipedia.org/>. SERVICE wikibase:label { bd:serviceParam wikibase:language \"ru,en\". } } LIMIT 120";
   try{
    var req=HttpRequest.newBuilder(URI.create("https://query.wikidata.org/sparql?format=json&query="+URLEncoder.encode(query,StandardCharsets.UTF_8))).timeout(Duration.ofSeconds(65)).header("User-Agent","SvoyKurs-StudentDemo/0.5 manual import").header("Accept","application/sparql-results+json").build();var res=http.send(req,HttpResponse.BodyHandlers.ofString());if(res.statusCode()!=200)throw new IllegalStateException("HTTP "+res.statusCode());
    for(var row:json.readTree(res.body()).path("results").path("bindings")){
     if(count>=target)break;var m=Pattern.compile("^Point\\(([-\\d.]+) ([-\\d.]+)\\)$").matcher(val(row,"coord"));String title=val(row,"itemLabel"),url=val(row,"article");if(!m.matches()||title.isBlank()||title.matches("Q\\d+")||url.isBlank())continue;
     double lon=Double.parseDouble(m.group(1)),lat=Double.parseDouble(m.group(2));
     try(var p=c.prepareStatement("INSERT INTO attractions(title,description,country,city,category,continent,latitude,longitude,source_url) SELECT ?,?,?,'',?,?,?,?,? FROM DUAL WHERE NOT EXISTS(SELECT 1 FROM attractions WHERE source_url=? OR (category=? AND ABS(latitude-?)<0.0001 AND ABS(longitude-?)<0.0001))")){
      p.setString(1,trim(title,200));p.setString(2,trim(val(row,"itemDescription"),2000));p.setString(3,trim(val(row,"countryLabel"),100));p.setString(4,category);p.setString(5,continent);p.setDouble(6,lat);p.setDouble(7,lon);p.setString(8,trim(url,500));p.setString(9,trim(url,500));p.setString(10,category);p.setDouble(11,lat);p.setDouble(12,lon);count+=p.executeUpdate();}
    }
   }catch(Exception e){System.err.println(continent+" "+category+": "+e.getMessage());}
   System.out.println(continent+" "+category+": "+count+" / "+target);Thread.sleep(1500);
  }
 }
}
