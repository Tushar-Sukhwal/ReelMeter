package dev.reelmeter;

import android.content.SharedPreferences;
import java.time.LocalDate;

final class Goals {
    static final String COUNT = "limitCount", MINUTES = "limitMinutes", BREAK = "breakMinutes";
    final int count, minutes, breakMinutes;
    final LocalDate day;
    private final String announced;

    Goals(SharedPreferences prefs) {
        this(prefs,LocalDate.now());
    }

    Goals(SharedPreferences prefs,LocalDate date) {
        day=date;
        announced="announced";
        boolean weekend=date.getDayOfWeek().getValue()>5 && prefs.getBoolean("weekend",false);
        count = prefs.getInt(weekend ? "weekCount" : COUNT,0);
        minutes = prefs.getInt(weekend ? "weekMinutes" : MINUTES,0);
        breakMinutes = prefs.getInt(BREAK,0);
    }

    Goals(SharedPreferences prefs,Platform platform,LocalDate date) {
        day=date;
        announced=platform.prefix+"announced";
        count=prefs.getInt(platform.prefix+COUNT,0);
        minutes=prefs.getInt(platform.prefix+MINUTES,0);
        breakMinutes=0;
    }

    boolean met(History.Totals total) {
        return total.days>0 && (count>0 || minutes>0) && progress(total.views,total.time)<=1;
    }

    static boolean focus(int minute,int start,int end) {
        return start<end ? minute>=start && minute<end : start>end && (minute>=start || minute<end);
    }

    double progress(long views, long ms) {
        return Math.max(count > 0 ? (double)views/count : 0,minutes > 0 ? (double)ms/(minutes*60000L) : 0);
    }

    String goal(long views, long ms) {
        if (minutes > 0 && (count == 0 || (double)ms/(minutes*60000L) > (double)views/count))
            return ms/60000 + " / " + minutes + " min";
        return count > 0 ? views + " / " + count + " views" : views + (views==1 ? " view today" : " views today");
    }

    // Persist only the latest day and thresholds already announced.
    boolean due(SharedPreferences prefs, LocalDate day, long views, long ms) {
        boolean countDue = count > 0 && views >= count;
        boolean timeDue = minutes > 0 && ms >= minutes*60000L;
        if (!countDue && !timeDue) return false;
        String token = day + "/" + (countDue ? count : 0) + "/" + (timeDue ? minutes : 0);
        if (token.equals(prefs.getString(announced,""))) return false;
        prefs.edit().putString(announced,token).apply();
        return true;
    }
}
