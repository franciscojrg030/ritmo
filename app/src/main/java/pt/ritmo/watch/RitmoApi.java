package pt.ritmo.watch;

import android.content.Context;
import org.json.*;
import java.net.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.time.Instant;

final class RitmoApi {
    // Public, intentionally identical to the existing GitHub Pages app. Never use a service-role key.
    private static final String BASE="https://dbwmbpzngrjlicmhmjew.supabase.co";
    private static final String KEY="sb_publishable__lW0rvXGNqQlDM4F1u6ThQ_f-BEyqA2";
    final SecureStore store;
    JSONObject session;
    RitmoApi(Context context){store=new SecureStore(context);try{String s=store.get("session");if(s!=null)session=new JSONObject(s);}catch(JSONException ignored){}}
    boolean signedIn(){return session!=null;}
    String owner() throws JSONException {return session.getJSONObject("user").getString("id");}
    static class ApiException extends IOException {final int code; ApiException(int n,String m){super(m);code=n;}}
    private String request(String method,String path,JSONObject body,String token,boolean returning) throws Exception {
        HttpURLConnection c=(HttpURLConnection)new URL(BASE+path).openConnection();
        c.setRequestMethod(method);c.setConnectTimeout(15000);c.setReadTimeout(15000);c.setInstanceFollowRedirects(false);
        c.setRequestProperty("apikey",KEY);c.setRequestProperty("Accept","application/json");
        if(token!=null)c.setRequestProperty("Authorization","Bearer "+token);
        if(returning)c.setRequestProperty("Prefer","return=representation");
        try{
            if(body!=null){c.setDoOutput(true);c.setRequestProperty("Content-Type","application/json");
                try(OutputStream out=c.getOutputStream()){out.write(body.toString().getBytes(StandardCharsets.UTF_8));}}
            int code=c.getResponseCode();
            if(code<200||code>=300)throw new ApiException(code,code==401||code==403?"Sessão expirada ou acesso não autorizado.":code==400?"Não foi possível validar o pedido.":"Erro de ligação ("+code+").");
            try(InputStream input=c.getInputStream();ByteArrayOutputStream out=new ByteArrayOutputStream()){
                byte[] b=new byte[4096];int n;while((n=input.read(b))!=-1)out.write(b,0,n);
                return out.toString("UTF-8");
            }
        }finally{c.disconnect();}
    }
    private void saveSession(JSONObject s)throws Exception{
        if(!s.has("access_token")||!s.has("refresh_token")||!s.has("user"))throw new IOException("Resposta de autenticação inválida.");
        s.put("watch_expires_at",System.currentTimeMillis()/1000+s.optLong("expires_in",3600));
        store.put("session",s.toString());session=s;
    }
    void login(String email,String password)throws Exception{
        JSONObject p=new JSONObject().put("email",email).put("password",password);
        try{saveSession(new JSONObject(request("POST","/auth/v1/token?grant_type=password",p,null,false)));}
        catch(ApiException e){if(e.code==400||e.code==401)throw new IOException("Confirma o email e a palavra-passe.");throw e;}
    }
    private String token(boolean force)throws Exception{
        if(session==null)throw new IOException("Entra na tua conta Ritmo.");
        if(force||session.optLong("watch_expires_at")<System.currentTimeMillis()/1000+60){
            try{
                JSONObject p=new JSONObject().put("refresh_token",session.getString("refresh_token"));
                JSONObject updated=new JSONObject(request("POST","/auth/v1/token?grant_type=refresh_token",p,null,false));
                // Check the account before persisting a refreshed credential.
                if(!updated.getJSONObject("user").getString("id").equals(owner()))throw new IOException("Conta diferente.");
                saveSession(updated);
            }catch(ApiException e){if(e.code==400||e.code==401||e.code==403){logout();throw new IOException("Sessão terminada. Volta a entrar.");}throw e;}
        }
        return session.getString("access_token");
    }
    private String rowPath() throws JSONException {
        return "/rest/v1/app_data?user_id=eq."+owner()+"&app=eq.ritmo";
    }
    JSONObject fetch() throws Exception {
        String body;
        String t=token(false);
        try{body=request("GET",rowPath()+"&select=data,revision",null,t,false);}
        catch(ApiException e){if(e.code!=401)throw e;body=request("GET",rowPath()+"&select=data,revision",null,token(true),false);}
        JSONArray rows=new JSONArray(body);
        if(rows.length()==0)throw new IOException("Ainda não há plano na nuvem. Ativa a sincronização no Ritmo do telemóvel.");
        if(rows.length()!=1)throw new IOException("Não foi possível identificar a cópia correta.");
        JSONObject row=rows.getJSONObject(0),data=row.getJSONObject("data");
        if(data.optJSONArray("events")==null||data.optJSONObject("weeks")==null)throw new IOException("Plano inválido.");
        store.put("cache",data.toString());store.put("cache_at",String.valueOf(System.currentTimeMillis()));
        return data;
    }
    JSONObject complete(String id,boolean expected,boolean desired,String fingerprint)throws Exception{
        // Always read the current document, change only one event and use its revision as a compare-and-swap.
        for(int attempt=0;attempt<3;attempt++){
            JSONArray rows=new JSONArray(request("GET",rowPath()+"&select=data,revision",null,token(false),false));
            if(rows.length()!=1)throw new IOException("Cópia indisponível.");
            JSONObject row=rows.getJSONObject(0),current=row.getJSONObject("data");
            JSONArray es=current.getJSONArray("events");JSONObject match=null;
            for(int i=0;i<es.length();i++){JSONObject e=es.optJSONObject(i);if(e!=null&&id.equals(e.optString("id"))){if(match!=null)throw new IOException("Identificador duplicado.");match=e;}}
            if(match==null||!Plan.fingerprint(match).equals(fingerprint))throw new IOException("Atividade alterada. Atualiza a agenda.");
            if(match.optBoolean("done")==desired)return fetch();
            if(match.optBoolean("done")!=expected)throw new IOException("Atividade modificada noutro dispositivo. Atualiza.");
            match.put("done",desired);
            long rev=row.getLong("revision");
            JSONObject update=new JSONObject().put("data",current).put("revision",rev+1).put("updated_at",Instant.now().toString());
            JSONArray changed=new JSONArray(request("PATCH",rowPath()+"&revision=eq."+rev+"&select=revision",update,token(false),true));
            if(changed.length()==1){store.put("cache",current.toString());store.put("cache_at",String.valueOf(System.currentTimeMillis()));return current;}
        }
        throw new IOException("O plano está a mudar noutro dispositivo. Tenta novamente.");
    }
    JSONObject cached(){try{String s=store.get("cache");return s==null?null:new JSONObject(s);}catch(Exception e){return null;}}
    void logout(){session=null;store.clear();}
}
