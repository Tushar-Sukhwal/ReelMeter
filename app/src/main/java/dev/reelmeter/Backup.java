package dev.reelmeter;

import android.content.SharedPreferences;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;
import java.util.zip.CRC32;

/**
 * Versioned payload inside ProtectedFile. Legacy files used a bare payload.
 * Explicitly allow only supported settings and bounded aggregate measurements.
 */
final class Backup {
    private static final int LEGACY = 0x524d4201, MAGIC = 0x524d4202, MAX_BYTES = 12*1024*1024;
    private static final Map<String,Integer> OPTIONS = new HashMap<>();
    static {
        // -1 denotes a boolean and -2 denotes a fraction. Other values are inclusive maxima.
        for (Widget widget : Widget.values()) OPTIONS.put(widget.key(),-1);
        for (String key : new String[]{Badge.LOCK,Badge.ONLY,Badge.SNAP,Stats.OVERLAY,"dark","vibrate"})
            OPTIONS.put(key,-1);
        for (String key : new String[]{"badgeX","badgeY"}) OPTIONS.put(key,-2);
        for (String key : new String[]{"weekdayMetric","calendarMetric","trendMetric","trendPeriod"})
            OPTIONS.put(key,2);
        for (String key : new String[]{Badge.COLOR,Badge.SIZE,Badge.ALPHA,
                "sessionPeriod","swipeRange","hourRange"}) OPTIONS.put(key,3);
        for (String key : new String[]{"weekend","focus","prompt","intentional"})
            OPTIONS.put(key,-1);
        OPTIONS.put("focusFrom",1439);
        OPTIONS.put("focusTo",1439);
        OPTIONS.put("weekCount",99999);
        OPTIONS.put("weekMinutes",1440);
        OPTIONS.put("cooldown",120);
        for (Widget w : Widget.values()) OPTIONS.put("rank"+w.name(),Widget.values().length-1);
        for (String key : new String[]{"dynamic","black","ring"}) OPTIONS.put(key,-1);
        OPTIONS.put("shape",2);
        OPTIONS.put(Badge.MODE,4);
        OPTIONS.put(Goals.COUNT,99999);
        OPTIONS.put(Goals.MINUTES,1440);
        OPTIONS.put(Goals.BREAK,1440);
        for (Platform platform : Platform.values()) {
            OPTIONS.put(platform.prefix+Goals.COUNT,99999);
            OPTIONS.put(platform.prefix+Goals.MINUTES,1440);
        }
    }

    private final Map<String,Object> validated = new HashMap<>();
    final int days;

    static byte[] create(Map<String,?> prefs) throws IOException {
        prefs=LegacyHistory.forBackup(prefs);
        History history = new History(prefs);
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        DataOutputStream out = new DataOutputStream(bytes);
        out.writeInt(MAGIC);
        out.writeInt(history.all.days);
        for (LocalDate day : history.dates()) {
            History.Totals t = history.day(day);
            out.writeLong(day.toEpochDay());
            out.writeLong((Long)prefs.get(day+"views"));
            out.writeLong(t.time);
            out.writeLong(t.sessions);
            out.writeLong(t.longest);
            Patterns p = history.details(day);
            out.writeUTF(p == null ? "" : p.encode());
            boolean split=prefs.containsKey(Platform.INSTAGRAM.prefix+day+"views");
            out.writeBoolean(split);
            if (split) {
                for (String id : LegacyHistory.FILE_IDS) {
                    String base=id+":"+day;
                    if (!prefs.containsKey(base+"views") || (long)prefs.get(base+"views")==0) continue;
                    out.writeUTF(id);
                    for (String key : new String[]{"views","time","sessions","longest"})
                        out.writeLong((long)prefs.get(base+key));
                    String detail=(String)prefs.get(base+Patterns.KEY);
                    out.writeUTF(detail==null ? "" : detail);
                }
                out.writeUTF("");
            }
        }
        for (String key : OPTIONS.keySet()) {
            if (prefs.containsKey(key)) {
                out.writeUTF(key);
                out.writeUTF(String.valueOf(prefs.get(key)));
            }
        }
        for (LocalDate day : history.dates()) {
            for (String suffix : new String[]{"adjust"}) {
                String key = day+suffix;
                if (prefs.containsKey(key)) {
                    out.writeUTF(key);
                    out.writeUTF(String.valueOf(prefs.get(key)));
                }
            }
        }
        out.writeUTF("");
        out.writeLong(checksum(bytes.toByteArray(),bytes.size()));
        byte[] result = bytes.toByteArray();
        // Refuse to write a backup we cannot load.
        new Backup(result);
        return result;
    }

    static Backup read(InputStream input) throws IOException {
        ByteArrayOutputStream data = new ByteArrayOutputStream();
        byte[] buffer = new byte[8192];
        for (int n; (n=input.read(buffer))!=-1;) {
            check(n>0 && data.size()+n<=MAX_BYTES);
            data.write(buffer,0,n);
        }
        return new Backup(data.toByteArray());
    }

    private static long checksum(byte[] bytes,int length) {
        CRC32 crc = new CRC32();
        crc.update(bytes,0,length);
        return crc.getValue();
    }

    private static void check(boolean valid) throws IOException {
        if (!valid) throw new IOException("Invalid Reel Meter backup");
    }

    private Backup(byte[] bytes) throws IOException {
        check(bytes.length>=18 && bytes.length<=MAX_BYTES);
        DataInputStream in = new DataInputStream(new ByteArrayInputStream(bytes));
        int version=in.readInt();
        check(version==MAGIC || version==LEGACY);
        int storedDays=in.readInt();
        check(storedDays>=0 && storedDays<=20000);
        long last = Long.MIN_VALUE;
        for (int i=0; i<storedDays; i++) {
            long epoch = in.readLong();
            check(epoch>=0 && epoch<100000 && epoch>last);
            last = epoch;
            String day = LocalDate.ofEpochDay(epoch).toString();
            readTotals(in,day);
            if (version==MAGIC && in.readBoolean()) readPlatforms(in,day);
        }
        while (true) {
            String key = in.readUTF();
            if (key.isEmpty()) break;
            if (key.length()==16 && key.endsWith("adjust")) {
                Object raw = validated.get(key.substring(0,10)+"views");
                check(raw instanceof Long && !validated.containsKey(key));
                long delta = Long.parseLong(in.readUTF());
                check(delta>=-(Long)raw && delta<=100000000);
                validated.put(key,delta);
                continue;
            }
            if (key.length()>3 && key.charAt(2)==':' && LegacyHistory.retired(key.substring(0,2))
                    && (key.substring(3).equals(Goals.COUNT) || key.substring(3).equals(Goals.MINUTES))) {
                in.readUTF(); // Retired reminders cannot be restored.
                continue;
            }
            check(OPTIONS.containsKey(key) && !validated.containsKey(key));
            String text = in.readUTF();
            int max = OPTIONS.get(key);
            if (max==-1) {
                check(text.equals("true") || text.equals("false"));
                validated.put(key,Boolean.parseBoolean(text));
            } else if (max==-2) {
                float v = Float.parseFloat(text);
                check(v>=0 && v<=1);
                validated.put(key,v);
            } else {
                int v = Integer.parseInt(text);
                check(v>=0 && v<=max);
                validated.put(key,v);
            }
        }
        check(in.available()==8 && in.readLong()==checksum(bytes,bytes.length-8));
        LegacyHistory.filterRestored(validated);
        days=new History(validated).all.days;
    }

    private void readTotals(DataInputStream in,String day) throws IOException {
        long views = in.readLong(), time = in.readLong(), sessions = in.readLong(), longest = in.readLong();
        check(views>0 && views<=100_000_000L && sessions>0 && sessions<=views &&
                time>=0 && time<=172800000 && longest>=0 && longest<=time);
        validated.put(day+"views",views);
        validated.put(day+"time",time);
        validated.put(day+"sessions",sessions);
        validated.put(day+"longest",longest);
        String details = in.readUTF();
        if (!details.isEmpty()) {
            check(details.length()<=600);
            Patterns p = Patterns.decode(details);
            long hourlyViews = 0, hourlyTime = 0;
            for (int h=0;h<24;h++) {
                hourlyViews += p.views(h);
                hourlyTime += p.time(h);
            }
            check(hourlyViews<=views && hourlyTime<=time);
            validated.put(day+Patterns.KEY,p.encode());
        }
    }

    private void readPlatforms(DataInputStream in,String day) throws IOException {
        long views=0,time=0,sessions=0,longest=0;
        while (true) {
            String id=in.readUTF();
            if (id.isEmpty()) break;
            check(Platform.byId(id)!=null || LegacyHistory.retired(id));
            String base=id+":"+day;
            check(!validated.containsKey(base+"views"));
            readTotals(in,base);
            views+=(long)validated.get(base+"views");
            time+=(long)validated.get(base+"time");
            sessions+=(long)validated.get(base+"sessions");
            longest=Math.max(longest,(long)validated.get(base+"longest"));
        }
        check(views==(long)validated.get(day+"views") && time==(long)validated.get(day+"time")
                && sessions==(long)validated.get(day+"sessions") && longest==(long)validated.get(day+"longest"));
        validated.putIfAbsent(Platform.INSTAGRAM.prefix+day+"views",0L);
        validated.put("mixed",true);
    }

    void replace(SharedPreferences prefs) {
        // One preferences transaction. Never import the tracking or diagnostic opt-in state.
        SharedPreferences.Editor edit = prefs.edit().clear()
                .putBoolean(Stats.PAUSED,prefs.getBoolean(Stats.PAUSED,false))
                .putBoolean(Stats.LOG,prefs.getBoolean(Stats.LOG,true));
        for (Platform p : Platform.values()) edit.putBoolean(p.toggle,p.enabled(prefs));
        validated.forEach((key,value) -> {
            if (value instanceof Long n) edit.putLong(key,n);
            else if (value instanceof Float f) edit.putFloat(key,f);
            else if (value instanceof Integer i) edit.putInt(key,i);
            else if (value instanceof Boolean b) edit.putBoolean(key,b);
            else edit.putString(key,(String)value);
        });
        edit.apply();
    }
}
