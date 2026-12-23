package pro.yunin.schoolbell;

import org.json.*;
import java.net.URI;
import java.util.Locale;
import java.util.regex.*;

/** The only Android update source. Pure Java so parsing is independently testable. */
final class ReleaseFeed {
    static final String REPO = "YDenis1978/schoolbell-android";
    static final String RELEASES = "https://github.com/" + REPO + "/releases";
    static final String API = "https://api.github.com/repos/" + REPO + "/releases?per_page=100";
    static final String VERSION = "1.2.1";
    static final long VERSION_CODE = 12L;
    static final long MAX_APK = 64L * 1024 * 1024;
    private static final Pattern SEMVER = Pattern.compile("(?:v)?(0|[1-9][0-9]{0,8})\\.(0|[1-9][0-9]{0,8})\\.(0|[1-9][0-9]{0,8})");
    private static final Pattern DIGEST = Pattern.compile("(?i)sha256:([a-f0-9]{64})");
    static final class Version implements Comparable<Version> {
        final int major, minor, patch;
        Version(int a,int b,int c){major=a;minor=b;patch=c;}
        static Version parse(String s) {
            Matcher m=SEMVER.matcher(s==null?"":s);
            if(!m.matches())return null;
            return new Version(Integer.parseInt(m.group(1)),Integer.parseInt(m.group(2)),Integer.parseInt(m.group(3)));
        }
        @Override public int compareTo(Version v){int x=Integer.compare(major,v.major);if(x==0)x=Integer.compare(minor,v.minor);return x==0?Integer.compare(patch,v.patch):x;}
        @Override public String toString(){return major+"."+minor+"."+patch;}
    }
    static final class Asset {
        final String name,url,hash; final long size;
        Asset(String name,String url,String hash,long size){this.name=name;this.url=url;this.hash=hash;this.size=size;}
    }
    static final class Offer {
        final Version version;final String tag,title;final Asset apk,checksum;
        Offer(Version v,String t,String title,Asset a,Asset c){version=v;tag=t;this.title=title;apk=a;checksum=c;}
    }
    static boolean assetUrl(String value,String tag,String name){
        try {
            URI u=new URI(value);
            return "https".equals(u.getScheme())&&"github.com".equalsIgnoreCase(u.getHost())&&u.getUserInfo()==null&&(u.getPort()==-1||u.getPort()==443)&&u.getQuery()==null&&u.getFragment()==null&&("/"+REPO+"/releases/download/"+tag+"/"+name).equals(u.getPath());
        }catch(Exception e){return false;}
    }
    private static Asset asset(JSONObject a,String tag,String name,long max)throws JSONException{
        if(!name.equals(a.optString("name"))||!"uploaded".equals(a.optString("state","uploaded")))return null;
        long size=a.optLong("size",-1);String url=a.optString("browser_download_url","");
        if(size<=0||size>max||!assetUrl(url,tag,name))return null;
        Matcher m=DIGEST.matcher(a.optString("digest",""));String h=m.matches()?m.group(1).toLowerCase(Locale.ROOT):"";
        return new Asset(name,url,h,size);
    }
    static Offer find(String json,String current)throws JSONException{
        Version installed=Version.parse(current);if(installed==null)throw new JSONException("Неизвестный формат установленной версии");
        JSONArray releases=new JSONArray(json);Offer best=null;
        for(int i=0;i<releases.length();i++){
            JSONObject r=releases.getJSONObject(i);
            if(r.optBoolean("draft")||r.optBoolean("prerelease"))continue;
            String tag=r.optString("tag_name","");Version v=Version.parse(tag);
            if(v==null||v.compareTo(installed)<=0||best!=null&&v.compareTo(best.version)<=0)continue;
            JSONArray list=r.optJSONArray("assets");if(list==null)continue;
            String apkName=SchoolProfile.assetName(v);Asset apk=null,sum=null;
            for(int j=0;j<list.length();j++){
                JSONObject a=list.getJSONObject(j);
                Asset f=asset(a,tag,apkName,MAX_APK);if(f!=null)apk=f;
                f=asset(a,tag,"SchoolBell_Android_SHA256SUMS.txt",65536);if(f!=null)sum=f;
            }
            if(apk!=null)best=new Offer(v,tag,r.optString("name","Школьный звонок "+v),apk,sum);
        }
        return best;
    }
    static String checksum(String text,String filename)throws Exception{
        String result=null;
        Pattern p=Pattern.compile("(?i)^([a-f0-9]{64})[ \\t]+\\*?"+Pattern.quote(filename)+"$");
        for(String row:text.split("\\r?\\n")){
            Matcher m=p.matcher(row.trim());
            if(m.matches()){String v=m.group(1).toLowerCase(Locale.ROOT);if(result!=null&&!result.equals(v))throw new Exception("Противоречивые контрольные суммы");result=v;}
        }
        if(result==null)throw new Exception("Контрольная сумма APK отсутствует");
        return result;
    }
    static boolean redirectAllowed(URI u){
        String h=u.getHost();
        return "https".equals(u.getScheme())&&u.getUserInfo()==null&&(u.getPort()==-1||u.getPort()==443)&&h!=null&&(h.equalsIgnoreCase("github.com")||h.equalsIgnoreCase("api.github.com")||h.equalsIgnoreCase("release-assets.githubusercontent.com")||h.equalsIgnoreCase("objects.githubusercontent.com")||h.equalsIgnoreCase("github-releases.githubusercontent.com"));
    }
}
