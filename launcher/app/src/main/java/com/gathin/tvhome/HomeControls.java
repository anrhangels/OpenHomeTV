package com.gathin.tvhome;

import android.app.*;
import android.content.*;
import android.content.pm.*;
import android.graphics.Color;
import android.net.Uri;
import android.provider.Settings;
import android.view.*;
import android.widget.*;
import java.util.*;
import java.util.function.IntConsumer;

final class HomeControls {
    private final MainActivity home;
    final SharedPreferences prefs;
    private final boolean ru;
    private final String[] commands;
    private final String[] bindings = {"double","holdHome","back","holdBack","down","gear","menu"};
    private final int[] defaults = {1,2,3,4,5,2,0};
    private final String[] quick;
    private static final String DEFAULT_QUICK = "0,1,2,3,4,5,6,7";
    private Dialog active;

    HomeControls(MainActivity home) {
        this.home = home;
        prefs = home.getSharedPreferences(Config.SETTINGS_NAME,0);
        ru = TvPanel.russian(home);
        commands = ru ? new String[]{"Отключено","Быстрый доступ","Быстрое управление","В начало панели","Заставка","Библиотека","Источники","Настройки OpenHome","Тёмный экран"}
                : new String[]{"Off","Shortcuts","Quick controls","First app","Screensaver","Library","Inputs","OpenHome settings","Dark screen"};
        quick = new String[]{commands[1],"Wi-Fi","Bluetooth",commands[6],commands[8],commands[4],commands[7],
            ru ? "Настройки ТВ" : "TV settings", home.getString(R.string.update_title), ru ? "Обои" : "Wallpaper",commands[5],
            ru ? "Таймер экрана" : "Screen timer",ru ? "Изображение" : "Picture"};
    }

    private void present(TvPanel panel, int focus) {
        close();
        active = panel.dialog;
        panel.show(focus);
    }

    void close() {
        if (active!=null) active.dismiss();
    }

    boolean simple() { return prefs.getBoolean("simple",false); }

    String dateLabel() {
        String[] formats = ru ? new String[]{"День недели и дата","Только дата","Скрыть дату"}
                : new String[]{"Weekday and date","Date only","Hide date"};
        return formats[prefs.getInt("date",0)];
    }

    void cycleDate() {
        prefs.edit().putInt("date",(prefs.getInt("date",0)+1)%3).apply();
        home.recreate();
    }

    void applyDate() {
        TextClock date = home.findViewById(R.id.date);
        if (prefs.getInt("date",0)==1) {
            date.setFormat12Hour("d MMMM");
            date.setFormat24Hour("d MMMM");
        } else if (prefs.getInt("date",0)==2) {
            ((View)date.getParent()).setVisibility(View.GONE);
            home.findViewById(R.id.clockDivider).setVisibility(View.GONE);
        }
    }

    private Map<String,String> installed() {
        Map<String,String> result = new LinkedHashMap<>();
        PackageManager pm = home.getPackageManager();
        for (String category : new String[]{Intent.CATEGORY_LEANBACK_LAUNCHER,Intent.CATEGORY_LAUNCHER}) {
            for (ResolveInfo ri : pm.queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(category),0)) {
                String pkg = ri.activityInfo.packageName;
                if (!ri.activityInfo.exported || pkg.equals(home.getPackageName())) continue;
                result.putIfAbsent(pkg,prefs.getString("name."+pkg,Cards.cleanLabel(ri.loadLabel(pm).toString(),pkg)));
            }
        }
        return result;
    }

    private List<String> list(String key, String fallback) {
        List<String> values = new ArrayList<>(Arrays.asList(prefs.getString(key,fallback).split(",")));
        values.removeAll(Collections.singleton(""));
        return values;
    }

    List<String> pinned() {
        List<String> pins = list("pins","");
        pins.removeIf(pkg -> OpenOnStart.intent(home.getPackageManager(),pkg)==null);
        pins.removeAll(list("hidden",""));
        return pins;
    }

    void appChoices(TvPanel panel, IntConsumer again) {
        List<String> pins = pinned();
        List<String> hidden = list("hidden","");
        installed().forEach((pkg,name) -> {
            if (hidden.contains(pkg)) return;
            int index = panel.rows.size();
            int pos = pins.indexOf(pkg);
            panel.row((pos<0 ? "＋   " : (pos+1)+"    ")+name, () -> {
                toggle(pkg);
                again.accept(index);
            });
        });
    }

    private void toggle(String pkg) {
        List<String> pins = pinned();
        if (!pins.remove(pkg)) {
            if (pins.size()==3) {
                toast(ru ? "Сначала уберите один из трёх ярлыков" : "Remove one shortcut first");
                return;
            }
            pins.add(pkg);
        }
        prefs.edit().putString("pins",String.join(",",pins)).apply();
    }

    void choose(int focus) {
        TvPanel p = new TvPanel(home,commands[1]);
        p.text(ru ? "До трёх приложений в порядке выбора" : "Up to three apps in selection order",15,0xffbfc9d3);
        appChoices(p,this::choose);
        p.row(ru ? "Готово" : "Done", this::switcher);
        present(p,focus);
    }

    void switcher() {
        List<String> pins = pinned();
        if (pins.isEmpty()) { if (!simple()) chooseEmpty(); return; }
        TvPanel panel = new TvPanel(home,commands[1]);
        Map<String,String> names = installed();
        LinearLayout strip = new LinearLayout(home);
        panel.width = 42 + 164*pins.size();
        panel.body.addView(strip);
        for (String pkg : pins) {
            TextView tile = panel.row(names.getOrDefault(pkg,pkg), () -> launch(OpenOnStart.intent(home.getPackageManager(),pkg)));
            panel.body.removeView(tile);
            tile.setGravity(Gravity.CENTER);
            tile.setSingleLine(true);
            tile.setEllipsize(android.text.TextUtils.TruncateAt.END);
            try {
                android.graphics.drawable.Drawable icon = home.getPackageManager().getApplicationIcon(pkg);
                icon.setBounds(0,0,panel.dp(54),panel.dp(54));
                tile.setCompoundDrawables(null,icon,null,null);
                tile.setCompoundDrawablePadding(panel.dp(10));
            } catch (PackageManager.NameNotFoundException ignored) { }
            if (!simple()) tile.setOnLongClickListener(v -> { panel.dialog.dismiss(); choose(0); return true; });
            strip.addView(tile,panel.dp(164),panel.dp(122));
        }
        if (!simple()) panel.row(ru ? "Изменить" : "Edit", () -> choose(0)).setGravity(Gravity.CENTER);
        present(panel,0);
    }

    private void chooseEmpty() {
        TvPanel p = new TvPanel(home,commands[1]);
        p.row(ru ? "Выбрать приложения" : "Choose apps", () -> choose(0));
        present(p,0);
    }

    void toast(String message) { Toast.makeText(home,message,Toast.LENGTH_SHORT).show(); }

    private void launch(Intent intent) {
        try {
            if (intent!=null) { home.startActivity(intent); return; }
        } catch (ActivityNotFoundException | SecurityException ignored) { }
        toast(ru ? "Действие недоступно на этом ТВ" : "Unavailable on this TV");
    }

    int binding(int i) { return prefs.getInt("key."+bindings[i], defaults[i]); }

    void run(int command) {
        switch (command) {
            case 1: switcher(); break;
            case 2: quickPanel(); break;
            case 3: home.firstApp(); break;
            case 4: launch(new Intent(home,ClockActivity.class)); break;
            case 5: if (!simple()) home.onLibraryRequested(); break;
            case 6: home.inputs(); break;
            case 7: settings(); break;
            case 8: dark(); break;
        }
    }

    private void dark() {
        Dialog screen = new Dialog(home,android.R.style.Theme_Black_NoTitleBar_Fullscreen);
        screen.setContentView(new View(home));
        screen.setOnKeyListener((d,k,e) -> { if(e.getAction()==KeyEvent.ACTION_UP) d.dismiss(); return true; });
        screen.show();
        active = screen;
    }

    private String quickTitle(String id, Map<String,String> names) {
        if (id.startsWith("app.")) return names.get(id.substring(4));
        for (int i=0;i<quick.length;i++) if (id.equals(""+i)) return quick[i];
        return null;
    }

    void quickPanel() {
        TvPanel panel = new TvPanel(home,commands[2]);
        Map<String,String> names = installed();
        panel.width = 590;
        int[] icons = {R.drawable.ic_apps, R.drawable.ic_wifi, R.drawable.oh_bluetooth, R.drawable.ic_input,
                R.drawable.oh_dark, R.drawable.oh_clock, R.drawable.ic_home_settings, R.drawable.ic_settings,
                R.drawable.ic_update, R.drawable.ic_picture, R.drawable.ic_apps, R.drawable.oh_clock, R.drawable.ic_livetv};
        List<String> items = list("quick",DEFAULT_QUICK);
        items.removeIf(id -> quickTitle(id,names)==null || simple() && id.equals("10"));
        if (!simple()) items.add("edit");
        else if (!items.contains("6")) items.add("6");
        LinearLayout row=null;
        for (int i=0;i<items.size();i++) {
            if (i%3==0) {
                row=new LinearLayout(home);
                panel.body.addView(row);
            }
            String id=items.get(i);
            boolean edit=id.equals("edit");
            String title=edit ? (ru ? "Изменить" : "Edit") : quickTitle(id,names);
            TextView tile=panel.row(title, () -> {
                if (edit) editQuick(0);
                else action(id);
            });
            panel.body.removeView(tile);
            tile.setGravity(Gravity.CENTER);
            tile.setTextSize(15);
            tile.setMaxLines(2);
            tile.setEllipsize(android.text.TextUtils.TruncateAt.END);
            boolean app=id.startsWith("app.");
            android.graphics.drawable.Drawable icon;
            try {
                icon=app ? home.getPackageManager().getApplicationIcon(id.substring(4))
                        : home.getDrawable(edit ? R.drawable.ic_swap_vert : icons[Integer.parseInt(id)]).mutate();
            } catch (PackageManager.NameNotFoundException e) {
                icon=home.getDrawable(R.drawable.ic_apps).mutate();
            }
            icon.setBounds(0,0,panel.dp(26),panel.dp(26));
            tile.setCompoundDrawables(null,icon,null,null);
            tile.setCompoundDrawablePadding(panel.dp(7));
            tile.setBackground(panel.shape(0x10ffffff,14,0x12ffffff));
            tile.setOnFocusChangeListener((v,focused) -> {
                tile.setBackground(panel.shape(focused ? 0xfff6f7fa : 0x10ffffff,14,0x12ffffff));
                int color=focused ? 0xff101419 : Color.WHITE;
                tile.setTextColor(color);
                if (!app) tile.getCompoundDrawables()[1].setTint(color);
            });
            LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(panel.dp(176),panel.dp(95));
            lp.setMargins(panel.dp(4),panel.dp(4),panel.dp(4),panel.dp(4));
            row.addView(tile,lp);
        }
        present(panel,0);
    }

    private void action(String id) {
        switch (id) {
            case "0": switcher(); break;
            case "1": launch(SystemSettings.intent(home,Settings.ACTION_WIFI_SETTINGS)); break;
            case "2": launch(SystemSettings.intent(home,Settings.ACTION_BLUETOOTH_SETTINGS)); break;
            case "3": home.inputs(); break;
            case "4": dark(); break;
            case "5": run(4); break;
            case "6": settings(); break;
            case "7": launch(SystemSettings.intent(home,Settings.ACTION_SETTINGS)); break;
            case "8": home.checkNow(); break;
            case "9": unlock(home::wallpapers); break;
            case "10": run(5); break;
            case "11": timer(); break;
            case "12": launch(SystemSettings.displayIntent(home)); break;
            default: launch(OpenOnStart.intent(home.getPackageManager(),id.substring(4)));
        }
    }

    private final android.os.Handler handler = new android.os.Handler(android.os.Looper.getMainLooper());
    private final Runnable timeout = this::onTimeout;
    private void onTimeout() { if (home.hasWindowFocus()) dark(); }

    void stopTimer() { handler.removeCallbacks(timeout); }

    private void timer() {
        TvPanel p = new TvPanel(home,quick[11]);
        p.text(ru ? "Затемнить экран, если открыт OpenHome" : "Blank screen while Home is visible",15,0xffcbd3df);
        for (int minutes : new int[]{15,30,60,0}) p.row(minutes==0 ? commands[0] : minutes+" min", () -> {
            stopTimer();
            if (minutes>0) handler.postDelayed(timeout,minutes*60000L);
        });
        present(p,0);
    }

    private void editQuick(int focus) {
        TvPanel panel = new TvPanel(home,commands[2]);
        panel.text(ru ? "ОК — добавить или убрать. ← → меняют порядок." : "OK adds or removes. ← → reorder.",15,0xffcbd3df);
        Map<String,String> names = installed();
        List<String> selected = list("quick",DEFAULT_QUICK);
        selected.removeIf(id -> quickTitle(id,names)==null);
        Set<String> all = new LinkedHashSet<>(selected);
        for (int i=0;i<quick.length;i++) all.add(""+i);
        for (String pkg : names.keySet()) all.add("app."+pkg);
        for (String id : all) {
            int index = selected.indexOf(id);
            TextView row = panel.row((index<0 ? "＋   " : (index+1)+"    ")+quickTitle(id,names), () -> {
                if (!selected.remove(id)) selected.add(id);
                saveQuick(selected,index<0 ? selected.size()-1 : index);
            });
            row.setOnKeyListener((v,k,e) -> {
                if (index<0 || (k!=21 && k!=22)) return false;
                int dest = index+(k==21 ? -1 : 1);
                if (e.getAction()==0 && dest>=0 && dest<selected.size()) {
                    Collections.swap(selected,index,dest);
                    panel.dialog.dismiss();
                    saveQuick(selected,dest);
                }
                return true;
            });
        }
        panel.dialog.setOnCancelListener(d -> quickPanel());
        present(panel,focus);
    }

    private void saveQuick(List<String> selected,int focus) {
        prefs.edit().putString("quick",String.join(",",selected)).apply();
        editQuick(focus);
    }

    void remote(int focus) {
        TvPanel panel = new TvPanel(home,ru ? "Кнопки пульта" : "Remote buttons");
        panel.width = 500;
        String[] labels = ru ? new String[]{"Двойное HOME","Удержание HOME","Назад","Удержание Назад","Вниз","Шестерёнка","Меню"}
            : new String[]{"Double Home","Hold Home","Back","Hold Back","Down","Gear","Menu"};
        panel.text(ru ? "HOME зависит от прошивки ТВ. Удержание шестерёнки открывает настройки." : "Home depends on TV firmware. Hold the gear for settings.",15,0xffcbd3df);
        for (int i=0;i<labels.length;i++) {
            final int at=i;
            panel.row(labels[i]+"    ·    "+commands[binding(i)], () -> {
                TvPanel options = new TvPanel(home,labels[at]);
                for (int j=0;j<commands.length;j++) {
                    final int value=j;
                    options.row(commands[j], () -> {
                        prefs.edit().putInt("key."+bindings[at],value).apply();
                        remote(at);
                    });
                }
                options.dialog.setOnCancelListener(d -> remote(at));
                present(options,binding(at));
            });
        }
        present(panel,focus);
    }

    private void settings() {
        unlock(() -> home.launchSettings());
    }

    void unlock(Runnable done) {
        if (simple() && prefs.contains("lock")) pin(false,done);
        else done.run();
    }

    private void pin(boolean create,Runnable done) {
        EditText text = new EditText(home);
        text.setInputType(android.text.InputType.TYPE_CLASS_NUMBER | android.text.InputType.TYPE_NUMBER_VARIATION_PASSWORD);
        text.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(4)});
        new AlertDialog.Builder(home).setTitle(create ? (ru ? "Задайте PIN из 4 цифр" : "Create a 4-digit PIN") : "PIN")
                .setView(text).setNegativeButton(android.R.string.cancel,null)
                .setPositiveButton(android.R.string.ok,(d,w) -> {
                    String value = text.getText().toString();
                    if (!value.matches("[0-9]{4}")) { toast("PIN · 0000–9999"); return; }
                    String salt = create ? UUID.randomUUID().toString() : prefs.getString("salt","");
                    String digest = pinHash(value,salt);
                    if (create) prefs.edit().putString("salt",salt).putString("lock",digest).apply();
                    if (digest.equals(prefs.getString("lock",""))) done.run();
                    else toast(ru ? "Неверный PIN" : "Incorrect PIN");
                }).show();
    }

    private static String pinHash(String pin, String salt) {
        try {
            java.security.MessageDigest hash = java.security.MessageDigest.getInstance("SHA-256");
            return UpdateApk.hex(hash.digest((salt+pin).getBytes(java.nio.charset.StandardCharsets.UTF_8)));
        } catch (java.security.NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    private String state(String key,boolean fallback) { return prefs.getBoolean(key,fallback) ? "✓   " : "○   "; }

    void fromSettings(int action) {
        switch (action) {
            case 1: remote(0); break;
            case 2: choose(0); break;
            case 3: editQuick(0); break;
            case 4: reset(0); break;
            case 5: reset(5); break;
            case 6: cycleDate(); break;
            case 7: performance(); break;
            case 8: diagnostics(); break;
            case 9: home.backup(false); break;
            case 10: home.backup(true); break;
            default: options(0);
        }
    }

    void options(int focus) {
        TvPanel panel = new TvPanel(home,"OpenHome");
        panel.width=462;
        panel.row(ru ? "Кнопки пульта" : "Remote buttons", () -> remote(0));
        panel.row(commands[1], () -> choose(0));
        panel.row(commands[2], () -> editQuick(0));
        panel.row(ru ? "Повторить настройку" : "Run setup again", () -> reset(0));
        panel.row(ru ? "Пройти обучение" : "Replay tour", () -> reset(5));
        panel.row(dateLabel(),this::cycleDate);
        panel.row(ru ? "Производительность" : "Performance",this::performance);
        toggleRow(panel,"splash",true,ru ? "Анимация запуска" : "Startup animation");
        toggleRow(panel,"wide",true,ru ? "Панель на всю ширину" : "Full-width dock");
        toggleRow(panel,"loop",false,ru ? "Прокрутка по кругу" : "Wrap around");
        toggleRow(panel,"remember",true,ru ? "Сохранять фокус при возврате" : "Keep focus on return");
        panel.row(state("simple",false)+(ru ? "Простой режим" : "Simple mode"), () -> {
            if (simple()) prefs.edit().remove("lock").remove("salt").putBoolean("simple",false).apply();
            else { pin(true, () -> { prefs.edit().putBoolean("simple",true).apply(); home.recreate(); }); return; }
            home.recreate();
        });
        String[] align = ru ? new String[]{"Слева","По центру","Справа"} : new String[]{"Left","Center","Right"};
        panel.row((ru ? "Выравнивание   ·   " : "Alignment   ·   ")+align[prefs.getInt("align",0)], () -> {
            prefs.edit().putInt("align",(prefs.getInt("align",0)+1)%3).apply();
            home.recreate();
        });
        panel.row((ru ? "Задержка автозапуска   ·   " : "Startup delay   ·   ")+prefs.getInt("delay",0)+" s", () -> {
            TvPanel p=new TvPanel(home,ru ? "Задержка автозапуска" : "Startup delay");
            for (int seconds:new int[]{0,5,10,30}) p.row(seconds+" s", () -> prefs.edit().putInt("delay",seconds).apply());
            present(p,0);
        });
        panel.row(ru ? "Скрытые приложения" : "Hidden apps",this::hiddenApps);
        panel.row(ru ? "Диагностика" : "Diagnostics",this::diagnostics);
        panel.row(ru ? "Сохранить настройки" : "Export settings", () -> home.backup(false));
        panel.row(ru ? "Восстановить настройки" : "Import settings", () -> home.backup(true));
        present(panel,focus);
    }

    private void toggleRow(TvPanel panel,String key,boolean fallback,String title) {
        int at=panel.rows.size();
        panel.row(state(key,fallback)+title, () -> {
            prefs.edit().putBoolean(key,!prefs.getBoolean(key,fallback)).apply();
            home.refreshDock();
            options(at);
        });
    }

    private void reset(int step) {
        prefs.edit().remove("startedSetup").putInt("intro",step).apply();
        home.recreate();
    }

    private void performance() {
        TvPanel panel = new TvPanel(home,ru ? "Производительность" : "Performance");
        String[] modes=ru ? new String[]{"Экономичный","Стандартный","Плавный"} : new String[]{"Economy","Standard","Smooth"};
        for (int i=0;i<3;i++) {
            final int mode=i;
            panel.row(modes[i], () -> {
                prefs.edit().putBoolean("animations",mode>0).putBoolean("advanced_effects",mode==2).apply();
                home.recreate();
            });
        }
        present(panel,!prefs.getBoolean("animations",true) ? 0 : prefs.getBoolean("advanced_effects",false) ? 2 : 1);
    }

    private void diagnostics() {
        TvPanel p = new TvPanel(home,ru ? "Диагностика" : "Diagnostics");
        android.util.DisplayMetrics metrics=home.getResources().getDisplayMetrics();
        p.text("OpenHome  " + BuildConfig.VERSION_NAME + "   ·   " + BuildConfig.UPDATE_VARIANT,17,Color.WHITE);
        p.text("Android " + android.os.Build.VERSION.RELEASE + "   ·   API " + android.os.Build.VERSION.SDK_INT,17,Color.WHITE);
        p.text(metrics.widthPixels + " × " + metrics.heightPixels + "   ·   " + metrics.densityDpi + " dpi",17,Color.WHITE);
        p.text(home.getResources().getStringArray(R.array.update_modes)[UpdateSchedule.mode(home)],17,Color.WHITE);
        p.row("OK", () -> options(15));
        present(p,0);
    }

    private void hiddenApps() {
        TvPanel panel=new TvPanel(home,ru ? "Вернуть приложение" : "Restore app");
        List<String> hidden=list("hidden","");
        Map<String,String> labels=installed();
        for (String pkg:hidden) panel.row(labels.getOrDefault(pkg,pkg), () -> {
            hidden.remove(pkg);
            prefs.edit().putString("hidden",String.join(",",hidden)).apply();
            home.recreate();
        });
        panel.row(ru ? "Назад" : "Back", () -> options(14));
        present(panel,0);
    }

    void customize(String pkg,String label) {
        TvPanel p = new TvPanel(home,label);
        p.row((pinned().contains(pkg) ? "−   " : "＋   ")+commands[1], () -> toggle(pkg));
        p.row(ru ? "Переименовать" : "Rename", () -> {
            EditText name = new EditText(home);
            name.setSingleLine();
            name.setText(label);
            name.selectAll();
            new AlertDialog.Builder(home).setTitle(label).setView(name).setPositiveButton(android.R.string.ok,(d,w) -> {
                String value = name.getText().toString().trim();
                prefs.edit().putString("name."+pkg,value.isEmpty() ? null : Cards.cleanLabel(value,pkg)).apply();
                home.recreate();
            }).setNegativeButton(android.R.string.cancel,null).show();
        });
        String key = "icon."+pkg;
        p.row(state(key,false)+(ru ? "Значок вместо баннера" : "Show icon instead of banner"), () -> {
            prefs.edit().putBoolean(key,!prefs.getBoolean(key,false)).apply();
            home.recreate();
        });
        p.row(ru ? "Скрыть из панели и библиотеки" : "Hide from dock and library", () -> {
            List<String> hidden=list("hidden","");
            hidden.add(pkg);
            prefs.edit().putString("hidden",String.join(",",hidden)).apply();
            home.recreate();
        });
        try {
            if ((home.getPackageManager().getApplicationInfo(pkg,0).flags & ApplicationInfo.FLAG_SYSTEM)==0) {
                p.row(ru ? "Удалить приложение" : "Uninstall", () -> launch(new Intent(Intent.ACTION_DELETE,Uri.parse("package:"+pkg))));
            }
        } catch (PackageManager.NameNotFoundException ignored) { }
        present(p,0);
    }
}
