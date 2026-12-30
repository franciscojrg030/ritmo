package pt.ritmo.watch;

import android.app.*;
import android.content.*;
import android.os.Build;
import org.json.JSONObject;
import java.time.*;

public class ReminderReceiver extends BroadcastReceiver {
    private static final String CHANNEL="ritmo-reminders";
    static boolean enabled(Context c){return c.getSharedPreferences("ritmo-options",0).getBoolean("reminders",false);}
    static void setEnabled(Context c,boolean enabled){
        c.getSharedPreferences("ritmo-options",0).edit().putBoolean("reminders",enabled).apply();
        if(!enabled){
            AlarmManager am=(AlarmManager)c.getSystemService(Context.ALARM_SERVICE);
            am.cancel(PendingIntent.getBroadcast(c,1,new Intent(c,ReminderReceiver.class).setAction("NEXT"),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT));
            am.cancel(PendingIntent.getBroadcast(c,2,new Intent(c,ReminderReceiver.class).setAction("SNOOZE_FIRE"),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT));
            ((NotificationManager)c.getSystemService(Context.NOTIFICATION_SERVICE)).cancelAll();
        }
    }
    static void schedule(Context c){
        if(!enabled(c))return;
        RitmoApi api=new RitmoApi(c);if(!api.signedIn())return;
        JSONObject data=api.cached();AlarmManager am=(AlarmManager)c.getSystemService(Context.ALARM_SERVICE);
        Intent intent=new Intent(c,ReminderReceiver.class).setAction("NEXT");
        long now=System.currentTimeMillis();
        for(JSONObject e:Plan.events(data)){
            if(e.optBoolean("done"))continue;
            long when=Plan.start(e).atZone(Plan.ZONE).toInstant().toEpochMilli()-10*60000L;
            if(when<=now||when>now+7*86400000L)continue;
            intent.putExtra("event",e.optString("id")).putExtra("stamp",Plan.fingerprint(e));
            PendingIntent pi=PendingIntent.getBroadcast(c,1,intent,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,when,pi);return;
        }
        am.cancel(PendingIntent.getBroadcast(c,1,intent,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE));
    }
    @Override public void onReceive(Context c,Intent intent){
        if(!enabled(c))return;RitmoApi api=new RitmoApi(c);if(!api.signedIn())return;
        String action=intent.getAction(),id=intent.getStringExtra("event"),stamp=intent.getStringExtra("stamp");
        JSONObject event=null;for(JSONObject e:Plan.events(api.cached()))if(e.optString("id").equals(id)&&Plan.fingerprint(e).equals(stamp)&&!e.optBoolean("done")){event=e;break;}
        if("NEXT".equals(action))schedule(c);
        if(event==null||Plan.end(event).isBefore(LocalDateTime.now(Plan.ZONE)))return;
        if("NEXT".equals(action)&&Plan.start(event).isBefore(LocalDateTime.now(Plan.ZONE)))return;
        if("SNOOZE".equals(action)){
            Intent fire=new Intent(c,ReminderReceiver.class).setAction("SNOOZE_FIRE").putExtra("event",id).putExtra("stamp",stamp);
            ((AlarmManager)c.getSystemService(Context.ALARM_SERVICE)).setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,System.currentTimeMillis()+300000L,PendingIntent.getBroadcast(c,2,fire,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE));
            ((NotificationManager)c.getSystemService(Context.NOTIFICATION_SERVICE)).cancel(10);return;
        }
        NotificationManager nm=(NotificationManager)c.getSystemService(Context.NOTIFICATION_SERVICE);
        NotificationChannel channel=new NotificationChannel(CHANNEL,"Ritmo · Atividades",NotificationManager.IMPORTANCE_HIGH);channel.enableVibration(true);nm.createNotificationChannel(channel);
        if(Build.VERSION.SDK_INT>=33&&c.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)!=android.content.pm.PackageManager.PERMISSION_GRANTED)return;
        PendingIntent open=PendingIntent.getActivity(c,10,new Intent(c,MainActivity.class),PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
        Intent snooze=new Intent(c,ReminderReceiver.class).setAction("SNOOZE").putExtra("event",id).putExtra("stamp",stamp);
        PendingIntent sn=PendingIntent.getBroadcast(c,3,snooze,PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
        Notification n=new Notification.Builder(c,CHANNEL).setSmallIcon(pt.ritmo.watch.R.drawable.ic_ritmo).setContentTitle(event.optString("n")).setContentText(Plan.time(event)).setContentIntent(open).setAutoCancel(true).addAction(new Notification.Action.Builder(null,"Adiar 5 min",sn).build()).build();
        nm.notify(10,n);
    }
}
