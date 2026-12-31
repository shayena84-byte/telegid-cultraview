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
    private static final ExecutorService queue = Executors.newSingleThreadExecutor();

    private static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences("programTimers", Context.MODE_PRIVATE);
    }
    static String channel(Context c, long start) {
        return prefs(c).getString(Long.toString(start), "");
    }
    private static PendingIntent alarm(Context c, long start) {
        Intent i = new Intent(c, ProgramAlarm.class).setAction(ACTION)
            .setData(Uri.parse("telegid://timer/" + start));
        return PendingIntent.getBroadcast(c, 0, i, PendingIntent.FLAG_IMMUTABLE);
    }
    private static void arm(Context c, long start) {
        c.getSystemService(AlarmManager.class).setExactAndAllowWhileIdle(
            AlarmManager.RTC_WAKEUP, start * 1000L, alarm(c,start));
    }
    static synchronized boolean save(Context c,long start,String id) {
        if (start <= System.currentTimeMillis()/1000L) return false;
        String name=Long.toString(start);
        String old=channel(c,start);
        try {
            if (id.isEmpty()) c.getSystemService(AlarmManager.class).cancel(alarm(c,start));
            else arm(c,start);
            if (!prefs(c).edit().putString(name,id).commit()) throw new IllegalStateException("Timer storage");
            if (id.isEmpty()) prefs(c).edit().remove(name).apply();
            Log.i(TAG, "timer start="+start+" channel="+id);
            return true;
        } catch (RuntimeException e) {
            Log.e(TAG,"Timer",e);
            prefs(c).edit().putString(name,old).apply();
            if (old.isEmpty()) c.getSystemService(AlarmManager.class).cancel(alarm(c,start));
            else arm(c,start);
            return false;
        }
    }
    private static synchronized String take(Context c,long start) {
        String id=channel(c,start);
        prefs(c).edit().remove(Long.toString(start)).apply();
        return id;
    }
    private static void restore(Context c) {
        long now=System.currentTimeMillis()/1000L;
        for (Map.Entry<String,?> entry:prefs(c).getAll().entrySet()) {
            long start=Long.parseLong(entry.getKey());
            if (start>now && !"".equals(entry.getValue())) arm(c,start);
            else prefs(c).edit().remove(entry.getKey()).apply();
        }
    }
    // Android 11 on this TV wakes the CPU for RTC_WAKEUP but leaves the panel off.
    @SuppressWarnings("deprecation")
    private static PowerManager.WakeLock wake(Context c,PowerManager power) {
        PowerManager.WakeLock lock=power.newWakeLock(
            PowerManager.SCREEN_BRIGHT_WAKE_LOCK | PowerManager.ACQUIRE_CAUSES_WAKEUP,
            "Telegid:ProgramStart");
        lock.acquire(15000);
        try {
            c.startActivity(new Intent(c,WakeScreen.class).addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_NO_ANIMATION));
        } catch(RuntimeException e) {
            Log.w(TAG,"Wake window",e);
        }
        return lock;
    }
    @Override public void onReceive(Context context,Intent intent) {
        Context c=context.getApplicationContext();
        if (Intent.ACTION_BOOT_COMPLETED.equals(intent.getAction())) {
            restore(c);
            return;
        }
        if (!ACTION.equals(intent.getAction()) || intent.getData()==null) return;
        long start=Long.parseLong(intent.getData().getLastPathSegment());
        String id=take(c,start);
        if (id.isEmpty() || System.currentTimeMillis()/1000L-start>120) return;
        PowerManager power=c.getSystemService(PowerManager.class);
        boolean asleep=!power.isInteractive();
        Log.i(TAG,"alarm due="+start+" channel="+id+" asleep="+asleep);
        PowerManager.WakeLock screen=asleep?wake(c,power):null;
        PendingResult pending=goAsync();
        queue.execute(()->{
            try {
                if(asleep) {
                    long deadline=SystemClock.elapsedRealtime()+3000;
                    while(!power.isInteractive() && SystemClock.elapsedRealtime()<deadline)Thread.sleep(100);
                    Log.i(TAG,"wake interactive="+power.isInteractive());
                    if(!power.isInteractive())throw new IllegalStateException("TV still asleep");
                    Thread.sleep(450);
                    Guide.returnToTv(c);
                    Thread.sleep(1600);
                }
                Class<?> api=Class.forName("android.cultraview.tv.CtvChannel");
                Object tuner=api.getMethod("getInstance").invoke(null);
                List<?> list=(List<?>)api.getMethod("getProgramList").invoke(tuner);
                Object chosen=null;
                for(Object item:list)if(item!=null && id.equals(Guide.key(item))){chosen=item;break;}
                if(chosen==null)throw new IllegalStateException("Missing channel "+id);
                Guide.tune(api,tuner,chosen);
                if(asleep) {
                    Thread.sleep(1000);
                    Object actual=api.getMethod("getCurrentProgram").invoke(tuner);
                    if(!id.equals(Guide.key(actual)))Guide.tune(api,tuner,chosen);
                } else Guide.returnToTv(c);
                Log.i(TAG,"timer confirmed active="+id+" interactive="+power.isInteractive());
            } catch(Exception | LinkageError e) {
                Log.e(TAG,"Timer tune",e);
                new android.os.Handler(c.getMainLooper()).post(()->
                    Toast.makeText(c,"Не удалось включить канал по таймеру",Toast.LENGTH_LONG).show());
            } finally {
                if(screen!=null && screen.isHeld())screen.release();
                pending.finish();
            }
        });
    }
}
