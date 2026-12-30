package pt.ritmo.watch;
import org.json.*;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;

final class Plan {
    static final ZoneId ZONE=ZoneId.of("Europe/Lisbon");
    static final DateTimeFormatter DATE=DateTimeFormatter.ISO_LOCAL_DATE;
    static LocalDate today(){return LocalDate.now(ZONE);}
    static String fingerprint(JSONObject e){return new JSONArray().put(e.optString("d")).put(e.optString("a")).put(e.optString("b")).put(e.optString("t")).put(e.optString("n")).toString();}
    static LocalDateTime start(JSONObject e){return LocalDateTime.of(LocalDate.parse(e.optString("d")),LocalTime.parse(e.optString("a")));}
    static LocalDateTime end(JSONObject e){LocalDateTime a=start(e);LocalDateTime b=LocalDateTime.of(a.toLocalDate(),LocalTime.parse(e.optString("b")));return b.isAfter(a)?b:b.plusDays(1);}
    static List<JSONObject> events(JSONObject data){
        List<JSONObject> result=new ArrayList<>();if(data==null)return result;
        JSONArray a=data.optJSONArray("events");if(a==null)return result;
        for(int i=0;i<a.length();i++){JSONObject e=a.optJSONObject(i);if(e!=null)try{start(e);end(e);result.add(e);}catch(Exception ignored){}}
        result.sort(Comparator.comparing(e->start(e)));return result;
    }
    static List<JSONObject> day(JSONObject data,LocalDate d){
        List<JSONObject> out=new ArrayList<>();for(JSONObject e:events(data))if(start(e).toLocalDate().equals(d))out.add(e);return out;
    }
    static JSONObject next(JSONObject data){
        LocalDateTime now=LocalDateTime.now(ZONE);
        for(JSONObject e:events(data))if(!e.optBoolean("done")&&end(e).isAfter(now))return e;return null;
    }
    static JSONObject nextFuture(JSONObject data){
        LocalDateTime now=LocalDateTime.now(ZONE);
        for(JSONObject e:events(data))if(!e.optBoolean("done")&&start(e).isAfter(now))return e;return null;
    }
    static int[] progress(JSONObject data,LocalDate date){
        LocalDate mon=date.minusDays(date.getDayOfWeek().getValue()-1);int study=0,gym=0,goal=360;
        if(data!=null&&data.optJSONObject("weeks")!=null){JSONObject w=data.optJSONObject("weeks").optJSONObject(mon.toString());if(w!=null)goal=(int)Math.round(w.optDouble("goal",6)*60);}
        for(JSONObject e:events(data)){LocalDate d=start(e).toLocalDate();if(d.isBefore(mon)||!d.isBefore(mon.plusDays(7))||!e.optBoolean("done"))continue;
            if(e.optString("t").equals("study"))study+=(int)Duration.between(start(e),end(e)).toMinutes();if(e.optString("t").equals("gym"))gym++;
        }return new int[]{study,Math.max(1,goal),gym};
    }
    static String hours(int m){return (m/60)+"h"+(m%60==0?"":String.format(Locale.ROOT,"%02d",m%60));}
    static String time(JSONObject e){return e.optString("a")+" – "+e.optString("b")+(end(e).toLocalDate().isAfter(start(e).toLocalDate())?" +1":"");}
}
