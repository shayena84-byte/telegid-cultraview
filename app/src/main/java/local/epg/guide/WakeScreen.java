package local.epg.guide;

import android.app.Activity;
import android.os.Bundle;
import android.view.WindowManager;
import android.widget.TextView;
import android.view.Gravity;

// This window exists only during a scheduled wake, before the tuner is ready.
public final class WakeScreen extends Activity {
    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        if (android.os.Build.VERSION.SDK_INT >= 27) setTurnScreenOn(true);
        else getWindow().addFlags(WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON);
        TextView message=new TextView(this);
        message.setText("Телегид  ·  Включаю канал по таймеру…");
        message.setGravity(Gravity.CENTER);
        message.setTextSize(24);
        message.setTextColor(0xff72e6cc);
        message.setBackgroundColor(0xff071320);
        setContentView(message);
        message.postDelayed(this::finish, 3000);
    }
}
