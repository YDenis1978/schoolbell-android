package pro.yunin.schoolbell;

/** Closing the task suspends the current session, not the user's saved preference. */
final class MonitoringPolicy {
    static boolean canStart(boolean enabled,boolean suspended){return enabled&&!suspended;}
    static boolean canWake(boolean enabled,boolean suspended,boolean running){return running&&canStart(enabled,suspended);}
    static boolean canBoot(boolean enabled,boolean suspended,boolean bootEnabled,boolean bootCompleted){
        return bootCompleted&&bootEnabled&&canStart(enabled,suspended);
    }
}
