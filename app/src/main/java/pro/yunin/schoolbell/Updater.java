package pro.yunin.schoolbell;

import android.content.Context;
import android.content.Intent;
import android.content.ClipData;
import android.content.SharedPreferences;
import android.content.pm.*;
import android.net.Uri;
import android.os.*;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.*;
import java.util.*;
import java.util.concurrent.*;
import javax.net.ssl.HttpsURLConnection;

final class Updater {
    interface Checked { void done(ReleaseFeed.Offer offer,String error); }
    interface Ready { void done(String error); }
    private static Updater instance;
    static synchronized Updater get(Context c){if(instance==null)instance=new Updater(c.getApplicationContext());return instance;}
    private final Context ctx;
    private final SharedPreferences prefs;
    private final ExecutorService worker=Executors.newSingleThreadExecutor();
    private final Handler ui=new Handler(Looper.getMainLooper());
    volatile boolean busy;
    volatile String status="Проверка обновлений доступна";
    private Updater(Context c){ctx=c;prefs=c.getSharedPreferences("schoolbell_updates",Context.MODE_PRIVATE);
        long code=prefs.getLong("code",0);
        if(code>0&&code<=ReleaseFeed.VERSION_CODE){installedFile(ctx).delete();prefs.edit().remove("hash").remove("version").remove("code").remove("size").apply();status="Программа обновлена до версии "+ReleaseFeed.VERSION;}
        else if(pending())status="Версия "+prefs.getString("version","")+" загружена и проверена";
    }
    static File installedFile(Context c){return new File(new File(c.getFilesDir(),"updates"),"verified.apk");}
    boolean pending(){return installedFile(ctx).isFile()&&prefs.getString("hash","").matches("[a-f0-9]{64}")&&prefs.getLong("code",0)>ReleaseFeed.VERSION_CODE;}
    boolean autoDue(){return System.currentTimeMillis()-prefs.getLong("check_attempt",0)>=24L*60*60*1000;}
    void check(Checked callback){
        if(busy){callback.done(null,"Проверка или загрузка уже выполняется");return;}
        busy=true;status="Проверка GitHub…";prefs.edit().putLong("check_attempt",System.currentTimeMillis()).apply();
        worker.execute(()->{
            ReleaseFeed.Offer offer=null;String error=null;
            try {
                byte[] raw=read(ReleaseFeed.API,4*1024*1024,false);
                offer=ReleaseFeed.find(new String(raw,StandardCharsets.UTF_8),installedVersion());
                status=offer==null?"Новых Android-релизов нет":"Доступна версия "+offer.version;
            }catch(Exception e){error=message(e);status=error;}
            final ReleaseFeed.Offer value=offer;final String msg=error;
            ui.post(()->{busy=false;callback.done(value,msg);});
        });
    }
    private String installedVersion()throws Exception{return ctx.getPackageManager().getPackageInfo(ctx.getPackageName(),0).versionName;}
    void download(ReleaseFeed.Offer offer,Ready callback){
        if(busy){callback.done("Проверка или загрузка уже выполняется");return;}
        busy=true;status="Загрузка APK…";
        worker.execute(()->{
            String error=null;File temp=null;
            try{
                String expected=offer.apk.hash;
                if(expected.isEmpty()){
                    if(offer.checksum==null)throw new IOException("GitHub не предоставил SHA-256. Прикрепите файл SchoolBell_Android_SHA256SUMS.txt к релизу.");
                    byte[] data=read(offer.checksum.url,65536,true);
                    if(data.length!=offer.checksum.size)throw new IOException("Неверный размер файла контрольной суммы");
                    if(!offer.checksum.hash.isEmpty()&&!offer.checksum.hash.equals(hex(MessageDigest.getInstance("SHA-256").digest(data))))throw new IOException("Контрольная сумма файла проверок не совпадает");
                    expected=ReleaseFeed.checksum(new String(data,StandardCharsets.UTF_8),offer.apk.name);
                }
                File dest=installedFile(ctx);File dir=dest.getParentFile();
                if(!dir.isDirectory()&&!dir.mkdirs())throw new IOException("Нет папки для обновления");
                temp=File.createTempFile("download-", ".apk",dir);
                String actual=downloadApk(offer.apk,temp);
                if(!expected.equals(actual))throw new IOException("SHA-256 APK не совпадает");
                long code=checkPackage(temp,offer.version.toString());
                Files.move(temp.toPath(),dest.toPath(),StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);temp=null;
                if(!prefs.edit().putString("hash",actual).putString("version",offer.version.toString()).putLong("code",code).putLong("size",offer.apk.size).commit()){
                    dest.delete();throw new IOException("Не удалось сохранить данные проверки APK");
                }
                status="Версия "+offer.version+" загружена и проверена";
            }catch(Exception e){error=message(e);status=error;}
            finally{if(temp!=null)temp.delete();}
            final String msg=error;ui.post(()->{busy=false;callback.done(msg);});
        });
    }
    void verifyPending(Ready callback){
        if(busy){callback.done("Дождитесь окончания загрузки");return;}
        busy=true;
        worker.execute(()->{String error=null;
            try{
                File f=installedFile(ctx);String hash=prefs.getString("hash","");
                if(!pending()||f.length()!=prefs.getLong("size",-1)||!hash.equals(fileHash(f)))throw new IOException("Нет проверенного APK. Скачайте обновление заново.");
                if(checkPackage(f,prefs.getString("version",""))!=prefs.getLong("code",0))throw new IOException("Версия APK изменилась");
            }catch(Exception e){error=message(e);status=error;}
            final String msg=error;ui.post(()->{busy=false;callback.done(msg);});
        });
    }
    Intent installIntent(){
        Uri uri=Uri.parse("content://"+ctx.getPackageName()+".updates/verified.apk");
        Intent i=new Intent(Intent.ACTION_VIEW);
        i.setDataAndType(uri,"application/vnd.android.package-archive");
        i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        i.setClipData(ClipData.newRawUri("SchoolBell update",uri));
        return i;
    }
    private long checkPackage(File file,String expectedVersion)throws Exception{
        PackageManager pm=ctx.getPackageManager();
        int flags=Build.VERSION.SDK_INT>=28?PackageManager.GET_SIGNING_CERTIFICATES:PackageManager.GET_SIGNATURES;
        PackageInfo running=pm.getPackageInfo(ctx.getPackageName(),flags);
        PackageInfo incoming=pm.getPackageArchiveInfo(file.getAbsolutePath(),flags);
        if(incoming==null||!ctx.getPackageName().equals(incoming.packageName))throw new IOException("APK принадлежит другому приложению или повреждён");
        long old=versionCode(running),next=versionCode(incoming);
        ReleaseFeed.Version a=ReleaseFeed.Version.parse(running.versionName),b=ReleaseFeed.Version.parse(incoming.versionName);
        if(next<=old||a==null||b==null||b.compareTo(a)<=0||!b.toString().equals(expectedVersion))throw new IOException("Версия APK не соответствует новому релизу");
        Set<String> own=signers(running),other=signers(incoming);
        if(own.isEmpty()||!own.equals(other))throw new IOException("Цифровая подпись APK отличается. Обновление запрещено.");
        return next;
    }
    private static long versionCode(PackageInfo p){return Build.VERSION.SDK_INT>=28?p.getLongVersionCode():p.versionCode;}
    private static Set<String> signers(PackageInfo p)throws Exception{
        android.content.pm.Signature[] raw=Build.VERSION.SDK_INT>=28?(p.signingInfo==null?null:p.signingInfo.getApkContentsSigners()):p.signatures;
        Set<String> values=new HashSet<>();if(raw!=null)for(android.content.pm.Signature sig:raw)values.add(hex(MessageDigest.getInstance("SHA-256").digest(sig.toByteArray())));return values;
    }
    private static String hex(byte[] b){StringBuilder s=new StringBuilder();for(byte x:b)s.append(String.format(Locale.ROOT,"%02x",x&255));return s.toString();}
    private static String fileHash(File f)throws Exception{MessageDigest md=MessageDigest.getInstance("SHA-256");try(InputStream in=new FileInputStream(f)){byte[] b=new byte[32768];int n;while((n=in.read(b))!=-1)md.update(b,0,n);}return hex(md.digest());}
    private static String downloadApk(ReleaseFeed.Asset asset,File dest)throws Exception{
        HttpsURLConnection c=open(asset.url,true);MessageDigest md=MessageDigest.getInstance("SHA-256");long total=0;
        try(InputStream in=c.getInputStream();FileOutputStream out=new FileOutputStream(dest)){
            byte[] buf=new byte[32768];int n;while((n=in.read(buf))!=-1){total+=n;if(total>asset.size||total>ReleaseFeed.MAX_APK)throw new IOException("APK превышает заявленный размер");out.write(buf,0,n);md.update(buf,0,n);}
            out.getFD().sync();
        }finally{c.disconnect();}
        if(total!=asset.size)throw new IOException("APK загружен не полностью");return hex(md.digest());
    }
    private static byte[] read(String url,int limit,boolean asset)throws Exception{
        HttpsURLConnection c=open(url,asset);
        try(InputStream in=c.getInputStream();ByteArrayOutputStream out=new ByteArrayOutputStream()){
            byte[] b=new byte[8192];int n;while((n=in.read(b))!=-1){if(out.size()+n>limit)throw new IOException("Ответ GitHub слишком большой");out.write(b,0,n);}return out.toByteArray();
        }finally{c.disconnect();}
    }
    private static HttpsURLConnection open(String url,boolean asset)throws Exception{
        URI u=new URI(url);
        for(int i=0;i<=5;i++){
            if(!ReleaseFeed.redirectAllowed(u)||!asset&&!"api.github.com".equalsIgnoreCase(u.getHost()))throw new IOException("Небезопасное перенаправление GitHub");
            HttpsURLConnection c=(HttpsURLConnection)u.toURL().openConnection();c.setInstanceFollowRedirects(false);c.setConnectTimeout(12000);c.setReadTimeout(20000);c.setUseCaches(false);
            c.setRequestProperty("User-Agent","SchoolBellAndroid/"+ReleaseFeed.VERSION);
            if(!asset){c.setRequestProperty("Accept","application/vnd.github+json");c.setRequestProperty("X-GitHub-Api-Version","2022-11-28");}
            int code;
            try{code=c.getResponseCode();}catch(Exception e){c.disconnect();throw e;}
            if(code==200)return c;
            String location=c.getHeaderField("Location");c.disconnect();
            if(asset&&(code==301||code==302||code==303||code==307||code==308)&&location!=null){u=u.resolve(location);continue;}
            if(code==404)throw new IOException("Репозиторий не найден или недоступен. Проверьте публичность GitHub.");
            if(code==403||code==429)throw new IOException("GitHub временно ограничил запросы. Повторите позже.");
            throw new IOException("GitHub: HTTP "+code);
        }
        throw new IOException("Слишком много перенаправлений");
    }
    private static String message(Exception e){String m=e.getMessage();return m==null||m.isEmpty()?"Не удалось проверить обновление":m;}
}
