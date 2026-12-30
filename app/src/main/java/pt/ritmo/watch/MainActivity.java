package pt.ritmo.watch;
import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.*;
import android.text.InputType;
import android.view.*;
import android.view.inputmethod.InputMethodManager;
import android.content.Context;
import android.widget.*;
import androidx.wear.tiles.TileService;
import org.json.JSONObject;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.*;

public class MainActivity extends Activity {
    private static final int BG=0xff102338, PANEL=0xff1a3854, WHITE=0xfff4f9fe, BLUE=0xff79d9ff, ORANGE=0xffffa35c, MUTED=0xffaec4d9;
    private static final Locale PT=new Locale("pt","PT");
    private RitmoApi api; private JSONObject plan; private LocalDate selected=Plan.today();
    private final ExecutorService executor=Executors.newSingleThreadExecutor();
    private final Handler handler=new Handler(Looper.getMainLooper());
    private LinearLayout body; private ScrollView scroll; private int screen=0; private boolean busy=false,foreground=false;
    private String status=""; private EditText email,pass;
    private final Runnable periodic=new Runnable(){public void run(){if(foreground&&api.signedIn()&&!busy&&screen!=3)sync();if(foreground)handler.postDelayed(this,45000);}};
    @Override public void onCreate(Bundle b){super.onCreate(b);getWindow().setStatusBarColor(BG);getWindow().setNavigationBarColor(BG);api=new RitmoApi(this);plan=api.cached();render();if(api.signedIn())sync();}
    @Override protected void onResume(){super.onResume();foreground=true;handler.removeCallbacks(periodic);handler.postDelayed(periodic,45000);}
    @Override protected void onPause(){foreground=false;handler.removeCallbacks(periodic);super.onPause();}
    @Override protected void onDestroy(){handler.removeCallbacks(periodic);executor.shutdown();super.onDestroy();}
    int dp(float n){return Math.round(n*getResources().getDisplayMetrics().density);}
    GradientDrawable bg(int color,int radius){GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(radius));return d;}
    TextView text(String s,int size,int color,boolean bold){TextView v=new TextView(this);v.setText(s);v.setTextSize(size);v.setTextColor(color);v.setGravity(Gravity.CENTER);if(bold)v.setTypeface(Typeface.DEFAULT,Typeface.BOLD);return v;}
    void gap(int h){Space s=new Space(this);body.addView(s,new LinearLayout.LayoutParams(1,dp(h)));}
    void line(String s,int size,int color,boolean bold){body.addView(text(s,size,color,bold),new LinearLayout.LayoutParams(-1,-2));}
    Button button(String label,Runnable action,boolean primary){Button b=new Button(this);b.setText(label);b.setAllCaps(false);b.setTextColor(primary?BG:WHITE);b.setTextSize(13);b.setMinHeight(dp(44));b.setMinimumHeight(dp(44));b.setPadding(dp(6),0,dp(6),0);b.setBackground(bg(primary?ORANGE:PANEL,22));b.setOnClickListener(v->action.run());b.setEnabled(!busy);return b;}
    void addButton(String label,Runnable action,boolean primary){LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,dp(44));p.topMargin=dp(5);body.addView(button(label,action,primary),p);}
    void show(int n){screen=n;render();}
    void render(){
        int y=scroll==null||screen==3?0:scroll.getScrollY();
        scroll=new ScrollView(this);scroll.setFillViewport(true);scroll.setBackgroundColor(BG);scroll.setVerticalScrollBarEnabled(false);
        body=new LinearLayout(this);body.setOrientation(LinearLayout.VERTICAL);body.setGravity(Gravity.CENTER_HORIZONTAL);
        int safe=getResources().getConfiguration().isScreenRound()?Math.max(14,getResources().getConfiguration().screenWidthDp/9):10;
        body.setPadding(dp(safe),dp(25),dp(safe),dp(28));scroll.addView(body,new ScrollView.LayoutParams(-1,-2));setContentView(scroll);
        line("Ritmo.",23,BLUE,true);gap(4);
        if(!api.signedIn()){loginScreen();return;}
        if(screen==3){settings();return;}
        if(screen==0)home();else if(screen==1)agenda();else progress();
        if(!status.isEmpty()){gap(5);line(status,11,MUTED,false);}
        gap(5);
        addButton(screen==0?"Agenda":"Início",()->show(screen==0?1:0),false);
        if(screen!=2)addButton("Progresso",()->show(2),false);
        addButton("Definições",()->show(3),false);
        if(screen!=0)scroll.post(()->scroll.scrollTo(0,y));
    }
    void loginScreen(){
        line("A tua agenda, no pulso",12,MUTED,false);gap(7);
        email=new EditText(this);email.setHint("Email");email.setContentDescription("Email da conta Ritmo");email.setTextColor(WHITE);email.setHintTextColor(MUTED);email.setTextSize(13);
        email.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);email.setSingleLine(true);body.addView(email,new LinearLayout.LayoutParams(-1,dp(44)));
        pass=new EditText(this);pass.setHint("Palavra-passe");pass.setContentDescription("Palavra-passe da conta Ritmo");pass.setTextColor(WHITE);pass.setHintTextColor(MUTED);pass.setTextSize(13);
        pass.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_PASSWORD);pass.setSingleLine(true);body.addView(pass,new LinearLayout.LayoutParams(-1,dp(44)));
        if(!status.isEmpty())line(status,11,MUTED,false);
        addButton("Entrar",()->{
            String e=email.getText().toString().trim(),p=pass.getText().toString();if(e.isEmpty()||p.isEmpty()){Toast.makeText(this,"Preenche os dois campos.",Toast.LENGTH_SHORT).show();return;}
            pass.setText("");((InputMethodManager)getSystemService(Context.INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(pass.getWindowToken(),0);
            runTask(()->{api.login(e,p);return api.fetch();},"A entrar…");
        },true);
        line("Usa a mesma conta da app do telemóvel.",11,MUTED,false);
    }
    int eventColor(JSONObject e){switch(e.optString("t")){case "gym":return ORANGE;case "study":return BLUE;default:return WHITE;}}
    void eventCard(JSONObject e,boolean action){
        LinearLayout c=new LinearLayout(this);c.setOrientation(LinearLayout.VERTICAL);c.setGravity(Gravity.CENTER);c.setPadding(dp(7),dp(8),dp(7),dp(8));c.setBackground(bg(PANEL,18));
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.topMargin=dp(6);body.addView(c,lp);
        c.addView(text(Plan.time(e),13,eventColor(e),true));c.addView(text(e.optString("n"),15,WHITE,true));
        if(action){
            boolean done=e.optBoolean("done");Button b=button(done?"Desmarcar":"Concluir",()->{
                String id=e.optString("id"),fp=Plan.fingerprint(e);runTask(()->api.complete(id,done,!done,fp),"A guardar…");
            },!done);
            c.addView(b,new LinearLayout.LayoutParams(-1,dp(44)));
        }
        if(e.optBoolean("done"))c.addView(text("✓ Concluída",11,BLUE,false));
    }
    void home(){
        JSONObject next=Plan.next(plan);line("A seguir",12,MUTED,false);
        if(next==null){gap(8);line("Sem atividades pendentes",16,WHITE,true);}else{
            LocalDate d=Plan.start(next).toLocalDate();if(!d.equals(Plan.today()))line(d.format(DateTimeFormatter.ofPattern("EEE d MMM",PT)),12,MUTED,false);
            else if(!Plan.start(next).isAfter(LocalDateTime.now(Plan.ZONE)))line("Em curso",12,ORANGE,true);
            eventCard(next,true);
        }
        gap(8);int[] p=Plan.progress(plan,Plan.today());line("Matemática  "+Plan.hours(p[0])+" / "+Plan.hours(p[1]),12,BLUE,true);line("Ginásio  "+p[2]+" / 4",12,ORANGE,true);
        addButton("Atualizar",this::sync,false);
    }
    void agenda(){
        line("Agenda",17,WHITE,true);
        line(selected.format(DateTimeFormatter.ofPattern("EEE, d MMM",PT)),12,MUTED,false);
        LinearLayout nav=new LinearLayout(this);nav.setGravity(Gravity.CENTER);
        for(String s:new String[]{"‹","Hoje","›"}){
            Button b=button(s,()->{selected=s.equals("Hoje")?Plan.today():selected.plusDays(s.equals("‹")?-1:1);render();},false);
            nav.addView(b,new LinearLayout.LayoutParams(0,dp(44),1));
        }body.addView(nav,new LinearLayout.LayoutParams(-1,dp(44)));
        List<JSONObject> es=Plan.day(plan,selected);if(es.isEmpty()){gap(8);line("Dia livre",16,MUTED,true);}
        else for(JSONObject e:es)eventCard(e,true);
    }
    void progress(){
        int[] p=Plan.progress(plan,Plan.today());line("Esta semana",16,WHITE,true);gap(7);
        line("Matemática",13,BLUE,false);line(Plan.hours(p[0])+" / "+Plan.hours(p[1]),23,BLUE,true);bar(p[0],p[1],BLUE);gap(8);
        line("Ginásio",13,ORANGE,false);line(p[2]+" / 4",23,ORANGE,true);bar(p[2],4,ORANGE);
    }
    void bar(int n,int max,int col){ProgressBar p=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);p.setMax(max);p.setProgress(Math.min(n,max));p.setProgressTintList(android.content.res.ColorStateList.valueOf(col));body.addView(p,new LinearLayout.LayoutParams(-1,dp(8)));}
    void settings(){
        line("Definições",16,WHITE,true);gap(4);
        boolean enabled=ReminderReceiver.enabled(this);
        addButton(enabled?"Desligar lembretes":"Ativar lembretes",()->{
            if(enabled){ReminderReceiver.setEnabled(this,false);render();}
            else if(Build.VERSION.SDK_INT>=33&&checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED)requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS},42);
            else{ReminderReceiver.setEnabled(this,true);ReminderReceiver.schedule(this);render();}
        },false);
        line("Lembretes locais ≈10 min antes. Podem ser atrasados pelo sistema.",11,MUTED,false);
        addButton("Sincronizar agora",this::sync,false);
        addButton("Terminar sessão",()->new AlertDialog.Builder(this).setMessage("Terminar sessão e limpar a cópia deste relógio?").setPositiveButton("Sim",(d,w)->{
            ReminderReceiver.setEnabled(this,false);api.logout();plan=null;status="";screen=0;TileService.getUpdater(this).requestUpdate(RitmoTile.class);render();
        }).setNegativeButton("Não",null).show(),false);
        addButton("Voltar",()->show(0),true);
        if(!status.isEmpty())line(status,11,MUTED,false);
    }
    @Override public void onRequestPermissionsResult(int r,String[] p,int[] g){super.onRequestPermissionsResult(r,p,g);if(r==42&&g.length>0&&g[0]==PackageManager.PERMISSION_GRANTED){ReminderReceiver.setEnabled(this,true);ReminderReceiver.schedule(this);render();}}
    void sync(){if(api.signedIn())runTask(api::fetch,"A sincronizar…");}
    interface Task {JSONObject run()throws Exception;}
    void runTask(Task task,String loading){
        if(busy)return;busy=true;status=loading;render();
        executor.execute(()->{
            JSONObject v=null;String error=null;try{v=task.run();}catch(Exception e){error=e.getMessage()==null?"Sem ligação.":e.getMessage();}
            final JSONObject updated=v;final String failure=error;
            runOnUiThread(()->{
                if(isDestroyed()||isFinishing())return;busy=false;
                if(updated!=null){plan=updated;status="Sincronizado · "+LocalTime.now(Plan.ZONE).format(DateTimeFormatter.ofPattern("HH:mm"));ReminderReceiver.schedule(this);TileService.getUpdater(this).requestUpdate(RitmoTile.class);}
                else {if(!api.signedIn()){plan=null;ReminderReceiver.setEnabled(this,false);TileService.getUpdater(this).requestUpdate(RitmoTile.class);}status=failure+(api.signedIn()&&plan!=null?" · cópia local":"");}
                render();
            });
        });
    }
}
