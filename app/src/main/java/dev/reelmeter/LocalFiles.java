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
                .setMessage(save ? "This password-protected file includes all dates, activity summaries (including any archived v2.0 records), display preferences and limits. It excludes battery diagnostics. Choose a new file. You will set the password after choosing a location. Use a private local folder. Synced folders can upload files."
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
        if (request==SAVE) {
            password(uri,null);
            return;
        }
        new Thread(() -> {
            try (InputStream in=app.getContentResolver().openInputStream(uri)) {
                if (in==null) throw new IOException();
                byte[] data=ProtectedFile.read(in);
                if (ProtectedFile.encrypted(data)) app.runOnUiThread(() -> password(null,data));
                else {
                    Backup legacy=Backup.read(new java.io.ByteArrayInputStream(data));
                    app.runOnUiThread(() -> confirm(legacy));
                }
            } catch (IOException | RuntimeException e) {
                toast("Invalid or unreadable backup. No changes made.");
            }
        }).start();
    }

    private android.widget.EditText field(android.widget.LinearLayout form,String hint) {
        android.widget.EditText field=new android.widget.EditText(app);
        field.setHint(hint);
        field.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD);
        field.setImportantForAutofill(android.view.View.IMPORTANT_FOR_AUTOFILL_NO);
        field.setSaveEnabled(false);
        form.addView(field,-1,-2);
        return field;
    }

    private void password(Uri destination,byte[] file) {
        if (app.isFinishing() || app.isDestroyed()) return;
        boolean save=destination!=null;
        android.widget.LinearLayout form=new android.widget.LinearLayout(app);
        form.setOrientation(android.widget.LinearLayout.VERTICAL);
        form.setPadding(app.dp(20),0,app.dp(20),0);
        android.widget.EditText first=field(form,"Password");
        android.widget.EditText second=save ? field(form,"Confirm password") : null;
        AlertDialog dialog=new AlertDialog.Builder(app).setTitle(save ? "Protect your backup" : "Unlock backup")
                .setMessage(save ? "Use at least 12 characters. Reel Meter cannot recover a lost password." :
                        "Enter the password you used when saving this file.")
                .setView(form).setPositiveButton(save ? "Encrypt" : "Unlock",null)
                .setNegativeButton("Cancel",null).create();
        dialog.getWindow().addFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE);
        dialog.show();
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            if (save && (first.length()<12 || !android.text.TextUtils.equals(first.getText(),second.getText()))) {
                first.setError("Use matching passwords of at least 12 characters");
                return;
            }
            char[] secret=new char[first.length()];
            first.getText().getChars(0,secret.length,secret,0);
            first.getText().clear();
            if (second!=null) second.getText().clear();
            dialog.dismiss();
            Map<String,?> snapshot=save ? app.stats.prefs.getAll() : null;
            new Thread(() -> {
                try {
                    if (save) {
                        byte[] data=ProtectedFile.seal(Backup.create(snapshot),secret);
                        try (OutputStream out=app.getContentResolver().openOutputStream(destination,"wt")) {
                            if (out==null) throw new IOException();
                            out.write(data);
                        }
                        toast("Encrypted backup saved");
                    } else {
                        Backup backup=ProtectedFile.open(file,secret);
                        app.runOnUiThread(() -> confirm(backup));
                    }
                } catch (java.security.GeneralSecurityException | IOException | RuntimeException e) {
                    toast(save ? "Could not save backup" : "Wrong password or damaged file. No changes made.");
                } finally {
                    java.util.Arrays.fill(secret,(char)0);
                }
            }).start();
        });
    }

    private void confirm(Backup file) {
        if (app.isFinishing() || app.isDestroyed()) return;
        AlertDialog dialog = new AlertDialog.Builder(app).setTitle("Replace saved history?")
                .setMessage("Replace "+app.history.all.days+" recorded days with "+file.days+
                        " days from this backup? This also replaces any archived records, appearance, dashboard choices and limits. It keeps your selected apps, current pause state and battery log. This cannot be undone.")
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
