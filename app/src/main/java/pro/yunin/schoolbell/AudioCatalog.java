package pro.yunin.schoolbell;
import android.content.*;
import android.database.Cursor;
import android.net.Uri;
import android.provider.MediaStore;
import android.os.Build;
import java.util.*;

/** Read only Android's indexed audio library, when the user explicitly opens the picker. */
final class AudioCatalog {
    static final int LIMIT=5000;
    static final class Entry {
        final Uri uri;final String name;final long duration,size;
        Entry(Uri u,String n,long d,long z){uri=u;name=n;duration=d;size=z;}
        @Override public String toString(){return name+(duration>0?"\n"+String.format(Locale.ROOT,"%d:%02d",duration/60000,(duration/1000)%60):"");}
    }
    static List<Entry> read(Context c)throws Exception{
        Uri collection=Build.VERSION.SDK_INT>=29?MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL):MediaStore.Audio.Media.EXTERNAL_CONTENT_URI;
        String[] fields={MediaStore.Audio.Media._ID,MediaStore.Audio.Media.DISPLAY_NAME,MediaStore.Audio.Media.DURATION,MediaStore.Audio.Media.SIZE};
        ArrayList<Entry> result=new ArrayList<>();
        String selection=Build.VERSION.SDK_INT>=29?MediaStore.MediaColumns.IS_PENDING+"=0":null;
        try(Cursor cur=c.getContentResolver().query(collection,fields,selection,null,MediaStore.Audio.Media.DISPLAY_NAME+" COLLATE NOCASE ASC")){
            if(cur==null)throw new IllegalStateException("Нет доступа к аудиофайлам.");
            while(cur.moveToNext()&&result.size()<LIMIT){
                long id=cur.getLong(0);String name=cur.getString(1);long duration=cur.getLong(2),size=cur.getLong(3);
                if(name==null||name.trim().isEmpty())name="Аудиофайл";
                name=name.replaceAll("[\\p{Cntrl}\\p{Cf}]"," ").trim();
                if(name.length()>160)name=name.substring(0,160);
                if(size>CustomBells.MAX_BYTES||duration>CustomBells.MAX_DURATION_MS)continue;
                result.add(new Entry(ContentUris.withAppendedId(collection,id),name,duration,size));
            }
        }
        return result;
    }
}
