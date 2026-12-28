package com.gathin.tvhome;

import android.content.SharedPreferences;
import android.net.Uri;
import org.json.JSONObject;
import java.io.*;
import java.util.*;
import java.nio.charset.StandardCharsets;

final class SettingsFile {
    private static final Set<String> FLAGS = new HashSet<>(Arrays.asList(
            "wide","loop","remember","splash","animations","advanced_effects"));
    private static final Set<String> TEXT = new HashSet<>(Arrays.asList(
            "quick","pins","hidden",Config.WALLPAPER_CHOICE_KEY,Config.CLOCK_FORMAT_KEY,OpenOnStart.KEY));

    static void local(MainActivity home,boolean restore) {
        File file = new File(home.getExternalFilesDir(null),"OpenHome.json");
        boolean ru=TvPanel.russian(home);
        new android.app.AlertDialog.Builder(home).setTitle(restore ? (ru ? "Восстановить настройки?" : "Restore settings?")
                : (ru ? "Сохранить настройки?" : "Save settings?"))
                .setMessage(file.getAbsolutePath()).setNegativeButton(android.R.string.cancel,null)
                .setPositiveButton(android.R.string.ok,(d,w) -> transfer(home,Uri.fromFile(file),restore)).show();
    }

    private static boolean allowed(String key,Object value) {
        if (FLAGS.contains(key) || key.startsWith("icon.")) return value instanceof Boolean;
        if (TEXT.contains(key) || key.startsWith("name.")) {
            if (!(value instanceof String) || value.toString().length()>8192) return false;
            if (key.equals("pins") && value.toString().split(",").length>3) return false;
            return !key.equals(Config.CLOCK_FORMAT_KEY) || value.toString().matches("12|24|system");
        }
        if (!(value instanceof Integer)) return false;
        int n=(int)value;
        if (key.equals("columns")) return n>=4 && n<=7;
        if (key.equals(Config.DOCK_OPACITY_KEY)) return n>=30 && n<=100;
        if (key.equals(Config.ROWS_BELOW_DOCK_KEY)) return n>=0 && n<=3;
        if (key.equals("delay")) return n==0 || n==5 || n==10 || n==30;
        if (key.equals("date") || key.equals("align")) return n>=0 && n<=2;
        return key.startsWith("key.") && n>=0 && n<=8;
    }

    static void transfer(MainActivity home,Uri uri,boolean restore) {
        SharedPreferences prefs=home.controls.prefs;
        boolean ru=TvPanel.russian(home);
        new Thread(() -> {
            try {
                if (restore) {
                    ByteArrayOutputStream data=new ByteArrayOutputStream();
                    try (InputStream input=home.getContentResolver().openInputStream(uri)) {
                        byte[] bytes=new byte[4096];
                        int n;
                        while ((n=input.read(bytes))!=-1) {
                            if (data.size()+n>262144) throw new IOException();
                            data.write(bytes,0,n);
                        }
                    }
                    JSONObject json=new JSONObject(data.toString("UTF-8"));
                    if (json.getInt("OpenHome")!=1) throw new IOException();
                    JSONObject settings=json.getJSONObject("settings");
                    SharedPreferences.Editor editor=prefs.edit();
                    Map<String,?> current=prefs.getAll();
                    for (String key:current.keySet()) if (allowed(key,current.get(key))) editor.remove(key);
                    Iterator<String> keys=settings.keys();
                    while (keys.hasNext()) {
                        String key=keys.next();
                        Object value=settings.get(key);
                        if (!allowed(key,value)) throw new IOException();
                        if (value instanceof Boolean) editor.putBoolean(key,(Boolean)value);
                        else if (value instanceof Integer) editor.putInt(key,(Integer)value);
                        else editor.putString(key,(String)value);
                    }
                    Order order=Order.decode(json.getString("order"));
                    if (order==null) throw new IOException();
                    File orderFile=Order.file(home);
                    Order old=Order.load(orderFile);
                    if (!Order.save(orderFile,order)) throw new IOException();
                    if (!editor.commit()) {
                        if (old!=null) Order.save(orderFile,old);
                        else orderFile.delete();
                        throw new IOException();
                    }
                } else {
                    JSONObject settings=new JSONObject();
                    for (Map.Entry<String,?> entry:prefs.getAll().entrySet())
                        if (allowed(entry.getKey(),entry.getValue())) settings.put(entry.getKey(),entry.getValue());
                    Order order=Order.load(Order.file(home));
                    if (order==null) order=new Order(Order.dockKey(Config.load(home).dockApps),Collections.emptyList());
                    JSONObject data=new JSONObject().put("OpenHome",1).put("settings",settings).put("order",Order.encode(order));
                    byte[] encoded=data.toString().getBytes(StandardCharsets.UTF_8);
                    if ("file".equals(uri.getScheme())) {
                        android.util.AtomicFile target=new android.util.AtomicFile(new File(uri.getPath()));
                        FileOutputStream out=target.startWrite();
                        try {
                            out.write(encoded);
                            target.finishWrite(out);
                        } catch (IOException e) {
                            target.failWrite(out);
                            throw e;
                        }
                    } else {
                        try (OutputStream out=home.getContentResolver().openOutputStream(uri,"wt")) {
                            out.write(encoded);
                        }
                    }
                }
                home.runOnUiThread(() -> {
                    home.controls.toast(ru ? "Готово" : "Done");
                    if (restore && !home.isDestroyed()) home.recreate();
                });
            } catch (Exception e) {
                home.runOnUiThread(() -> home.controls.toast(ru ? "Ошибка файла настроек" : "Settings file error"));
            }
        },"OpenHome settings").start();
    }
}
