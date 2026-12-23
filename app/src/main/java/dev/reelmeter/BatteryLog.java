package dev.reelmeter;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.BatteryManager;
import android.os.Process;
import static dev.reelmeter.LogCsv.LIMIT;

// No independent timers. Sample only during an existing viewer check or on exit.
final class BatteryLog {
    private final SharedPreferences rows;
    private final BatteryManager battery;
    private long since, cpu;
    private String percent, charge;
    private boolean charging, active;
    int scans, scrolls;

    BatteryLog(Context context) {
        rows = context.getSharedPreferences("battery", Context.MODE_PRIVATE);
        battery = context.getSystemService(BatteryManager.class);
    }

    private String property(int id) {
        int value = battery.getIntProperty(id);
        return value == Integer.MIN_VALUE || value < 0 ? "" : Integer.toString(value);
    }

    void sample(long now, boolean end, boolean overlay) {
        if ((!active && end) || (active && !end && now - since < 300_000)) return;
        long currentCpu = Process.getElapsedCpuTime();
        String pct = property(BatteryManager.BATTERY_PROPERTY_CAPACITY);
        String uah = property(BatteryManager.BATTERY_PROPERTY_CHARGE_COUNTER);
        boolean plugged = battery.isCharging();
        if (active && now > since) {
            long n = rows.getLong("next",0);
            String row = (now-since) + "," + percent + "," + pct + "," + charge + "," + uah
                + "," + charging + "," + plugged + "," + (currentCpu-cpu)
                + "," + scans + "," + scrolls + "," + overlay;
            rows.edit().putString("row" + n%LIMIT,row).putLong("next",n+1).apply();
        }
        active = !end;
        since = now;
        cpu = currentCpu;
        percent = pct;
        charge = uah;
        charging = plugged;
        scans = scrolls = 0;
    }

    int size() { return (int)Math.min(LIMIT,rows.getLong("next",0)); }
    void clear() { rows.edit().clear().apply(); }

    String csv() {
        return LogCsv.render(rows.getAll());
    }
}
