package dev.reelmeter;

import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.net.Uri;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.Toast;

public final class AboutActivity extends Screen {
    static final String REPO="https://github.com/Tushar-Sukhwal/ReelMeter";

    @Override void render() {
        LinearLayout header=box(page,true,0,0);
        icon(header,R.drawable.back,"Back",this::finish);
        label(header,"About Reel Meter",23,INK,true);

        LinearLayout hero=box(page,true,INK,20);
        ImageView logo=new ImageView(this);
        logo.setImageResource(R.drawable.icon);
        hero.addView(logo,dp(54),dp(54));
        space(hero,14);
        LinearLayout name=box(hero,false,0,0);
        label(name,"Reel Meter",25,LIME,true);
        label(name,"Version "+BuildConfig.VERSION_NAME+"  ·  Build "+BuildConfig.VERSION_CODE,15,WHITE,false);

        LinearLayout contact=card();
        title(contact,"Developer");
        label(contact,"Tushar Sukhwal",17,INK,false);
        label(contact,"@Tushar-Sukhwal",15,MUTED,false);
        space(contact,12);
        label(contact,"Use GitHub Issues for feedback or bug reports. Posts are public. Keep personal data, exports and passwords out of your report.",14,MUTED,false);
        button(contact,"Contact via GitHub Issues",GREEN,WHITE,() -> open("/issues"));

        LinearLayout project=card();
        title(project,"Project");
        option(project,"Release notes","v"+BuildConfig.VERSION_NAME,() -> open("/releases/tag/v"+BuildConfig.VERSION_NAME));
        option(project,"Source code","GitHub",() -> open(""));
        label(project,"Links open outside Reel Meter. No usage data or logs are attached.",14,MUTED,false);

        LinearLayout privacy=card();
        title(privacy,"On-device processing");
        label(privacy,"Reel Meter has no internet permission. Your stats stay in app storage unless you export them. CSV files and images can reveal your viewing habits. Keep backups and their passwords private.",14,MUTED,false);
    }

    private void open(String path) {
        Uri link=Uri.parse(REPO+path);
        try {
            startActivity(new Intent(Intent.ACTION_VIEW,link).addCategory(Intent.CATEGORY_BROWSABLE));
        } catch (ActivityNotFoundException e) {
            Toast.makeText(this,"Open "+link+" in a browser",Toast.LENGTH_LONG).show();
        }
    }
}
