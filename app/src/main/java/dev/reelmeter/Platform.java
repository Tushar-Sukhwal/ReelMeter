package dev.reelmeter;

import android.content.SharedPreferences;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

// Stable keys are also used in local history and backup files.
enum Platform {
    INSTAGRAM("ig","Instagram Reels","com.instagram.android"),
    YOUTUBE("yt","YouTube Shorts","com.google.android.youtube"),
    FACEBOOK("fb","Facebook Reels","com.facebook.katana"),
    TIKTOK("tt","TikTok","com.zhiliaoapp.musically","com.ss.android.ugc.trill");

    final String id, label, prefix, toggle;
    private final String[] packages;

    Platform(String id, String label, String... packages) {
        this.id=id;
        this.label=label;
        this.packages=packages;
        prefix=id+":";
        toggle="track_"+id;
    }

    static Platform byId(String id) {
        for (Platform p : values()) if (p.id.equals(id)) return p;
        return null;
    }

    static Platform identify(CharSequence name) {
        if (name!=null) for (Platform p : values())
            for (String pkg : p.packages) if (pkg.contentEquals(name)) return p;
        return null;
    }

    boolean enabled(SharedPreferences prefs) {
        return prefs.getBoolean(toggle,this==INSTAGRAM);
    }

    static boolean any(SharedPreferences prefs) {
        for (Platform p : values()) if (p.enabled(prefs)) return true;
        return false;
    }

    static boolean multiple(SharedPreferences prefs) {
        if (!INSTAGRAM.enabled(prefs) || prefs.getBoolean("mixed",false)) return true;
        for (Platform p : values()) if (p!=INSTAGRAM && p.enabled(prefs)) return true;
        return false;
    }

    static String[] allowed(SharedPreferences prefs) {
        ArrayList<String> result=new ArrayList<>();
        if (!prefs.getBoolean(Stats.PAUSED,false))
            for (Platform p : values()) if (p.enabled(prefs)) Collections.addAll(result,p.packages);
        // An empty list would subscribe to every package.
        if (result.isEmpty()) result.add("dev.reelmeter.disabled");
        return result.toArray(new String[0]);
    }

    History history(Map<String,?> prefs) {
        Map<String,Object> selected=new HashMap<>();
        prefs.forEach((key,value) -> {
            if (key.startsWith(prefix)) selected.put(key.substring(prefix.length()),value);
            // Dates predating multi-app tracking were Instagram only. Exclude combined corrections.
            else if (this==INSTAGRAM && key.length()>10 && key.charAt(4)=='-' &&
                    !key.endsWith("adjust") && !prefs.containsKey(prefix+key.substring(0,10)+"views"))
                selected.put(key,value);
        });
        return new History(selected);
    }

    boolean pager(String id) {
        return switch (this) {
            case INSTAGRAM -> id.equals("clips_viewer_view_pager") || id.equals("clips_viewer_pager")
                    || id.equals("clips_viewer_recycler_view") || id.equals("reels_viewer_pager");
            case YOUTUBE -> id.equals("reel_recycler") || id.equals("shorts_recycler");
            case FACEBOOK -> id.equals("reels_view_pager") || id.equals("reels_viewer_pager")
                    || id.equals("reels_recycler_view") || id.equals("short_form_video_pager");
            case TIKTOK -> id.equals("feed_view_pager") || id.equals("vertical_view_pager");
        };
    }

    boolean viewer(String id) {
        return switch (this) {
            case INSTAGRAM -> pager(id) || id.equals("clips_viewer_root") ||
                    id.equals("clips_viewer_video_layout") || id.equals("clips_viewer_container");
            case YOUTUBE -> pager(id) || id.equals("reel_player_page_container")
                    || id.equals("reel_watch_player") || id.equals("reel_watch_fragment_root");
            case FACEBOOK -> pager(id) || id.equals("reels_viewer_container")
                    || id.equals("reels_viewer_root") || id.equals("short_form_video_viewer");
            case TIKTOK -> id.equals("player_view");
        };
    }
}
