package pro.yunin.schoolbell;
public final class HomeDetailsTest{
    static int checks;
    static void ok(boolean b){checks++;if(!b)throw new AssertionError("Check "+checks);}
    public static void main(String[] args){
        HomeDetails a=new HomeDetails(new Schedule.Slot(5,16*60+30,16*60+40,"break"));
        ok(a.duration.equals("10 мин"));ok(a.start.equals("16:30"));ok(a.end.equals("16:40"));
        a=new HomeDetails(new Schedule.Slot(1,8*60,8*60+40,"lesson"));
        ok(a.duration.equals("40 мин"));ok(a.start.equals("08:00"));ok(a.end.equals("08:40"));
        a=new HomeDetails(new Schedule.Slot(0,7*60+45,8*60,"zero"));
        ok(a.duration.equals("15 мин"));ok(a.start.equals("07:45"));ok(a.end.equals("08:00"));
        a=new HomeDetails(null);ok(a.duration.equals("—"));ok(a.start.equals("—"));ok(a.end.equals("—"));
        System.out.println("HomeDetailsTest: "+checks+" checks passed");
    }
}
