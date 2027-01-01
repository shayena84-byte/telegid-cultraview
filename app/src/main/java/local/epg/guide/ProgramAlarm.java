package local.epg.guide;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.PowerManager;
import android.os.SystemClock;
import android.util.Log;
import android.widget.Toast;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Executors;
import java.util.concurrent.ExecutorService;

public final class ProgramAlarm extends BroadcastReceiver {
    private static final String TAG = "LocalGuide";
    private static final String ACTION = "local.epg.guide.TUNE";
    private static final long MAX_LATE_SECONDS = 120L;
    private static final long WORK_BUDGET_MS = 9000L;
    private static final ExecutorService queue = Executors.newSingleThreadExecutor();

    private static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences("programTimers", Context.MODE_PRIVATE);
    }
    private static long now() { return System.currentTimeMillis()/1000L; }
    private static boolean validStart(long start) {
        return start>0 && start<=Long.MAX_VALUE/1000L;
    }
    static synchronized String channel(Context c, long start) {
        Object value=prefs(c).getAll().get(Long.toString(start));
        return value instanceof String ? (String)value : "";
    }
    private static PendingIntent alarm(Context c, long start) {
        Intent i=new Intent(c,ProgramAlarm.class).setAction(ACTION)
            .setData(Uri.parse("telegid://timer/"+start));
        return PendingIntent.getBroadcast(c,0,i,PendingIntent.FLAG_IMMUTABLE);
    }
    private static void arm(Context c,long start) {
        c.getSystemService(AlarmManager.class).setExactAndAllowWhileIdle(
            AlarmManager.RTC_WAKEUP,start*1000L,alarm(c,start));
    }
    private static void cancelAlarm(Context c,long start) {
        c.getSystemService(AlarmManager.class).cancel(alarm(c,start));
    }
    private static void persist(Context c,long start,String id) {
        SharedPreferences.Editor edit=prefs(c).edit();
        String name=Long.toString(start);
        if(id.isEmpty()) edit.remove(name); else edit.putString(name,id);
        if(!edit.commit()) throw new IllegalStateException("Timer storage");
    }
    private static void rollback(Context c,long start,String old) {
        try { persist(c,start,old); }
        catch(RuntimeException e) { Log.e(TAG,"Timer storage rollback",e); return; }
        try {
            if(old.isEmpty()) cancelAlarm(c,start);
            else if(start>now()) arm(c,start);
        } catch(RuntimeException e) { Log.e(TAG,"Timer alarm rollback",e); }
    }
    static synchronized boolean save(Context c,long start,String id) {
        if(!validStart(start) || id==null || (!id.isEmpty() && start<=now())) return false;
        String old;
        try { old=channel(c,start); }
        catch(RuntimeException e) { Log.e(TAG,"Read timer",e); return false; }
        try {
            // Durable state is authoritative for delivered alarms. A crash between
            // writing and arming can be reconciled on the next restore.
            persist(c,start,id);
            if(id.isEmpty()) {
                // No delivered stale alarm can tune without a stored channel.
                try { cancelAlarm(c,start); }
                catch(RuntimeException e) { Log.w(TAG,"Timer removed, OS alarm cancel failed",e); }
            } else {
                if(start<=now()) throw new IllegalStateException("Timer already due");
                arm(c,start);
            }
            Log.i(TAG,"timer saved start="+start+" scheduled="+!id.isEmpty());
            return true;
        } catch(RuntimeException e) {
            Log.e(TAG,"Timer",e);
            rollback(c,start,old);
            return false;
        }
    }
    private static synchronized String take(Context c,long start) {
        String id=channel(c,start);
        long current=now();
        if(id.isEmpty()) return "";
        if(current<start) {
            try { arm(c,start); }
            catch(RuntimeException e) { Log.w(TAG,"Early alarm rearm",e); }
            return "";
        }
        // One-shot: never tune unless consumption was durably recorded.
        persist(c,start,"");
        if(current-start>MAX_LATE_SECONDS) {
            Log.i(TAG,"timer skipped late start="+start);
            return "";
        }
        return id;
    }
    static void restore(Context c) { restore(c,true); }
    static void restoreFuture(Context c) { restore(c,false); }
    private static synchronized void restore(Context c,boolean dropDue) {
        try {
            for(Map.Entry<String,?> entry:prefs(c).getAll().entrySet()) {
                try {
                    long start;
                    try { start=Long.parseLong(entry.getKey()); }
                    catch(NumberFormatException e) { start=0L; }
                    Object value=entry.getValue();
                    long current=now();
                    boolean expired=validStart(start) && start<=current &&
                        (dropDue || current-start>MAX_LATE_SECONDS);
                    if(!validStart(start) || expired || !(value instanceof String)
                        || ((String)value).isEmpty()) {
                        if(!prefs(c).edit().remove(entry.getKey()).commit())
                            Log.w(TAG,"Could not remove invalid or expired timer");
                    } else if(start>current) {
                        // Keep this valid entry for later restore if rearming fails.
                        // A manual opening does not consume a due alarm in its grace window.
                        arm(c,start);
                    }
                } catch(RuntimeException e) { Log.e(TAG,"Restore timer",e); }
            }
        } catch(RuntimeException e) { Log.e(TAG,"Read timers for restore",e); }
    }
    @SuppressWarnings("deprecation")
    private static PowerManager.WakeLock wake(Context c,PowerManager power) {
        PowerManager.WakeLock lock=power.newWakeLock(
            PowerManager.SCREEN_BRIGHT_WAKE_LOCK | PowerManager.ACQUIRE_CAUSES_WAKEUP,
            "Telegid:ProgramStart");
        lock.acquire(15000);
        try {
            c.startActivity(new Intent(c,WakeScreen.class).addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_NO_ANIMATION));
        } catch(RuntimeException e) { Log.w(TAG,"Wake window",e); }
        return lock;
    }
    private static void release(PowerManager.WakeLock lock) {
        if(lock!=null) try { if(lock.isHeld())lock.release(); }
        catch(RuntimeException e) { Log.w(TAG,"Release wake lock",e); }
    }
    private static void requireTime(long deadline,long reserve) {
        if(deadline-SystemClock.elapsedRealtime()<reserve)
            throw new IllegalStateException("Timer execution deadline");
    }
    private static void sleepWithin(long deadline,long ms) throws InterruptedException {
        requireTime(deadline,ms);
        Thread.sleep(ms);
    }
    private static void failure(Context c,Throwable e) {
        Log.e(TAG,"Timer tune",e);
        new android.os.Handler(c.getMainLooper()).post(()->
            Toast.makeText(c,"Не удалось включить канал по таймеру",Toast.LENGTH_LONG).show());
    }
    @Override public void onReceive(Context context,Intent intent) {
        Context c=context.getApplicationContext();
        String action=intent.getAction();
        if(Intent.ACTION_BOOT_COMPLETED.equals(action) || Intent.ACTION_MY_PACKAGE_REPLACED.equals(action)) {
            restore(c);
            return;
        }
        Uri data=intent.getData();
        if(!ACTION.equals(action) || data==null || !"telegid".equals(data.getScheme())
            || !"timer".equals(data.getHost())) return;
        final long start;
        final String id;
        final long deadline=SystemClock.elapsedRealtime()+WORK_BUDGET_MS;
        try {
            start=Long.parseLong(data.getLastPathSegment());
            if(!validStart(start))return;
            id=take(c,start);
        } catch(RuntimeException e) { Log.e(TAG,"Invalid or unreadable timer",e); return; }
        if(id.isEmpty()) return;
        final PendingResult pending=goAsync();
        PowerManager.WakeLock cpu=null;
        try {
            final PowerManager power=c.getSystemService(PowerManager.class);
            if(power==null)throw new IllegalStateException("Power manager unavailable");
            cpu=power.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK,"Telegid:TimerWork");
            cpu.acquire(10000L);
            final PowerManager.WakeLock held=cpu;
            queue.execute(()->{
                PowerManager.WakeLock screen=null;
                try {
                    if(now()<start || now()-start>MAX_LATE_SECONDS)
                        throw new IllegalStateException("Timer no longer due");
                    requireTime(deadline,2300L);
                    boolean asleep=!power.isInteractive();
                    Log.i(TAG,"alarm due="+start+" asleep="+asleep);
                    if(asleep) {
                        screen=wake(c,power);
                        long wakeDeadline=Math.min(deadline,SystemClock.elapsedRealtime()+3000L);
                        while(!power.isInteractive() && SystemClock.elapsedRealtime()<wakeDeadline) {
                            long wait=Math.min(100L,wakeDeadline-SystemClock.elapsedRealtime());
                            if(wait>0)sleepWithin(deadline,wait);
                        }
                        Log.i(TAG,"wake interactive="+power.isInteractive());
                        if(!power.isInteractive())throw new IllegalStateException("TV still asleep");
                        sleepWithin(deadline,450L);
                        Guide.returnToTv(c);
                        sleepWithin(deadline,1600L);
                    }
                    requireTime(deadline,2300L);
                    Class<?> api=Class.forName("android.cultraview.tv.CtvChannel");
                    Object tuner=api.getMethod("getInstance").invoke(null);
                    Object raw=api.getMethod("getProgramList").invoke(tuner);
                    if(!(raw instanceof List<?>))throw new IllegalStateException("Missing channel list");
                    Object chosen=null;
                    for(Object item:(List<?>)raw)if(item!=null && id.equals(Guide.key(item))) {
                        if(chosen!=null)throw new IllegalStateException("Ambiguous channel");
                        chosen=item;
                    }
                    if(chosen==null)throw new IllegalStateException("Missing channel");
                    requireTime(deadline,2000L);
                    Guide.tune(api,tuner,chosen);
                    if(!asleep)Guide.returnToTv(c);
                    sleepWithin(deadline,1000L);
                    String actual=Guide.key(api.getMethod("getCurrentProgram").invoke(tuner));
                    if(!id.equals(actual)) {
                        requireTime(deadline,2300L);
                        Guide.tune(api,tuner,chosen);
                        sleepWithin(deadline,250L);
                        actual=Guide.key(api.getMethod("getCurrentProgram").invoke(tuner));
                    }
                    if(!id.equals(actual))throw new IllegalStateException("Channel not selected after Live TV request");
                    // Actual tuner readback only, not proof of visible picture/audio.
                    Log.i(TAG,"timer confirmed active="+actual+" interactive="+power.isInteractive()+" tunerReadback=true");
                } catch(Exception | LinkageError e) { failure(c,e); }
                finally {
                    release(screen);
                    release(held);
                    pending.finish();
                }
            });
        } catch(RuntimeException e) {
            release(cpu);
            pending.finish();
            failure(c,e);
        }
    }
}
