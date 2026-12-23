package dev.reelmeter;

import android.accessibilityservice.AccessibilityService;
import android.graphics.PixelFormat;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.WindowManager;
import android.widget.TextView;

final class Badge {
    private final WindowManager windows;
    private final TextView label;
    private final WindowManager.LayoutParams layout;
    private long shown = -1;
    private boolean attached;

    Badge(AccessibilityService service) {
        windows = service.getSystemService(WindowManager.class);
        label = new TextView(service);
        label.setTextColor(0xffcdfa82);
        label.setTypeface(Typeface.DEFAULT_BOLD);
        label.setTextSize(14);
        float dp = service.getResources().getDisplayMetrics().density;
        int inset = Math.round(7*dp);
        label.setPadding(2*inset,inset,2*inset,inset);
        GradientDrawable pill = new GradientDrawable();
        pill.setColor(0xe6123b36);
        pill.setCornerRadius(24*dp);
        label.setBackground(pill);
        layout = new WindowManager.LayoutParams(-2,-2,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE |
            WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE |
            WindowManager.LayoutParams.FLAG_SECURE, PixelFormat.TRANSLUCENT);
        layout.gravity = Gravity.TOP | Gravity.START;
        layout.x = 2*inset;
        layout.y = 10*inset;
    }

    void show(long views) {
        if (views != shown) {
            label.setText(label.getResources().getQuantityString(R.plurals.reels_today,
                    views == 1 ? 1 : 2,views));
            shown = views;
        }
        if (!attached) {
            try {
                windows.addView(label,layout);
                attached = true;
            } catch (WindowManager.BadTokenException | SecurityException ignored) {
                // A revoked service token must not crash the tracker.
            }
        }
    }

    void hide() {
        if (attached) {
            windows.removeViewImmediate(label);
            attached = false;
        }
    }
}
