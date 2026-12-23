package dev.reelmeter;

import android.app.AlertDialog;
import android.content.Intent;
import android.net.Uri;
import android.widget.Toast;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.Map;

final class LocalFiles {
    static final int SAVE = 41, LOAD = 42;
    private final SettingsActivity app;

    LocalFiles(SettingsActivity app) { this.app = app; }

    void choose(int request) {
        boolean save = request==SAVE;
        new AlertDialog.Builder(app)
                .setTitle(save ? "Save a local backup?" : "Choose a Reel Meter backup?")
                .setMessage(save ? "This unencrypted file includes all dates, activity summaries, display preferences and limits. It excludes battery diagnostics. Use a private local folder. Synced folders can upload files."
                        : "Choose a .rmb file you trust. You’ll review it before anything changes.")
                .setNegativeButton("Cancel",null)
                .setPositiveButton("Choose file",(d,w) -> {
                    Intent picker = new Intent(save ? Intent.ACTION_CREATE_DOCUMENT : Intent.ACTION_OPEN_DOCUMENT)
                            .addCategory(Intent.CATEGORY_OPENABLE)
                            .putExtra(Intent.EXTRA_LOCAL_ONLY,true)
                            .setType(save ? "application/octet-stream" : "*/*");
                    if (save) picker.putExtra(Intent.EXTRA_TITLE,"reel-meter-"+app.today+".rmb");
                    try { app.startActivityForResult(picker,request); }
                    catch (android.content.ActivityNotFoundException e) { toast("No file picker available"); }
                }).show();
    }

    private void toast(String message) {
        app.runOnUiThread(() -> Toast.makeText(app.getApplicationContext(),message,Toast.LENGTH_LONG).show());
    }

    void handle(int request, Uri uri) {
        if (uri==null || !"content".equals(uri.getScheme())) return;
        Map<String,?> snapshot = request==SAVE ? app.stats.prefs.getAll() : null;
        new Thread(() -> {
            try {
                if (request==SAVE) {
                    byte[] data = Backup.create(snapshot);
                    try (OutputStream out = app.getContentResolver().openOutputStream(uri,"wt")) {
                        if (out==null) throw new IOException();
                        out.write(data);
                    }
                    toast("Backup saved");
                } else {
                    Backup file;
                    try (InputStream in = app.getContentResolver().openInputStream(uri)) {
                        if (in==null) throw new IOException();
                        file = Backup.read(in);
                    }
                    app.runOnUiThread(() -> confirm(file));
                }
            } catch (IOException | RuntimeException e) {
                toast(request==SAVE ? "Could not save backup" : "Invalid or unreadable backup. No changes made.");
            }
        }).start();
    }

    private void confirm(Backup file) {
        if (app.isFinishing() || app.isDestroyed()) return;
        AlertDialog dialog = new AlertDialog.Builder(app).setTitle("Replace saved history?")
                .setMessage("Replace "+app.history.all.days+" recorded days with "+file.days+
                        " days from this backup? This also replaces appearance, dashboard choices and limits. It keeps your current pause state and battery log. This cannot be undone.")
                .setNegativeButton("Cancel",null).setPositiveButton("Replace",(d,w) -> {
                    MeterService.dashboardOpened();
                    file.replace(app.stats.prefs);
                    HomeWidget.refresh(app);
                    toast("Backup restored");
                    app.recreate();
                }).create();
        dialog.getWindow().addFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE);
        dialog.show();
    }
}
