package local.epg.guide;

import android.accessibilityservice.AccessibilityService;
import android.content.Intent;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.accessibility.AccessibilityEvent;

public final class GuideShortcut extends AccessibilityService {
    private final Handler handler = new Handler(Looper.getMainLooper());
    private boolean waiting;
    private final Runnable launch = () -> {
        if (!waiting) return;
        waiting = false;
        Intent intent = new Intent(this, Guide.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_NO_ANIMATION);
        startActivity(intent);
        Log.i("LocalGuide", "GUIDE redirected");
    };

    @Override public void onAccessibilityEvent(AccessibilityEvent event) {
        if (event.getEventType() != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return;
        String name = String.valueOf(event.getClassName());
        if (waiting && "com.cultraview.livetv.MainActivity".equals(name)) {
            handler.removeCallbacks(launch);
            handler.postDelayed(launch, 60);
            return;
        }
        if (waiting || !"com.cultraview.setting.EpgActivity".equals(name)) return;
        waiting = true;
        if (!performGlobalAction(GLOBAL_ACTION_BACK)) {
            waiting = false;
            return;
        }
        handler.postDelayed(launch, 450);
    }

    @Override public void onInterrupt() {
        waiting = false;
        handler.removeCallbacks(launch);
    }

    @Override public void onDestroy() {
        onInterrupt();
        super.onDestroy();
    }
}
