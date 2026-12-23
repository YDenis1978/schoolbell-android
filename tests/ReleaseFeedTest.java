package pro.yunin.schoolbell;
import org.json.*;
import java.net.URI;
public final class ReleaseFeedTest {
    static int checks;
    static final String HASH="abcdef0123456789abcdef0123456789abcdef0123456789abcdef0123456789";
    static void ok(boolean b){checks++;if(!b)throw new AssertionError("Check "+checks);}
    static JSONObject asset(String tag,String name,long size,String digest) throws Exception {
        return new JSONObject().put("name",name).put("state","uploaded").put("size",size).put("digest",digest)
            .put("browser_download_url","https://github.com/"+ReleaseFeed.REPO+"/releases/download/"+tag+"/"+name);
    }
    static String name(String tag){return SchoolProfile.assetName(tag.replaceFirst("^v",""));}
    static JSONObject release(String tag,boolean draft,boolean pre,JSONObject... assets)throws Exception{
        JSONArray a=new JSONArray();for(JSONObject x:assets)a.put(x);
        return new JSONObject().put("tag_name",tag).put("draft",draft).put("prerelease",pre).put("assets",a);
    }
    static ReleaseFeed.Offer find(JSONObject... releases)throws Exception{
        JSONArray a=new JSONArray();for(JSONObject r:releases)a.put(r);return ReleaseFeed.find(a.toString(),"1.0.1");
    }
    static void badChecksum(String s)throws Exception{boolean failed=false;try{ReleaseFeed.checksum(s,"a.apk");}catch(Exception e){failed=true;}ok(failed);}
    public static void main(String[] args)throws Exception{
        ok(ReleaseFeed.Version.parse("v1.0.10").compareTo(ReleaseFeed.Version.parse("1.0.9"))>0);
        ok(ReleaseFeed.Version.parse("v1.0.1").compareTo(ReleaseFeed.Version.parse("1.0.1"))==0);
        for(String bad:new String[]{"v1","v1.01.2","v1.0.2-beta","latest","1.0.9999999999","v-1.0.0"})ok(ReleaseFeed.Version.parse(bad)==null);
        String t="v1.0.2";JSONObject a=asset(t,name(t),500,"sha256:"+HASH.toUpperCase(java.util.Locale.ROOT));
        JSONObject sum=asset(t,"SchoolBell_Android_SHA256SUMS.txt",100,"");
        for(String other:new String[]{"10","6","2","168","1"})if(!other.equals(SchoolProfile.ID)){
            String foreign=other.equals("10")?"SchoolBell_Android_v1.0.2.apk":"SchoolBell_"+other+"_v1.0.2.apk";
            ok(find(release(t,false,false,asset(t,foreign,500,"")))==null);
        }
        JSONObject r=release(t,false,false,a,sum);
        ReleaseFeed.Offer o=find(r);
        ok(o!=null);ok(o.version.toString().equals("1.0.2"));ok(o.apk.hash.equals(HASH));ok(o.checksum!=null);
        ok(find(release(t,true,false,a))==null);ok(find(release(t,false,true,a))==null);
        ok(find(release("v1.0.1",false,false,asset("v1.0.1",name("v1.0.1"),500,"")))==null);
        ok(find(release(t,false,false,asset(t,"SchoolBell_Setup.exe",500,"")))==null);
        ok(find(release(t,false,false,asset(t,name(t),0,"")))==null);
        ok(find(release(t,false,false,asset(t,name(t),ReleaseFeed.MAX_APK+1,"")))==null);
        ok(find(release(t,false,false,asset(t,name(t),500,"").put("state","new")))==null);
        ok(find(release(t,false,false,asset(t,name(t),500,"").put("browser_download_url","https://example.com/a.apk")))==null);
        ok(find(release(t,false,false,asset(t,name(t),500,"").put("browser_download_url","https://github.com/YDenis1978/schoollbell/releases/download/"+t+"/"+name(t))))==null);
        ok(find(r,release("v1.0.11",false,false,asset("v1.0.11",name("v1.0.11"),100,"")),release("v2.0.0",false,true,asset("v2.0.0",name("v2.0.0"),100,""))).version.toString().equals("1.0.11"));
        ok(find(release(t,false,false,asset(t,name(t),500,"md5:bad"))).apk.hash.isEmpty());
        ok(find()==null);
        ok(ReleaseFeed.checksum(HASH+"  a.apk\r\n","a.apk").equals(HASH));
        ok(ReleaseFeed.checksum(HASH.toUpperCase(java.util.Locale.ROOT)+" *a.apk\n","a.apk").equals(HASH));
        badChecksum(HASH+"  b.apk");badChecksum(HASH+"  a.apk\n"+"0".repeat(64)+"  a.apk");badChecksum("invalid");
        ok(ReleaseFeed.redirectAllowed(new URI("https://release-assets.githubusercontent.com/releases/x?sig=y")));
        ok(ReleaseFeed.redirectAllowed(new URI("https://objects.githubusercontent.com/x")));
        for(String u:new String[]{"http://github.com/a","https://github.com.evil.example/a","https://github.com:444/a","https://name@github.com/a","file:///tmp/x"})ok(!ReleaseFeed.redirectAllowed(new URI(u)));
        System.out.println("ReleaseFeedTest: "+checks+" checks passed");
    }
}
