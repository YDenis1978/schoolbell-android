package pro.yunin.schoolbell;
public final class MonitoringPolicyTest {
    static int checks;
    static void ok(boolean b){checks++;if(!b)throw new AssertionError("Check "+checks);}
    public static void main(String[] args){
        for(int i=0;i<16;i++){
            boolean enabled=(i&1)!=0,suspended=(i&2)!=0,running=(i&4)!=0,boot=(i&8)!=0;
            ok(MonitoringPolicy.canStart(enabled,suspended)==(enabled&&!suspended));
            ok(MonitoringPolicy.canWake(enabled,suspended,running)==(enabled&&!suspended&&running));
            ok(MonitoringPolicy.canBoot(enabled,suspended,boot,true)==(enabled&&!suspended&&boot));
            ok(!MonitoringPolicy.canBoot(enabled,suspended,boot,false));
        }
        ok(!MonitoringPolicy.canWake(true,false,false)); // killed process: no revival
        ok(!MonitoringPolicy.canStart(true,true)); // removed task, user preference preserved
        ok(MonitoringPolicy.canStart(true,false)); // user opens screen again
        System.out.println("MonitoringPolicyTest: "+checks+" checks passed");
    }
}
