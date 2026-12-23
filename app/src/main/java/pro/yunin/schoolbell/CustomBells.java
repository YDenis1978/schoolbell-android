package pro.yunin.schoolbell;

import android.content.*;
import android.database.Cursor;
import android.media.MediaExtractor;
import android.media.MediaFormat;
import android.media.MediaPlayer;
import android.net.Uri;
import android.os.*;
import android.provider.OpenableColumns;
import java.io.*;
import java.nio.file.*;
import java.util.concurrent.*;
import java.util.UUID;

/** Copy selected local audio into private, durable storage. Validate before replacing a bell. */
final class CustomBells {
    static final String[] KEYS={"warning","start","end"};
    static final String[] LABELS={"Предварительный звонок","Начало урока","Окончание урока"};
    static final long MAX_BYTES=20L*1024*1024;
    static final int MAX_DURATION_MS=120000;
    interface Done{void done(String error);}
    private static CustomBells instance;
    static synchronized CustomBells get(Context c){if(instance==null)instance=new CustomBells(c.getApplicationContext());return instance;}
    private final Context ctx;
    private final SharedPreferences prefs;
    private final ExecutorService worker=Executors.newSingleThreadExecutor();
    private final Handler ui=new Handler(Looper.getMainLooper());
    volatile boolean busy;
    CustomBells(Context c){ctx=c;prefs=c.getSharedPreferences("schoolbell_custom_bells",Context.MODE_PRIVATE);}
    private static void key(String k){if(!"warning".equals(k)&&!"start".equals(k)&&!"end".equals(k))throw new IllegalArgumentException("Invalid bell key");}
    private File directory(){return new File(ctx.getFilesDir(),"custom-bells");}
    File selected(String k){
        key(k);String id=prefs.getString(k+"_file","");
        if(!id.matches("[0-9a-f]{32}"))return null;
        File f=new File(directory(),id+".audio");return f.isFile()&&f.length()>0&&f.length()<=MAX_BYTES?f:null;
    }
    String description(String k){return selected(k)==null?"Стандартный звук сайта":prefs.getString(k+"_name","Собственный звук");}
    int count(){int n=0;for(String k:KEYS)if(selected(k)!=null)n++;return n;}
    void importSound(String k,Uri uri,Done callback){
        key(k);if(busy){callback.done("Дождитесь окончания загрузки звука.");return;}
        if(uri==null||!"content".equals(uri.getScheme())){callback.done("Не удалось открыть выбранный аудиофайл.");return;}
        busy=true;
        worker.execute(()->{
            String error=null;File temp=null,finalFile=null;
            try{
                File dir=directory();if(!dir.isDirectory()&&!dir.mkdirs())throw new IOException("Не удалось создать папку звуков.");
                String name=fileName(uri);String id=UUID.randomUUID().toString().replace("-","");
                temp=File.createTempFile("loading-",".audio",dir);
                long total=0;
                try(InputStream in=ctx.getContentResolver().openInputStream(uri);FileOutputStream out=new FileOutputStream(temp)){
                    if(in==null)throw new IOException("Не удалось прочитать файл.");
                    byte[] buf=new byte[32768];int n;while((n=in.read(buf))!=-1){total+=n;if(total>MAX_BYTES)throw new IOException("Файл больше 20 МБ.");out.write(buf,0,n);}out.getFD().sync();
                }
                if(total==0)throw new IOException("Файл пуст.");
                validate(temp);
                finalFile=new File(dir,id+".audio");
                Files.move(temp.toPath(),finalFile.toPath(),StandardCopyOption.ATOMIC_MOVE);temp=null;
                // Old file is removed only after the new selection is durably stored.
                File old=selected(k);String oldName=description(k);if(old!=null)old.setLastModified(System.currentTimeMillis());
                if(!prefs.edit().putString(k+"_file",id).putString(k+"_name",name).commit()){
                    // Restore in-memory selection as commit can fail after modifying memory.
                    if(old!=null)prefs.edit().putString(k+"_file",old.getName().replace(".audio","")).putString(k+"_name",oldName).commit();
                    else prefs.edit().remove(k+"_file").remove(k+"_name").commit();
                    throw new IOException("Не удалось сохранить выбор звука.");
                }
                finalFile=null; // committed file
                // Leave the previous file available until a later process start or cleanup.
                // A bell already queued for playback can still reference it.
                pruneOldFiles();
            }catch(Exception e){error=e instanceof IOException&&e.getMessage()!=null?e.getMessage():"Не удалось импортировать аудио. Проверьте формат и доступность файла.";}
            finally{if(temp!=null)temp.delete();if(finalFile!=null)finalFile.delete();}
            final String result=error;ui.post(()->{busy=false;callback.done(result);});
        });
    }
    private void pruneOldFiles(){
        File[] list=directory().listFiles();if(list==null)return;long before=System.currentTimeMillis()-24L*60*60*1000;
        for(File f:list)if(f.lastModified()<before){
            boolean used=false;for(String k:KEYS)if(f.equals(selected(k)))used=true;
            if(!used&&f.isFile())f.delete();
        }
    }
    void reset(String k,Done callback){
        key(k);if(busy){callback.done("Дождитесь окончания загрузки звука.");return;}
        busy=true;worker.execute(()->{
            File old=selected(k);String oldName=description(k);if(old!=null)old.setLastModified(System.currentTimeMillis());
            boolean ok=prefs.edit().remove(k+"_file").remove(k+"_name").commit();
            if(!ok&&old!=null)prefs.edit().putString(k+"_file",old.getName().replace(".audio","")).putString(k+"_name",oldName).commit();
            if(ok)pruneOldFiles();
            ui.post(()->{busy=false;callback.done(ok?null:"Не удалось сохранить выбор звука.");});
        });
    }
    private String fileName(Uri uri){
        String name=null;
        try(Cursor c=ctx.getContentResolver().query(uri,new String[]{OpenableColumns.DISPLAY_NAME},null,null,null)){if(c!=null&&c.moveToFirst())name=c.getString(0);}catch(Exception ignored){}
        if(name==null||name.trim().isEmpty())name="Собственный звук";
        name=name.replaceAll("[\\p{Cntrl}\\p{Cf}]"," ").trim();
        if(name.length()>100)name=name.substring(0,100);
        return name.isEmpty()?"Собственный звук":name;
    }
    private static void validate(File f)throws IOException{
        MediaExtractor extractor=new MediaExtractor();
        try(FileInputStream in=new FileInputStream(f)){
            extractor.setDataSource(in.getFD());
            boolean audio=false,video=false;
            for(int i=0;i<extractor.getTrackCount();i++){
                String mime=extractor.getTrackFormat(i).getString(MediaFormat.KEY_MIME);
                if(mime!=null){audio|=mime.startsWith("audio/");video|=mime.startsWith("video/");}
            }
            if(!audio||video)throw new IOException("Выберите аудиофайл, а не видео.");
        }catch(IOException e){throw new IOException("Файл не является поддерживаемым аудио или повреждён.");}
        finally{extractor.release();}
        MediaPlayer mp=new MediaPlayer();
        try(FileInputStream in=new FileInputStream(f)){
            mp.setDataSource(in.getFD());mp.prepare();int duration=mp.getDuration();
            if(duration<=0)throw new IOException("Не удалось определить длительность звука.");
            if(duration>MAX_DURATION_MS)throw new IOException("Звонок должен быть не длиннее двух минут.");
        }finally{mp.release();}
    }
}
