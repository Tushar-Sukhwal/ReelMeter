package dev.reelmeter;

import android.accessibilityservice.AccessibilityService;
import android.graphics.PixelFormat;
import android.view.Gravity;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.util.function.IntConsumer;

/** A user-enabled prompt confined to the active viewer. No navigation is automated. */
final class BreakPrompt {
    private final AccessibilityService service;
    private final WindowManager windows;
    private ScrollView view;

    BreakPrompt(AccessibilityService service) {
        this.service=service;
        windows=service.getSystemService(WindowManager.class);
    }

    boolean visible() { return view!=null && view.getParent()!=null; }

    void hide() {
        ScrollView old=view;
        view=null;
        try {
            if (old!=null && old.getParent()!=null) windows.removeViewImmediate(old);
        } catch (IllegalArgumentException ignored) {
            // The window may have already been detached.
        }
    }

    private void button(LinearLayout group,String text,Runnable action) {
        Button b=new Button(service);
        b.setText(text);
        b.setAllCaps(false);
        b.setTextSize(17);
        b.setOnClickListener(v -> { hide(); action.run(); });
        group.addView(b,-1,-2);
    }

    void show(String message,IntConsumer timer) {
        if (visible()) return;
        ScrollView surface=new ScrollView(service);
        surface.setFillViewport(true);
        surface.setBackgroundColor(0xfa103b34);
        LinearLayout column=new LinearLayout(service);
        column.setOrientation(LinearLayout.VERTICAL);
        column.setGravity(Gravity.CENTER);
        int p=Math.round(26*service.getResources().getDisplayMetrics().density);
        column.setPadding(p,p,p,p);
        surface.addView(column);
        TextView title=new TextView(service);
        title.setGravity(Gravity.CENTER);
        title.setTextColor(0xffcdfa82);
        title.setTextSize(26);
        title.setText(message);
        title.setPadding(0,0,0,p);
        column.addView(title,-1,-2);
        if (timer!=null) {
            for (int min : new int[]{5,10,15,30})
                button(column,min+" minutes",() -> timer.accept(min));
        }
        button(column,timer==null ? "Continue" : "Continue without a timer",() -> {});
        WindowManager.LayoutParams params=new WindowManager.LayoutParams(-1,-1,
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE|WindowManager.LayoutParams.FLAG_SECURE,
                PixelFormat.TRANSLUCENT);
        try {
            windows.addView(surface,params);
            view=surface;
        } catch (WindowManager.BadTokenException | WindowManager.InvalidDisplayException | SecurityException ignored) {
            // Revoking the service must never trap the user on the prompt.
        }
    }
}
