package pro.yunin.schoolbell;
import android.content.Context;
import android.media.*;
import android.os.PowerManager;
import java.io.*;
import java.util.ArrayDeque;

final class BellAudio {
    private static BellAudio instance;
    static synchronized BellAudio get(Context c){if(instance==null)instance=new BellAudio(c.getApplicationContext());return instance;}
    private final Context context;
    private static final class Entry{final File file;final String id;Entry(File f,String id){file=f;this.id=id;}}
    private final ArrayDeque<Entry> pending=new ArrayDeque<>();
    private MediaPlayer current,preview;
    private Entry active;
    BellAudio(Context c){context=c;}
    private void result(Entry e,String text){if(e!=null)BellJournal.get(context).update(e.id,text);}
    void enqueue(File f,String id){
        if(f==null){BellJournal.get(context).update(id,"Пропущен: звуковой файл недоступен");return;}
        stopPreview();if(pending.size()>=8){BellJournal.get(context).update(id,"Пропущен: очередь заполнена");return;}
        Entry e=new Entry(f,id);pending.add(e);result(e,"В очереди");if(current==null)next();
    }
    void stop(){result(active,"Остановлен");for(Entry e:pending)result(e,"Отменён");pending.clear();release();active=null;stopPreview();}
    void stopPreview(){if(preview!=null){try{preview.release();}catch(Exception ignored){}preview=null;}}
    boolean preview(File f){if(f==null||current!=null||!pending.isEmpty())return false;stopPreview();
        try{MediaPlayer player=new MediaPlayer();preview=player;configure(player,f);
            player.setOnPreparedListener(p->{if(preview==p)try{p.start();}catch(RuntimeException e){stopPreview();}});
            player.setOnCompletionListener(p->{if(preview==p)stopPreview();});
            player.setOnErrorListener((p,a,b)->{if(preview==p)stopPreview();return true;});
            player.prepareAsync();return true;
        }catch(Exception e){stopPreview();return false;}
    }
    private void release(){if(current!=null){try{current.release();}catch(Exception ignored){}current=null;}}
    private void configure(MediaPlayer player,File f)throws IOException{
        player.setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build());player.setWakeMode(context,PowerManager.PARTIAL_WAKE_LOCK);
        float v=Repository.get(context).prefs.getInt("volume",70)/100f;player.setVolume(v,v);
        try(FileInputStream in=new FileInputStream(f)){player.setDataSource(in.getFD());}
    }
    private void finished(String status){result(active,status);next();}
    private void next(){release();active=pending.poll();if(active==null)return;
        Repository r=Repository.get(context);
        if(!r.prefs.getBoolean("sound",false)||r.paused()||r.alertMode()!=AlertPolicy.SOUND){finished("Отменён: оповещения изменены");return;}
        try{MediaPlayer player=new MediaPlayer();current=player;configure(player,active.file);
            player.setOnPreparedListener(p->{if(current==p)try{p.start();result(active,"Воспроизведение начато");}catch(RuntimeException e){finished("Ошибка запуска звука");}});
            player.setOnCompletionListener(p->{if(current==p)finished("Воспроизведение завершено");});
            player.setOnErrorListener((p,a,b)->{if(current==p)finished("Ошибка воспроизведения");return true;});player.prepareAsync();
        }catch(Exception e){finished("Ошибка открытия аудио");}
    }
}
