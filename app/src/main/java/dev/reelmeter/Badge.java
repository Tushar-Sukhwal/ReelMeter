package dev.reelmeter;

import android.accessibilityservice.AccessibilityService;
import android.content.SharedPreferences;
import android.graphics.PixelFormat;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.TextView;

final class Badge {
    static final String LOCK = "badgeLock", SNAP = "snap", ONLY = "reelsOnly",
            SIZE = "badgeSize", COLOR = "badgeColor", MODE = "badgeMode", ALPHA = "opacity";
    private static final int[] COLORS = {0xff123b36,0xff293863,0xff51284c,0xff151515};
    private static final int[] SIZES = {14,12,17,20};
    private final SharedPreferences prefs;
    private final WindowManager windows;
    private final TextView label;
    private final WindowManager.LayoutParams layout;
    private final float dp;
    private boolean attached, dragging;
    private float downX, downY;
    private int startX, startY;
    private int style, flags, width, height, lastPercent;

    // Drag coordinates are physical pixels from the left. Ordinary taps and long
    // presses stay with TextView, including its built-in performClick handler.
    @android.annotation.SuppressLint({"RtlHardcoded","ClickableViewAccessibility"})
    Badge(AccessibilityService service, SharedPreferences prefs) {
        this.prefs = prefs;
        windows = service.getSystemService(WindowManager.class);
        label = new TextView(service);
        label.setTypeface(Typeface.DEFAULT_BOLD);
        dp = service.getResources().getDisplayMetrics().density;
        int inset = Math.round(7*dp);
        label.setPadding(2*inset,inset,2*inset,inset);
        label.setMaxLines(1);
        label.setOnLongClickListener(v -> {
            dragging = true;
            v.setScaleX(1.04f);
            v.setScaleY(1.04f);
            return true;
        });
        label.setOnTouchListener(this::touch);
        label.setOnClickListener(v -> android.widget.Toast.makeText(service,
                "Hold and drag to move · Lock in Reel Meter settings",android.widget.Toast.LENGTH_SHORT).show());
        layout = new WindowManager.LayoutParams(-2,-2,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,0,PixelFormat.TRANSLUCENT);
        layout.gravity = Gravity.TOP | Gravity.LEFT;
    }

    private boolean touch(View v, MotionEvent event) {
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                downX = event.getRawX();
                downY = event.getRawY();
                startX = layout.x;
                startY = layout.y;
                return false; // Let TextView dispatch its standard long press.
            case MotionEvent.ACTION_MOVE:
                if (!dragging) return false;
                layout.x = clamp(startX + Math.round(event.getRawX()-downX),width);
                layout.y = clamp(startY + Math.round(event.getRawY()-downY),height);
                move();
                return true;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                if (dragging && event.getActionMasked()==MotionEvent.ACTION_UP) {
                    if (prefs.getBoolean(SNAP,true)) layout.x = layout.x < width/2 ? 0 : width;
                    prefs.edit().putFloat("badgeX",layout.x/(float)width)
                            .putFloat("badgeY",layout.y/(float)height).apply();
                }
                if (dragging) {
                    endDrag();
                    position();
                    move();
                }
                return false;
            default: return false;
        }
    }

    private void move() {
        if (!attached) return;
        try {
            windows.updateViewLayout(label,layout);
        } catch (IllegalArgumentException | WindowManager.BadTokenException |
                 WindowManager.InvalidDisplayException | SecurityException e) {
            hide();
        }
    }

    static int clamp(int value, int limit) { return Math.max(0,Math.min(limit,value)); }

    private void endDrag() {
        dragging = false;
        label.setScaleX(1f);
        label.setScaleY(1f);
    }

    private void position() {
        android.util.DisplayMetrics display = label.getResources().getDisplayMetrics();
        int margin = Math.round(8*dp);
        layout.horizontalMargin = (float)margin/display.widthPixels;
        layout.verticalMargin = (float)margin/display.heightPixels;
        label.measure(View.MeasureSpec.makeMeasureSpec(display.widthPixels-2*margin,View.MeasureSpec.AT_MOST),
                View.MeasureSpec.makeMeasureSpec(0,View.MeasureSpec.UNSPECIFIED));
        width = Math.max(1,display.widthPixels-label.getMeasuredWidth()-2*margin);
        height = Math.max(1,display.heightPixels-label.getMeasuredHeight()-2*margin);
        layout.x = clamp(Math.round(width*prefs.getFloat("badgeX",0f)),width);
        layout.y = clamp(Math.round(height*prefs.getFloat("badgeY",.1f)),height);
    }

    static String text(int mode, Goals goals, long views, long ms, long sessionViews, long sessionMs) {
        switch (mode) {
            case 1: return Long.toString(views);
            case 2: return views + (views==1 ? " view · " : " views · ") + ms/60000 + "m";
            case 3: return sessionViews + " this session · " + sessionMs/60000 + "m";
            case 4: return goals.goal(views,ms);
            default: return views + (views == 1 ? " view today" : " views today");
        }
    }

    static void style(TextView label, SharedPreferences prefs, double progress) {
        int color = progress >= 1 ? 0xff9f2337 : progress >= .8 ? 0xff984300 :
                COLORS[prefs.getInt(COLOR,0)];
        label.setTextColor(progress >= .8 ? 0xffffffff : 0xffcdfa82);
        label.setTextSize(SIZES[prefs.getInt(SIZE,0)]);
        GradientDrawable pill = new GradientDrawable();
        pill.setColor(color);
        pill.setAlpha(new int[]{230,153,191,255}[prefs.getInt(ALPHA,0)]);
        float density=label.getResources().getDisplayMetrics().density;
        pill.setCornerRadius(new int[]{36,9,0}[prefs.getInt("shape",0)]*density);
        if (prefs.getBoolean("ring",false)) {
            int size=Math.round(20*density);
            android.graphics.Bitmap image=android.graphics.Bitmap.createBitmap(size,size,
                    android.graphics.Bitmap.Config.ARGB_8888);
            android.graphics.Canvas canvas=new android.graphics.Canvas(image);
            android.graphics.Paint pen=new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
            pen.setStyle(android.graphics.Paint.Style.STROKE);
            pen.setStrokeWidth(2*density);
            pen.setColor(0x55ffffff);
            canvas.drawCircle(size/2f,size/2f,size/2f-2*density,pen);
            pen.setColor(label.getCurrentTextColor());
            canvas.drawArc(2*density,2*density,size-2*density,size-2*density,
                    -90,360*(float)Math.min(1,progress),false,pen);
            android.graphics.drawable.BitmapDrawable ring=new android.graphics.drawable.BitmapDrawable(label.getResources(),image);
            ring.setBounds(0,0,size,size);
            label.setCompoundDrawablePadding(Math.round(6*density));
            label.setCompoundDrawables(ring,null,null,null);
        } else label.setCompoundDrawables(null,null,null,null);
        label.setBackground(pill);
    }

    void show(Goals goals, long views, long ms, long sessionViews, long sessionMs) {
        // WindowManager can detach the overlay during an app or display transition.
        if (attached && label.getParent()==null) hide();
        if (dragging) return;
        String title = text(prefs.getInt(MODE,0),goals,views,ms,sessionViews,sessionMs);
        double progress = goals.progress(views,ms);
        int stage = progress >= 1 ? 2 : progress >= .8 ? 1 : 0;
        int currentFlags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE |
                WindowManager.LayoutParams.FLAG_SECURE |
                (prefs.getBoolean(LOCK,false) ? WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE : 0);
        int percent=prefs.getBoolean("ring",false) ? (int)Math.min(100,100*progress) : 0;
        if (attached && percent==lastPercent && title.contentEquals(label.getText()) && stage == style && currentFlags == flags) return;
        lastPercent=percent;
        style = stage;
        layout.flags = flags = currentFlags;
        label.setText(title);
        style(label,prefs,progress);
        position();
        try {
            if (attached) windows.updateViewLayout(label,layout);
            else windows.addView(label,layout);
            attached = true;
        } catch (IllegalArgumentException | WindowManager.BadTokenException |
                 WindowManager.InvalidDisplayException | SecurityException ignored) {
            hide();
        }
    }

    boolean attached() { return attached && label.getParent()!=null; }

    void hide() {
        if (dragging) endDrag();
        if (attached) {
            attached = false;
            try {
                if (label.getParent()!=null) windows.removeViewImmediate(label);
            } catch (IllegalArgumentException ignored) {
                // Already removed by the system.
            }
        }
    }
}
