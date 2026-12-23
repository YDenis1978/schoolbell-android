package pro.yunin.schoolbell;
import android.content.*;
import android.os.SystemClock;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.*;
import javax.net.ssl.HttpsURLConnection;

final class Repository {
    private static Repository instance;
    static synchronized Repository get(Context c){if(instance==null)instance=new Repository(c.getApplicationContext());return instance;}
    final Context ctx;
    final SharedPreferences prefs;
    final ExecutorService io=Executors.newSingleThreadExecutor();
    volatile Schedule schedule;
    volatile long fetched, syncServer, syncElapsed, nextRefresh;
    volatile String error="";
    private boolean loading;
    private Repository(Context c){
        ctx=c;prefs=c.getSharedPreferences("schoolbell",Context.MODE_PRIVATE);
        try{String raw=prefs.getString("cache","");if(!raw.isEmpty()){schedule=new Schedule(raw);fetched=prefs.getLong("fetched",0);error="Локальная копия";}}catch(Exception ex){error="Не удалось прочитать сохранённое расписание";}
    }
    int indicatorStyle(){
        if(prefs.contains("indicator_style"))return IndicatorLayout.style(prefs.getInt("indicator_style",0));
        if(prefs.contains("appearance"))return IndicatorLayout.fromAppearance(prefs.getInt("appearance",0));
        return IndicatorLayout.fromLegacyShape(prefs.getInt("shape",0));
    }
    int theme(){return prefs.getInt("theme",prefs.getBoolean("light",false)?1:0);}
    boolean isLight(){int mode=theme();return mode==1||(mode==2&&(ctx.getResources().getConfiguration().uiMode&android.content.res.Configuration.UI_MODE_NIGHT_MASK)!=android.content.res.Configuration.UI_MODE_NIGHT_YES);}
    int lessonColor(){return ProgressColors.selected(prefs.getInt("lesson_color",0),ProgressColors.BLUE);}
    int breakColor(){return ProgressColors.selected(prefs.getInt("break_color",0),ProgressColors.GREEN);}
    boolean paused(){return AlertPolicy.paused(now(),prefs.getLong("pause_until",0));}
    int alertMode(){return AlertPolicy.mode(prefs.getInt("alert_mode",0));}
    boolean startAlert(){return prefs.getBoolean("main_start",prefs.getBoolean("main",true));}
    boolean endAlert(){return prefs.getBoolean("main_end",prefs.getBoolean("main",true));}
    File playback(Schedule s,String key){File f=CustomBells.get(ctx).selected(key);return f!=null?f:s==null?null:audio(s.sounds.get(key));}
    long now(){long base=syncServer;return base>0?base+SystemClock.elapsedRealtime()-syncElapsed:System.currentTimeMillis();}
    boolean fresh(){long age=System.currentTimeMillis()-fetched;return fetched>0&&age>=0&&age<86400000;}
    synchronized void refresh(boolean force){long t=SystemClock.elapsedRealtime();if(loading||(!force&&t<nextRefresh))return;loading=true;nextRefresh=t+60000;
        io.execute(()->{try{
            byte[] data=download(Schedule.API,2*1024*1024);
            String raw=new String(data,StandardCharsets.UTF_8);Schedule s=new Schedule(raw);
            long receipt=System.currentTimeMillis();syncElapsed=SystemClock.elapsedRealtime();syncServer=s.serverMs;
            schedule=s;fetched=receipt;error="";
            prefs.edit().putString("cache",raw).putLong("fetched",receipt).apply();
            for(Schedule.Sound sound:s.sounds.values())try{ensureSound(sound);}catch(Exception e){android.util.Log.w("SchoolBell","Sound download: "+sound.key,e);}
        }catch(Exception e){error="Нет связи с расписанием";android.util.Log.w("SchoolBell","Refresh failed",e);}
        finally{synchronized(this){loading=false;}}});
    }
    File audio(Schedule.Sound s){if(s==null)return null;File f=new File(ctx.getFilesDir(),"bell-"+s.key+"-"+s.size+".mp3");return f.isFile()&&f.length()==s.size?f:null;}
    private void ensureSound(Schedule.Sound s)throws Exception{if(audio(s)!=null)return;byte[] data=download(s.url,s.size);
        if(data.length!=s.size)throw new IOException("Wrong audio length");File f=new File(ctx.getFilesDir(),"bell-"+s.key+"-"+s.size+".mp3"),tmp=new File(f+".tmp");
        try(FileOutputStream out=new FileOutputStream(tmp)){out.write(data);out.getFD().sync();}
        if(!tmp.renameTo(f))throw new IOException("Cannot save sound");
    }
    static byte[] download(String url,int limit)throws Exception{
        URL u=new URL(url);if(!u.getProtocol().equals("https")||!u.getHost().equalsIgnoreCase(Schedule.HOST))throw new IOException("Unexpected endpoint");
        HttpsURLConnection c=(HttpsURLConnection)u.openConnection();c.setInstanceFollowRedirects(false);c.setConnectTimeout(10000);c.setReadTimeout(12000);
        c.setRequestProperty("User-Agent","SchoolBellAndroid/"+ReleaseFeed.VERSION);c.setUseCaches(false);
        try{if(c.getResponseCode()!=200)throw new IOException("HTTP "+c.getResponseCode());try(InputStream in=c.getInputStream();ByteArrayOutputStream out=new ByteArrayOutputStream()){byte[] b=new byte[8192];int n;while((n=in.read(b))!=-1){if(out.size()+n>limit)throw new IOException("Response too large");out.write(b,0,n);}return out.toByteArray();}}finally{c.disconnect();}
    }
}
