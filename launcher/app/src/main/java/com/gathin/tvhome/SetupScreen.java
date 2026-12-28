package com.gathin.tvhome;

import android.app.Dialog;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.view.*;
import android.widget.*;

/** Full-screen, remote-first setup. The current wallpaper is shared with the home screen. */
final class SetupScreen {
    private final MainActivity home;
    private final TvPanel panel;
    private final boolean ru;
    private final FrameLayout root;
    private final LinearLayout column;
    private final int step;

    SetupScreen(MainActivity home, TvPanel panel, int step, String title) {
        this.home=home;
        this.panel=panel;
        this.step=step;
        ru=panel.ru;
        root=new FrameLayout(home);
        root.setBackgroundColor(0xff101010);
        ImageView art=new ImageView(home);
        art.setScaleType(ImageView.ScaleType.CENTER_CROP);
        art.setImageDrawable(home.wallpaperArt());
        root.addView(art,-1,-1);
        View shade=new View(home);
        int[] colors=step<0 ? new int[]{0xfc090909,0xea090909,0x77090909,0x05090909}
                : new int[]{0xff0c0c0c,0xfe0c0c0c,0xe90c0c0c,0x420c0c0c,0x110c0c0c};
        shade.setBackground(new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,colors));
        root.addView(shade,-1,-1);
        column=new LinearLayout(home);
        column.setOrientation(LinearLayout.VERTICAL);
        column.setPadding(dp(60),dp(32),0,dp(28));
        root.addView(column,dp(step<0 ? 544 : 452),-1);
        TextView logo=label("OpenHome",21,Color.WHITE);
        android.graphics.drawable.Drawable mark=home.getDrawable(R.drawable.open_mark);
        mark.setBounds(0,0,dp(26),dp(21));
        logo.setCompoundDrawables(mark,null,null,null);
        logo.setCompoundDrawablePadding(dp(10));
        logo.setTypeface(UiFont.get(home,R.string.font_medium));
        space();
        if (step>=0) {
            LinearLayout progress=new LinearLayout(home);
            for (int i=0;i<5;i++) {
                View segment=new View(home);
                segment.setBackgroundColor(i<=step ? 0xfff9f9f9 : 0x40ffffff);
                LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(dp(26),dp(3));
                lp.rightMargin=dp(5);
                progress.addView(segment,lp);
            }
            column.addView(progress);
        }
        TextView heading=label(title,step<0 ? 43 : 32,Color.WHITE);
        heading.setPadding(0,dp(12),0,dp(6));
        heading.setTypeface(UiFont.get(home,R.string.font_medium));
        if (step<0) {
            TextView subtitle=label(ru ? "Выберите обои, настройте часы и соберите свою панель приложений." :
                    "Choose a wallpaper, set the clock and arrange your favorite apps.",18,0xffd0d0d0);
            subtitle.setMaxWidth(dp(365));
            subtitle.setLineSpacing(dp(4),1);
            subtitle.setPadding(0,0,dp(90),dp(28));
        }
    }

    private int dp(int value) { return panel.dp(value); }

    private void space() { column.addView(new View(home),new LinearLayout.LayoutParams(-1,0,1)); }

    private TextView label(String name, int size, int color) {
        TextView label=new TextView(home);
        label.setText(name);
        label.setTextSize(size);
        label.setTextColor(color);
        label.setTypeface(UiFont.get(home,R.string.font_regular));
        column.addView(label);
        return label;
    }

    void show(int focus) {
        ScrollView scroll=(ScrollView)panel.body.getParent();
        if (scroll.getParent()!=null) ((ViewGroup)scroll.getParent()).removeView(scroll);
        scroll.setBackground(null);
        panel.body.setPadding(0,0,0,0);
        panel.body.setShowDividers(LinearLayout.SHOW_DIVIDER_MIDDLE);
        GradientDrawable divider=panel.shape(0,0,0);
        divider.setSize(dp(5),dp(5));
        panel.body.setDividerDrawable(divider);
        if (step<0) panel.body.setOrientation(LinearLayout.HORIZONTAL);
        for (TextView row:panel.rows) {
            row.setMinHeight(dp(step==3 ? 39 : 43));
            row.setTextSize(16);
            row.setPadding(dp(16),dp(8),dp(16),dp(8));
            row.setBackground(panel.shape(0x15ffffff,12,0x16ffffff));
            row.setOnFocusChangeListener((v,selected) -> {
                row.setBackground(panel.shape(selected ? 0xfff7f7f7 : 0x15ffffff,12,0x16ffffff));
                row.setTextColor(selected ? 0xff0b0b0b : Color.WHITE);
            });
            if (step<0) {
                row.getLayoutParams().width=dp(172);
                row.setGravity(Gravity.CENTER);
                row.setMinHeight(dp(50));
            }
        }
        column.addView(scroll,new LinearLayout.LayoutParams(-1,-2));
        space();
        if (step>=0) preview();
        Dialog dialog=panel.dialog;
        dialog.setContentView(root);
        Window window=dialog.getWindow();
        window.setDimAmount(0);
        window.setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(Color.BLACK));
        window.addFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN);
        dialog.show();
        window.setLayout(-1,-1);
        panel.rows.get(Math.min(focus,panel.rows.size()-1)).requestFocus();
    }

    private void preview() {
        LinearLayout preview=new LinearLayout(home);
        preview.setOrientation(LinearLayout.VERTICAL);
        preview.setGravity(Gravity.END);
        FrameLayout.LayoutParams lp=new FrameLayout.LayoutParams(-2,-2,Gravity.BOTTOM|Gravity.END);
        lp.setMargins(0,0,dp(54),dp(48));
        root.addView(preview,lp);
        if (step==1) {
            TextClock clock=new TextClock(home);
            clock.setTextSize(68);
            clock.setTextColor(Color.WHITE);
            clock.setTypeface(UiFont.get(home,R.string.font_regular));
            clock.setShadowLayer(dp(12),0,dp(2),0x99000000);
            boolean full=ClockFormat.is24(home,Config.load(home).clockFormat);
            clock.setFormat12Hour(full ? "HH:mm" : "h:mm a");
            clock.setFormat24Hour(clock.getFormat12Hour());
            preview.addView(clock);
            int mode=home.controls.prefs.getInt("date",0);
            if (mode!=2) {
                TextClock date=new TextClock(home);
                date.setFormat12Hour(mode==0 ? "EEEE, d MMMM" : "d MMMM");
                date.setFormat24Hour(date.getFormat12Hour());
                date.setTextSize(20);
                date.setTextColor(Color.WHITE);
                date.setShadowLayer(dp(8),0,dp(2),Color.BLACK);
                preview.addView(date);
            }
        }
        if (step==2 || step==3) {
            LinearLayout dock=new LinearLayout(home);
            dock.setBackground(panel.shape(0xb5101010,22,0x50ffffff));
            dock.setPadding(dp(12),dp(12),dp(12),dp(12));
            for (String pkg:home.previewPackages(step==3)) {
                try {
                    ImageView icon=new ImageView(home);
                    icon.setImageDrawable(home.getPackageManager().getApplicationIcon(pkg));
                    icon.setPadding(dp(8),dp(4),dp(8),dp(4));
                    dock.addView(icon,dp(72),dp(64));
                } catch (android.content.pm.PackageManager.NameNotFoundException ignored) { }
            }
            if (dock.getChildCount()>0) preview.addView(dock);
        }
    }
}
