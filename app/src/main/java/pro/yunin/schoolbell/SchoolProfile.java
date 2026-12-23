package pro.yunin.schoolbell;
final class SchoolProfile {
    static final String ID = "10";
    static final String ZONE = "Asia/Irkutsk";
    static final String HOST = "bell"+ID+".yunin.pro";
    static final String SITE = "https://"+HOST+"/";
    static final String NAME = ID.equals("10")?"МОУ СОШ №10 Усть-Кут":"Школа №"+ID;
    static String assetName(Object version){return (ID.equals("10")?"SchoolBell_Android":"SchoolBell_"+ID)+"_v"+version+".apk";}
}
