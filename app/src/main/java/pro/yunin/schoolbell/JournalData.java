package pro.yunin.schoolbell;
import org.json.*;
/** Small serializable journal model, independent of Android storage. */
final class JournalData {
    static final int LIMIT=150;
    static JSONArray parse(String raw){try{return new JSONArray(raw);}catch(Exception e){return new JSONArray();}}
    static String title(JSONArray a,String id){
        for(int i=0;i<a.length();i++){JSONObject row=a.optJSONObject(i);if(row!=null&&id.equals(row.optString("id")))return row.optString("title");}
        return null;
    }
    static JSONArray put(JSONArray a,String id,String title,String result)throws JSONException{
        JSONArray out=new JSONArray();
        out.put(new JSONObject().put("id",id).put("title",title).put("result",result));
        for(int i=0;i<a.length()&&out.length()<LIMIT;i++){JSONObject row=a.optJSONObject(i);if(row!=null&&!id.equals(row.optString("id")))out.put(row);}
        return out;
    }
    static String display(JSONArray a){
        StringBuilder b=new StringBuilder();for(int i=0;i<a.length();i++){JSONObject row=a.optJSONObject(i);if(row!=null){if(b.length()>0)b.append("\n\n");b.append(row.optString("title")).append("\n").append(row.optString("result"));}}
        return b.length()==0?"Пока нет записей. Журнал пополняется при работе фоновой службы.":b.toString();
    }
}
