package dev.reelmeter;

import android.content.Context;
import android.view.MotionEvent;
import android.view.ViewConfiguration;
import android.widget.ScrollView;

/** Lock the gesture to its first clear direction. Vertical gestures belong to ScrollView. */
final class HomeScroll extends ScrollView {
    private final MainActivity home;
    private final int slop;
    private float startX, startY;
    private boolean deciding, paging;

    public HomeScroll(Context context) {
        super(context);
        home=(MainActivity)context;
        slop=ViewConfiguration.get(context).getScaledTouchSlop();
    }

    @Override public boolean dispatchTouchEvent(MotionEvent event) {
        int action=event.getActionMasked();
        if (action==MotionEvent.ACTION_DOWN) {
            startX=event.getX();
            startY=event.getY();
            deciding=true;
            paging=false;
            home.page.animate().cancel();
            home.page.setTranslationX(0);
        }
        if (event.getPointerCount()>1) {
            deciding=false;
            if (paging) {
                paging=false;
                home.page.setTranslationX(0);
                return true;
            }
        }
        float dx=event.getX()-startX, dy=event.getY()-startY;
        if (deciding && action==MotionEvent.ACTION_MOVE &&
                Math.max(Math.abs(dx),Math.abs(dy))>slop) {
            deciding=false;
            if (Math.abs(dx)>1.5f*Math.abs(dy)) {
                // Cancel the original target, so a swipe cannot activate a switch or chart.
                MotionEvent cancel=MotionEvent.obtain(event);
                cancel.setAction(MotionEvent.ACTION_CANCEL);
                super.dispatchTouchEvent(cancel);
                cancel.recycle();
                paging=true;
            }
        }
        if (!paging) return super.dispatchTouchEvent(event);
        if (action==MotionEvent.ACTION_MOVE) home.page.setTranslationX(dx*.22f);
        if (action==MotionEvent.ACTION_CANCEL || action==MotionEvent.ACTION_UP) {
            paging=false;
            if (action==MotionEvent.ACTION_UP && Math.abs(dx)>Math.max(home.dp(48),getWidth()*.14f)
                    && Math.abs(dx)>Math.abs(dy))
                home.selectPage(home.pageIndex()+(dx<0 ? 1 : -1));
            home.page.animate().translationX(0).setDuration(160).start();
        }
        return true;
    }
}
