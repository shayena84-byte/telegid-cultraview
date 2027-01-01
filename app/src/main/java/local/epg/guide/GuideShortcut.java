package local.epg.guide;

import android.accessibilityservice.AccessibilityService;
import android.content.Intent;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.accessibility.AccessibilityEvent;

public final class GuideShortcut extends AccessibilityService {
    private static final String SETTINGS_PACKAGE = "com.cultraview.setting";
    private static final String STOCK_EPG = "com.cultraview.setting.EpgActivity";
    private static final String LIVE_PACKAGE = "com.cultraview.livetv";
    private static final String LIVE_ACTIVITY = "com.cultraview.livetv.MainActivity";
    private final Handler handler = new Handler(Looper.getMainLooper());
    private boolean waiting, liveConfirmed;
    private final Runnable launch = () -> {
        if (!waiting || !liveConfirmed) return;
        waiting = false;
        liveConfirmed = false;
        Intent intent = new Intent(this, Guide.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_NO_ANIMATION);
        try {
            startActivity(intent);
            Log.i("LocalGuide", "GUIDE redirected");
        } catch (RuntimeException e) {
            Log.w("LocalGuide", "GUIDE launch not allowed", e);
        }
    };
    private final Runnable timeout = () -> {
        waiting = false;
        liveConfirmed = false;
        handler.removeCallbacks(launch);
    };
    private void clearPending() {
        waiting = false;
        liveConfirmed = false;
        handler.removeCallbacks(launch);
        handler.removeCallbacks(timeout);
    }

    @Override public void onAccessibilityEvent(AccessibilityEvent event) {
        if (event == null || event.getEventType() != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return;
        String pkg = String.valueOf(event.getPackageName());
        String name = String.valueOf(event.getClassName());
        boolean stock = SETTINGS_PACKAGE.equals(pkg) && STOCK_EPG.equals(name);
        boolean live = LIVE_PACKAGE.equals(pkg) && LIVE_ACTIVITY.equals(name);
        if (waiting) {
            if (live) {
                liveConfirmed = true;
                handler.removeCallbacks(timeout);
                handler.removeCallbacks(launch);
                handler.postDelayed(launch, 60);
            } else if (!stock || liveConfirmed) {
                clearPending();
            }
            return;
        }
        if (!stock) return;
        waiting = true;
        if (!performGlobalAction(GLOBAL_ACTION_BACK)) {
            clearPending();
            return;
        }
        // A successful BACK request is not evidence that Live TV became active.
        handler.postDelayed(timeout, 1200);
    }

    @Override public void onInterrupt() {
        clearPending();
    }

    @Override public void onDestroy() {
        onInterrupt();
        super.onDestroy();
    }
}
