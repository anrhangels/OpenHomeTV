package com.gathin.tvhome;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.os.Bundle;
import android.provider.Settings;
import android.view.View;
import android.widget.TextView;
import android.widget.LinearLayout;
import android.widget.Toast;

import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Remote-friendly settings owned by the launcher; system settings stay one row away. */
public final class LauncherSettingsActivity extends Activity {
    @Override
    protected void attachBaseContext(android.content.Context base) {
        super.attachBaseContext(LauncherLocale.wrap(base));   // locale
    }

    static final String EXTRA_REORDER = "com.gathin.tvhome.extra.REORDER_FROM_SETTINGS";
    private SharedPreferences choices;
    private final TextView[] columnChoices = new TextView[4];
    private final TextView[] rowChoices = new TextView[4];
    private static final int[] DOCK_OPACITIES = {100, 70, 50, 40, 30};
    private final TextView[] dockChoices = new TextView[DOCK_OPACITIES.length];
    private static final String[] CLOCK_FORMATS = {"system", "12", "24"};
    private final TextView[] clockChoices = new TextView[CLOCK_FORMATS.length];
    private TextView wallpaperChoice;
    private TextView animationsChoice;
    private TextView advancedChoice;
    private TextView followThemeChoice;
    private TextView openOnStartChoice;
    private int columns;
    private int rowsBelowDock;
    private int dockOpacity;
    private String clockFormat;
    private boolean animations;
    private boolean advancedEffects;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        setContentView(R.layout.activity_launcher_settings);
        choices = getSharedPreferences(Config.SETTINGS_NAME, MODE_PRIVATE);
        findViewById(R.id.openOptions).setOnClickListener(v -> {
            setResult(RESULT_OK,new Intent().putExtra("options",true));
            finish();
        });
        TextView mode = findViewById(R.id.updateMode);
        String[] modes = getResources().getStringArray(R.array.update_modes);
        mode.setText(getString(R.string.update_mode, modes[UpdateSchedule.mode(this)]));
        mode.setOnClickListener(v -> new AlertDialog.Builder(this)
                .setTitle(R.string.update_title)
                .setSingleChoiceItems(new String[]{modes[0],modes[2],modes[3]}, Math.max(0,UpdateSchedule.mode(this)-1), (dialog, item) -> {
                    int index=item==0 ? 0 : item+1;
                    choices.edit().putInt(UpdatePolicy.KEY, index).apply();
                    UpdateSchedule.sync(this);
                    mode.setText(getString(R.string.update_mode, modes[index]));
                    dialog.dismiss();
                }).setNegativeButton(android.R.string.cancel, null).show());
        findViewById(R.id.checkUpdates).setOnClickListener(v -> {
            UpdateUi.requestCheck(this);
            finish();
        });
        Config config = Config.load(this);
        View reorderChoice = findViewById(R.id.reorderChoice);
        reorderChoice.setVisibility(choices.getBoolean("simple",false) ? View.GONE : View.VISIBLE);
        reorderChoice.setOnClickListener(v -> {
            setResult(RESULT_OK, new Intent().putExtra(EXTRA_REORDER, true));
            finish();
        });
        columns = config.columns;
        rowsBelowDock = config.rowsBelowDock;
        dockOpacity = config.dockOpacity;
        clockFormat = config.clockFormat;
        animations = config.animations;
        advancedEffects = config.animations && config.advancedEffects;

        int[] ids = {R.id.columns4, R.id.columns5, R.id.columns6, R.id.columns7};
        for (int i = 0; i < ids.length; i++) {
            final int value = i + 4;
            columnChoices[i] = findViewById(ids[i]);
            columnChoices[i].setOnClickListener(v -> {
                if (columns == value) return;
                columns = value;
                choices.edit().putInt("columns", value).apply();
                changed();
                refresh();
            });
        }
        int[] rowIds = {R.id.rows0, R.id.rows1, R.id.rows2, R.id.rows3};
        for (int i = 0; i < rowIds.length; i++) {
            final int value = i;
            rowChoices[i] = findViewById(rowIds[i]);
            rowChoices[i].setOnClickListener(v -> {
                if (rowsBelowDock == value) return;
                rowsBelowDock = value;
                choices.edit().putInt(Config.ROWS_BELOW_DOCK_KEY, value).apply();
                changed();
                refresh();
            });
        }
        int[] dockIds = {R.id.dock100, R.id.dock70, R.id.dock50, R.id.dock40, R.id.dock30};
        for (int i = 0; i < dockIds.length; i++) {
            final int value = DOCK_OPACITIES[i];
            dockChoices[i] = findViewById(dockIds[i]);
            dockChoices[i].setOnClickListener(v -> {
                if (dockOpacity == value) return;
                dockOpacity = value;
                choices.edit().putInt(Config.DOCK_OPACITY_KEY, value).apply();
                changed();
                refresh();
            });
        }
        int[] clockIds = {R.id.clockSystem, R.id.clock12, R.id.clock24};
        for (int i = 0; i < clockIds.length; i++) {
            final String value = CLOCK_FORMATS[i];
            clockChoices[i] = findViewById(clockIds[i]);
            clockChoices[i].setOnClickListener(v -> {
                if (value.equals(clockFormat)) return;
                clockFormat = value;
                choices.edit().putString(Config.CLOCK_FORMAT_KEY, value).apply();
                changed();
                refresh();
            });
        }
        // Mirror text alignment without globally opting the launcher into RTL. Numeric rows
        // still need explicit ordering in Android's no-supportsRtl compatibility mode.
        if (getResources().getBoolean(R.bool.rtl_menu_bar))
            findViewById(android.R.id.content).setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        if (getResources().getBoolean(R.bool.rtl_app_grid)) {
            reverseRow(columnChoices);
            reverseRow(rowChoices);
            reverseRow(dockChoices);
            reverseRow(clockChoices);
        }
        wallpaperChoice = findViewById(R.id.wallpaperChoice);
        wallpaperChoice.setOnClickListener(v -> showWallpaperPicker());
        if (getIntent().getBooleanExtra("wallpaper",false)) showWallpaperPicker();
        animationsChoice = findViewById(R.id.animationsChoice);
        animationsChoice.setOnClickListener(v -> {
            animations = !animations;
            if (!animations) advancedEffects = false;
            choices.edit().putBoolean("animations", animations)
                    .putBoolean("advanced_effects", advancedEffects).apply();
            changed();
            refresh();
        });
        advancedChoice = findViewById(R.id.advancedChoice);
        advancedChoice.setOnClickListener(v -> {
            if (advancedEffects) {
                setAdvanced(false);
            } else {
                new AlertDialog.Builder(this)
                        .setTitle(R.string.advanced_effects)
                        .setMessage(R.string.advanced_effects_warning)
                        .setPositiveButton(R.string.enable, (dialog, which) -> setAdvanced(true))
                        .setNegativeButton(android.R.string.cancel, null)
                        .show();
            }
        });
        openOnStartChoice = findViewById(R.id.openOnStartChoice);
        if (config.openOnStartChoice) {
            openOnStartChoice.setVisibility(View.VISIBLE);
            openOnStartChoice.setOnClickListener(v -> showOpenOnStartPicker());
        }
        followThemeChoice = findViewById(R.id.followThemeChoice);
        followThemeChoice.setOnClickListener(v -> {
            if (!hasOnTvChoices()) return;
            choices.edit().remove("columns").remove(Config.ROWS_BELOW_DOCK_KEY).remove("animations")
                    .remove("advanced_effects").remove(Config.WALLPAPER_CHOICE_KEY)
                    .remove(Config.DOCK_OPACITY_KEY).remove(Config.CLOCK_FORMAT_KEY).remove(OpenOnStart.KEY).commit();
            Config current = Config.load(this);
            columns = current.columns;
            rowsBelowDock = current.rowsBelowDock;
            dockOpacity = current.dockOpacity;
            clockFormat = current.clockFormat;
            animations = current.animations;
            advancedEffects = current.animations && current.advancedEffects;
            changed();
            refresh();
        });
        findViewById(R.id.defaultHomeChoice).setOnClickListener(v ->
                open(new Intent(this, HomeSettingsActivity.class)));
        findViewById(R.id.tvSettingsChoice).setOnClickListener(v ->
                open(SystemSettings.intent(this, Settings.ACTION_SETTINGS)));
        refresh();
        initSections(state);
    }

    private int page;
    private Config previewConfig;

    // FocusFinder can jump diagonally across the help text into the section rail.
    private boolean moveWithinSection(View current, boolean down) {
        android.view.ViewGroup group=findViewById(groups[page]);
        ArrayList<View> buttons=group.getFocusables(View.FOCUS_FORWARD);
        if (!buttons.contains(current)) return false;
        android.graphics.Rect origin=new android.graphics.Rect();
        current.getDrawingRect(origin);
        group.offsetDescendantRectToMyCoords(current,origin);
        android.graphics.Rect bounds=new android.graphics.Rect();
        View best=null;
        int distance=Integer.MAX_VALUE, lateral=Integer.MAX_VALUE;
        for (View candidate:buttons) {
            if (candidate==current || !candidate.isEnabled() || !candidate.isShown()) continue;
            candidate.getDrawingRect(bounds);
            group.offsetDescendantRectToMyCoords(candidate,bounds);
            int dy=down ? bounds.top-origin.bottom : origin.top-bounds.bottom;
            int dx=Math.abs(bounds.centerX()-origin.centerX());
            if (dy>=0 && (dy<distance || (dy==distance && dx<lateral))) {
                best=candidate;
                distance=dy;
                lateral=dx;
            }
        }
        if (best!=null) best.requestFocus();
        return true;
    }
    private final int[] groups={R.id.section0,R.id.section1,R.id.section2,R.id.section3,
            R.id.section4,R.id.section5,R.id.section6};
    private final TextView[] navigation=new TextView[groups.length];
    private String[] hints;

    @Override protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        out.putInt("section",page);
    }

    private void initSections(Bundle state) {
        boolean ru=TvPanel.russian(this);
        String[] names=ru ? new String[]{"Оформление","Главный экран","Часы и дата","Анимации","Управление","Обновления","Система"}
                : new String[]{"Appearance","Home screen","Clock and date","Motion","Controls","Updates","System"};
        hints=ru ? new String[]{"При нуле дополнительных рядов приложения прокручиваются по горизонтали.",
                "Удерживайте ОК на приложении, чтобы переместить его или изменить значок.",
                "Выберите формат часов для главного экрана и заставки.",
                "Для медленных телевизоров можно отключить дополнительные эффекты.",
                "Нажмите на шестерёнку для быстрого управления. Удерживайте ОК на ней, чтобы открыть настройки.",
                "OpenHome предлагает только стабильные версии. Установку подтверждаете вы.",
                "Здесь открываются системные меню Android TV."}
            : new String[]{"With zero extra rows, apps scroll horizontally.","Hold OK on a tile to move or edit it.",
                "Choose the time format for Home and the screensaver.","Turn off extra effects for slower TVs.",
                "Press the gear for quick controls. Hold OK for full settings.","Stable versions only. You confirm each installation.",
                "Open system menus on Android TV."};
        ((TextView)findViewById(R.id.versionLabel)).setText("v"+BuildConfig.VERSION_NAME);
        ((TextView)findViewById(R.id.previewLabel)).setText(ru ? "Предпросмотр" : "Preview");
        LinearLayout nav=findViewById(R.id.settingsNavigation);
        for (int i=0;i<groups.length;i++) {
            final int section=i;
            TextView item=new TextView(this);
            item.setId(View.generateViewId());
            item.setText(names[i]);
            item.setTextSize(16);
            item.setTextColor(getColorStateList(R.color.oh_text));
            item.setBackgroundResource(R.drawable.settings_choice_bg);
            item.setGravity(android.view.Gravity.CENTER_VERTICAL);
            item.setPadding(dp(13),0,0,0);
            item.setFocusable(true);
            item.setOnFocusChangeListener((v,focused) -> { if (focused) section(section); });
            item.setOnClickListener(v -> {
                View first=findViewById(item.getNextFocusRightId());
                if (first!=null) first.requestFocus();
            });
            LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,dp(45));
            lp.bottomMargin=dp(6);
            nav.addView(item,lp);
            navigation[i]=item;
        }
        addControl(4,ru ? "Кнопки пульта" : "Remote buttons",1);
        addControl(4,ru ? "Изменить быстрое управление" : "Edit quick controls",3);
        addControl(4,ru ? "Повторить настройку" : "Run setup again",4);
        addControl(4,ru ? "Пройти обучение" : "Replay tour",5);
        addControl(2,ru ? "Отображение даты" : "Date display",6);
        addControl(3,ru ? "Производительность" : "Performance",7);
        addControl(6,ru ? "Диагностика" : "Diagnostics",8);
        addControl(6,ru ? "Сохранить настройки" : "Export settings",9);
        addControl(6,ru ? "Восстановить настройки" : "Import settings",10);
        int initial=state==null ? 0 : state.getInt("section");
        section(initial);
        navigation[initial].requestFocus();
    }

    private int dp(int value) { return Math.round(value*getResources().getDisplayMetrics().density); }

    private void addControl(int group,String label,int action) {
        LinearLayout parent=findViewById(groups[group]);
        TextView row=new TextView(this);
        row.setText(label);
        row.setTextSize(16);
        row.setBackgroundResource(R.drawable.settings_choice_bg);
        row.setTextColor(getColorStateList(R.color.oh_text));
        row.setPadding(dp(18),0,dp(12),0);
        row.setGravity(android.view.Gravity.CENTER_VERTICAL);
        row.setFocusable(true);
        row.setOnClickListener(v -> {
            setResult(RESULT_OK,new Intent().putExtra("openAction",action));
            finish();
        });
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,dp(48));
        lp.topMargin=dp(10);
        parent.addView(row,lp);
    }

    private void section(int index) {
        page=index;
        for (int i=0;i<groups.length;i++) {
            navigation[i].setSelected(i==index);
            findViewById(groups[i]).setVisibility(i==index ? View.VISIBLE : View.GONE);
        }
        ((TextView)findViewById(R.id.sectionTitle)).setText(navigation[index].getText());
        ((TextView)findViewById(R.id.previewHint)).setText(hints[index]);
        if (previewConfig==null) previewConfig=Config.load(this);
        ((SettingsPreview)findViewById(R.id.settingsPreview)).update(previewConfig,page);
        android.widget.ScrollView scroll=findViewById(R.id.settingsScroll);
        scroll.scrollTo(0,0);
        ArrayList<View> buttons=findViewById(groups[index]).getFocusables(View.FOCUS_FORWARD);
        if (!buttons.isEmpty()) {
            View first=buttons.get(0);
            if (first.getId()==View.NO_ID) first.setId(View.generateViewId());
            navigation[index].setNextFocusRightId(first.getId());
        }
    }

    @Override public boolean dispatchKeyEvent(android.view.KeyEvent event) {
        if (event.getAction()==android.view.KeyEvent.ACTION_DOWN && getCurrentFocus()==navigation[page]) {
            int key=event.getKeyCode();
            if (key==android.view.KeyEvent.KEYCODE_DPAD_RIGHT) {
                navigation[page].performClick();
                return true;
            }
            if (key==android.view.KeyEvent.KEYCODE_DPAD_UP || key==android.view.KeyEvent.KEYCODE_DPAD_DOWN) {
                int next=page+(key==android.view.KeyEvent.KEYCODE_DPAD_UP ? -1 : 1);
                if (next>=0 && next<navigation.length) navigation[next].requestFocus();
                return true;
            }
        }
        if (event.getAction()==android.view.KeyEvent.ACTION_DOWN && event.getKeyCode()==android.view.KeyEvent.KEYCODE_DPAD_LEFT
                && getCurrentFocus()!=null && getCurrentFocus()!=navigation[page]) {
            View focused=getCurrentFocus();
            if (!(focused.getParent() instanceof LinearLayout) ||
                    ((LinearLayout)focused.getParent()).getOrientation()!=LinearLayout.HORIZONTAL ||
                    ((LinearLayout)focused.getParent()).indexOfChild(focused)==0) {
                navigation[page].requestFocus();
                return true;
            }
        }
        int direction=event.getKeyCode();
        if (event.getAction()==android.view.KeyEvent.ACTION_DOWN && getCurrentFocus()!=null
                && (direction==android.view.KeyEvent.KEYCODE_DPAD_UP || direction==android.view.KeyEvent.KEYCODE_DPAD_DOWN)
                && moveWithinSection(getCurrentFocus(),direction==android.view.KeyEvent.KEYCODE_DPAD_DOWN)) return true;
        return super.dispatchKeyEvent(event);
    }

    private void reverseRow(TextView[] views) {
        LinearLayout row = (LinearLayout) views[0].getParent();
        row.removeAllViews();
        for (int i = views.length - 1; i >= 0; i--) row.addView(views[i]);
    }

    private void showWallpaperPicker() {
        File dir = BundledTheme.resolve(this);
        List<File> images = new java.util.ArrayList<>(WallpaperRotation.images(
                dir == null ? null : new File(dir, "wallpapers")));
        // A theme with a single wallpaper.jpg offers that picture too (Config maps the choice back to it).
        File single = dir == null ? null : new File(dir, Config.WALLPAPER_NAME);
        if (single != null && single.isFile()) images.add(0, single);
        String[] labels = new String[images.size() + 1];
        for (int i = 0; i < images.size(); i++) labels[i] = images.get(i).getName();
        labels[images.size()] = getString(R.string.wallpaper_none);
        String current = choices.getString(Config.WALLPAPER_CHOICE_KEY, null);
        int checked = "none".equals(current) ? images.size()
                : indexOf(images, current);
        new AlertDialog.Builder(this)
                .setTitle(R.string.wallpaper_label)
                .setSingleChoiceItems(labels, checked, (dialog, which) -> {
                    dialog.dismiss();
                    if (which == images.size()) {
                        choices.edit().putString(Config.WALLPAPER_CHOICE_KEY, "none").apply();
                    } else {
                        choices.edit().putString(Config.WALLPAPER_CHOICE_KEY,
                                images.get(which).getName()).apply();
                    }
                    changed();
                    Toast.makeText(this, R.string.wallpaper_applied, Toast.LENGTH_SHORT).show();
                    refresh();
                })
                .setNeutralButton(R.string.wallpaper_theme_default, (dialog, which) -> {
                    choices.edit().remove(Config.WALLPAPER_CHOICE_KEY).apply();
                    changed();
                    refresh();
                })
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }

    /** Off, then every app with a TV entry point by name. Saved at once; it is read on the next boot. */
    private void showOpenOnStartPicker() {
        PackageManager pm = getPackageManager();
        List<String[]> apps = new ArrayList<>();
        Intent tv = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LEANBACK_LAUNCHER);
        for (ResolveInfo r : pm.queryIntentActivities(tv, 0)) {
            String pkg = r.activityInfo.packageName;
            if (pkg.equals(getPackageName())) continue;
            boolean seen = false;
            for (String[] a : apps) seen |= a[1].equals(pkg);
            if (!seen) apps.add(new String[]{r.loadLabel(pm).toString(), pkg});
        }
        Collections.sort(apps, (a, b) -> a[0].compareToIgnoreCase(b[0]));
        String[] labels = new String[apps.size() + 1];
        labels[0] = getString(R.string.off);
        String current = choices.getString(OpenOnStart.KEY, "");
        int checked = 0;
        for (int i = 0; i < apps.size(); i++) {
            labels[i + 1] = apps.get(i)[0];
            if (apps.get(i)[1].equals(current)) checked = i + 1;
        }
        new AlertDialog.Builder(this)
                .setTitle(R.string.open_on_start_label)
                .setSingleChoiceItems(labels, checked, (dialog, which) -> {
                    dialog.dismiss();
                    if (which == 0) choices.edit().remove(OpenOnStart.KEY).apply();
                    else {
                        OpenOnStart.skipThisBoot(this);
                        choices.edit().putString(OpenOnStart.KEY, apps.get(which - 1)[1]).apply();
                    }
                    refresh();
                })
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }

    /** The picked app's name, its package when it is gone, or Off. */
    private String openOnStartLabel() {
        String pkg = choices.getString(OpenOnStart.KEY, "");
        if (pkg.isEmpty()) return getString(R.string.off);
        try {
            PackageManager pm = getPackageManager();
            return pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString();
        } catch (PackageManager.NameNotFoundException e) {
            return pkg;
        }
    }

    private static int indexOf(List<File> images, String name) {
        if (name == null) return -1;
        for (int i = 0; i < images.size(); i++) {
            if (images.get(i).getName().equals(name)) return i;
        }
        return -1;
    }

    /**
     * A choice was saved. Home rebuilds when it next resumes because the change count moved, whether these
     * settings are left with Back or with the remote's Home button (which cancels the activity result).
     */
    private void changed() {
        setResult(RESULT_OK);
        choices.edit().putLong(Config.SETTINGS_REVISION_KEY,
                choices.getLong(Config.SETTINGS_REVISION_KEY, 0) + 1).apply();
    }

    private void setAdvanced(boolean enabled) {
        advancedEffects = enabled;
        choices.edit().putBoolean("advanced_effects", enabled).apply();
        changed();
        refresh();
    }

    private void refresh() {
        if (hints!=null) {
            previewConfig=Config.load(this);
            ((SettingsPreview)findViewById(R.id.settingsPreview)).update(previewConfig,page);
        }
        for (int i = 0; i < columnChoices.length; i++) {
            columnChoices[i].setSelected(columns == i + 4);
        }
        for (int i = 0; i < rowChoices.length; i++) {
            rowChoices[i].setSelected(rowsBelowDock == i);
        }
        for (int i = 0; i < dockChoices.length; i++) {
            dockChoices[i].setSelected(dockOpacity == DOCK_OPACITIES[i]);
        }
        for (int i = 0; i < clockChoices.length; i++) {
            clockChoices[i].setSelected(CLOCK_FORMATS[i].equals(clockFormat));
        }
        animationsChoice.setText(getString(R.string.animations_state,
                getString(animations ? R.string.on : R.string.off)));
        advancedChoice.setText(getString(R.string.advanced_effects_state,
                getString(advancedEffects ? R.string.on : R.string.off)));
        advancedChoice.setEnabled(animations);
        advancedChoice.setAlpha(animations ? 1f : 0.5f);
        String wallpaperCurrent = choices.getString(Config.WALLPAPER_CHOICE_KEY, null);
        wallpaperChoice.setText(getString(R.string.wallpaper_state,
                "none".equals(wallpaperCurrent) ? getString(R.string.wallpaper_none)
                        : wallpaperCurrent != null ? wallpaperCurrent.replaceFirst("^[0-9]+-", "").replaceFirst("[.][^.]+$", "").replace('-', ' ')
                        : getString(R.string.wallpaper_theme_default)));
        openOnStartChoice.setText(getString(R.string.open_on_start_state, openOnStartLabel()));
        followThemeChoice.setSelected(!hasOnTvChoices());
    }

    private boolean hasOnTvChoices() {
        return choices.contains("columns") || choices.contains(Config.ROWS_BELOW_DOCK_KEY)
                || choices.contains("animations") || choices.contains("advanced_effects")
                || choices.contains(Config.WALLPAPER_CHOICE_KEY) || choices.contains(Config.DOCK_OPACITY_KEY)
                || choices.contains(Config.CLOCK_FORMAT_KEY) || choices.contains(OpenOnStart.KEY);
    }

    private void open(Intent intent) {
        try {
            startActivity(intent);
        } catch (ActivityNotFoundException | SecurityException e) {
            Toast.makeText(this, R.string.not_available, Toast.LENGTH_LONG).show();
        }
    }
}
