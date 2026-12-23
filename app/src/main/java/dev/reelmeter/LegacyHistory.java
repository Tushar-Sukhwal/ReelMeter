package dev.reelmeter;

import android.content.SharedPreferences;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/** v2.0 kept a combined row and per-app rows. Retain old rows only for backup compatibility. */
final class LegacyHistory {
    private static final String MIGRATED="twoAppTotals";
    private static final String[] RETIRED={"fb","tt"};

    static boolean retired(String id) {
        for (String old : RETIRED) if (old.equals(id)) return true;
        return false;
    }

    static void migrate(SharedPreferences prefs) {
        if (prefs.getBoolean(MIGRATED,false)) return;
        SharedPreferences.Editor edit=prefs.edit();
        for (String id : RETIRED) {
            edit.remove("track_"+id).remove(id+":announced")
                    .remove(id+":"+Goals.COUNT).remove(id+":"+Goals.MINUTES);
        }
        Map<String,?> data=prefs.getAll();
        Set<String> dates=affected(data);
        if (!dates.isEmpty()) edit.putBoolean("mixed",hasShorts(data));
        for (String day : dates) {
            Map<String,Object> changes=new HashMap<>();
            recalculate(data,changes,day,false);
            changes.forEach((key,value) -> {
                if (value instanceof Long n) edit.putLong(key,n);
                else edit.putString(key,(String)value);
            });
        }
        edit.putBoolean(MIGRATED,true).apply();
    }

    private static Set<String> affected(Map<String,?> data) {
        Set<String> dates=new HashSet<>();
        for (String key : data.keySet()) {
            if (key.length()==18 && key.endsWith("views") && key.charAt(2)==':' &&
                    retired(key.substring(0,2))) dates.add(key.substring(3,13));
        }
        return dates;
    }

    // The v2.0 file format verifies every per-app row against a single combined row.
    // Rebuild that row on an isolated copy, then filter it again when reading.
    static Map<String,?> forBackup(Map<String,?> data) {
        Set<String> dates=affected(data);
        if (dates.isEmpty()) return data;
        Map<String,Object> copy=new HashMap<>(data);
        for (String day : dates) recalculate(data,copy,day,true);
        return copy;
    }

    private static boolean hasShorts(Map<String,?> data) {
        for (String key : data.keySet())
            if (key.startsWith(Platform.YOUTUBE.prefix) && key.endsWith("views") && number(data,key)>0)
                return true;
        return false;
    }

    static void filterRestored(Map<String,Object> data) {
        for (String day : affected(data)) recalculate(data,data,day,false);
        data.put("mixed",hasShorts(data));
        data.put(MIGRATED,true);
    }

    static final String[] FILE_IDS={"ig","yt","fb","tt"};

    private static long number(Map<String,?> data,String key) {
        return data.get(key) instanceof Long n ? n : 0;
    }

    private static void recalculate(Map<String,?> data,Map<String,Object> out,String day,boolean archive) {
        long views=0, time=0, sessions=0, longest=0;
        Patterns details=new Patterns();
        for (String id : FILE_IDS) {
            if (!archive && retired(id)) continue;
            String row=id+":"+day;
            views+=number(data,row+"views");
            time+=number(data,row+"time");
            sessions+=number(data,row+"sessions");
            longest=Math.max(longest,number(data,row+"longest"));
            details.add(Patterns.decode((String)data.get(row+Patterns.KEY)));
        }
        out.put(day+"views",views);
        out.put(day+"time",time);
        out.put(day+"sessions",sessions);
        out.put(day+"longest",longest);
        out.put(day+Patterns.KEY,details.empty() ? null : details.encode());
        if (data.containsKey(day+"adjust"))
            out.put(day+"adjust",views==0 ? 0L : Math.max(-views,number(data,day+"adjust")));
    }
}
