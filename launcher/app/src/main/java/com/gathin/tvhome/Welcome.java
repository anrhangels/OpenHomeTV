package com.gathin.tvhome;

import android.animation.ValueAnimator;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.view.*;
import android.widget.*;
import java.io.File;
import java.util.*;

final class Welcome {
    private static boolean cold = true;
    private final MainActivity home;
    private final SharedPreferences prefs;
    private final AppAdapter apps;
    private final boolean ru;
    private final Config config;
    private int step;
    private int lesson;
    private TvPanel current;

    Welcome(MainActivity home, Config config, AppAdapter apps) {
        this.home = home;
        this.config = config;
        this.apps = apps;
        prefs = home.getSharedPreferences(Config.SETTINGS_NAME, 0);
        ru = TvPanel.russian(home);
        step = prefs.getInt("intro", 0);
        if (step==2 || step==3) step=4;
    }

    boolean active() { return step < 6; }

    void start(FrameLayout root) {
        boolean animate = cold && prefs.getBoolean("splash", true) && config.animations
                && !config.reducedMotion && ValueAnimator.areAnimatorsEnabled();
        cold = false;
        if (!animate) {
            root.post(this::resume);
            return;
        }
        FrameLayout screen = new FrameLayout(home);
        screen.setBackgroundColor(Color.BLACK);
        LinearLayout brand = new LinearLayout(home);
        brand.setGravity(Gravity.CENTER);
        ImageView mark = new ImageView(home);
        mark.setImageResource(R.drawable.open_mark);
        brand.addView(mark);
        TextView name = new TextView(home);
        name.setText(R.string.app_name);
        name.setTextSize(46);
        name.setTypeface(android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL));
        name.setTextColor(0xfff4f4f4);
        name.setPadding((int)(18 * home.getResources().getDisplayMetrics().density),0,0,0);
        brand.addView(name);
        brand.setAlpha(0);
        screen.addView(brand, -1, -1);
        root.addView(screen, -1, -1);
        screen.setTranslationZ(100);
        brand.animate().alpha(1).setDuration(380).setInterpolator(new android.view.animation.DecelerateInterpolator())
                .withEndAction(() -> screen.postDelayed(() -> {
                    root.removeView(screen);
                    resume();
                }, 320)).start();
    }

    private void resume() {
        if (home.isDestroyed() || home.isFinishing()) return;
        if (step==0 && !prefs.getBoolean("startedSetup",false)) {
            TvPanel panel=new TvPanel(home,"");
            current=panel;
            SetupScreen intro=new SetupScreen(home,panel,-1,ru ? "Добро пожаловать" : "Welcome");
            panel.row(ru ? "Настроить   →" : "Set up   →", () -> {
                prefs.edit().putBoolean("startedSetup",true).apply();
                setup(0);
            });
            panel.row(ru ? "Пропустить" : "Skip", () -> go(6));
            panel.dialog.setOnCancelListener(d -> go(6));
            intro.show(0);
        } else if (step < 5) setup(0);
        else if (step == 5) guide();
    }

    void close() {
        if (current != null) current.dialog.dismiss();
    }

    private void go(int next) {
        step = next;
        prefs.edit().putInt("intro", next).apply();
        if (next==6) home.completedSetup();
        resume();
    }

    private void setup(int focus) {
        String[] titles = ru ? new String[]{"Обои","Формат времени","Обновления"}
                : new String[]{"Wallpaper","Time format","Updates"};
        TvPanel panel = new TvPanel(home, "");
        current = panel;
        SetupScreen screen = new SetupScreen(home,panel,step,titles[step==4 ? 2 : step]);
        if (step == 0) {
            List<File> files = WallpaperRotation.images(new File(BundledTheme.resolve(home), "wallpapers"));
            String selected = prefs.getString(Config.WALLPAPER_CHOICE_KEY, null);
            String shown = selected == null ? home.getSharedPreferences("wallpaper_rotation",0)
                    .getString("image",BundledTheme.FIRST) : selected;
            int index = 0;
            for (int i=0; i<files.size(); i++) if (files.get(i).getName().equals(shown)) index=i;
            panel.text(ru ? "Выберите фон стрелками ← →" : "Choose a picture with ← →", 15, 0xffbec8d2);
            if (!files.isEmpty()) {
                final int at = index;
                String label = files.get(at).getName().replaceFirst("^[0-9]+-", "").replaceFirst("[.][^.]+$", "").replace('-', ' ');
                label = Character.toUpperCase(label.charAt(0))+label.substring(1);
                TextView pick = panel.row("‹    " + label + "    ›", () -> change(files, at));
                pick.setOnKeyListener((v,key,e) -> {
                    if (key != 21 && key != 22) return false;
                    if (e.getAction()==0 && e.getRepeatCount()==0) {
                        panel.dialog.dismiss();
                        change(files, at + (key==21 ? -1 : 1));
                    }
                    return true;
                });
            }
        } else if (step == 1) {
            for (String mode : new String[]{"24","12"}) {
                panel.row((ClockFormat.is24(home,config.clockFormat)==mode.equals("24") ? "✓  " : "") + mode + (ru ? " ч" : " hour"), () -> {
                    prefs.edit().putString(Config.CLOCK_FORMAT_KEY,mode).apply();
                    home.recreate();
                });
            }
        } else {
            panel.text(ru ? "Только стабильные версии OpenHome. Установку подтверждаете вы." : "Stable OpenHome releases. You confirm each installation.",15,0xffbec8d2);
            String[] modes = home.getResources().getStringArray(R.array.update_modes);
            for (int i : new int[]{0,UpdateSchedule.mode(home)==3 ? 3 : 2}) {
                panel.row((UpdateSchedule.mode(home)==i ? "✓  " : "") + modes[i], () -> {
                    prefs.edit().putInt(UpdatePolicy.KEY,i).apply();
                    UpdateSchedule.sync(home);
                    setup(i==0 ? 0 : 1);
                });
            }

        }
        panel.row(step==4 ? (ru ? "К обучению   →" : "Start tour   →") : (ru ? "Далее   →" : "Next   →"), () -> go(step==1 ? 4 : step+1));
        panel.dialog.setOnCancelListener(d -> {
            if (step==0) prefs.edit().remove("startedSetup").apply();
            go(step==4 ? 1 : Math.max(0,step-1));
        });
        screen.show(focus);
    }

    private void change(List<File> files, int index) {
        prefs.edit().putString(Config.WALLPAPER_CHOICE_KEY, files==null ? "none" : files.get(Math.floorMod(index,files.size())).getName()).apply();
        home.recreate();
    }

    private void guide() {
        String[] tips = ru ? new String[]{"← →   Выберите приложение","Удерживайте ОК для перемещения и настройки плитки","↓ ↓   Дважды нажмите вниз в нижнем ряду, чтобы открыть библиотеку","↑   Перейдите к источникам и настройкам"}
            : new String[]{"← →   Select an app","Hold OK to move or customize a tile","↓ ↓   Press Down twice on the bottom row to open the library","↑   Reach inputs and settings"};
        TvPanel panel = new TvPanel(home, (ru ? "Управление" : "Remote tour") + "    " + (lesson+1) + " / " + tips.length);
        current = panel;
        panel.gravity = lesson==3 ? Gravity.BOTTOM : Gravity.CENTER;
        panel.text(tips[lesson],18,Color.WHITE);
        panel.row(ru ? "Попробовать" : "Try it", () -> practice());
        panel.row(lesson==3 ? (ru ? "Готово" : "Done") : (ru ? "Далее" : "Next"), this::advance);
        panel.row(ru ? "Завершить обучение" : "End tour", () -> go(6));
        panel.dialog.setOnCancelListener(d -> go(6));
        panel.show(0);
    }

    private void practice() {
        home.practice(lesson, this::advance);
    }

    private void advance() {
        if (++lesson==4) go(6);
        else guide();
    }
}
