package com.gathin.tvhome;

import android.content.Context;
import java.io.*;
import java.util.*;
import java.net.*;
import java.security.*;

final class Winter {
    static final String ROTATE = "winter:akspic";
    private static final String[][] PHOTOS = {
        {"Akspic-173078.jpg", "https://img1.akspic.ru/crops/8/7/0/3/7/173078/173078-rozhdestvo-rozhdestvenskie_ukrasheniya-novyj_god-korichnevyj_cvet-rozhdestvenskij_ornament-2560x1440.jpg", "673FC1CE059CF4D49123DBB8695A1EB088E421B5B8A658A017C6653A457859E0"},
        {"Akspic-170840.jpg", "https://img1.akspic.ru/crops/0/4/8/0/7/170840/170840-novyj_god-rozhdestvo-elka-detrojt-rozhdestvenskaya_muzyka-2560x1440.jpg", "889153193C30DCACADC3C95A88B262BDD7B6345A1598AEC148F0B19B3F8050F0"},
        {"Akspic-167108.jpg", "https://img1.akspic.ru/crops/8/0/1/7/6/167108/167108-prazdnik-rozhdestvenskij_den-elka-rozhdestvenskie_ukrasheniya-novyj_god-2560x1440.jpg", "4A496861A00B890E8062C86DF24A2131AE010F2DA4704D03D9230E535FD29D9B"},
        {"Akspic-151582.jpg", "https://img2.akspic.ru/crops/2/8/5/1/5/151582/151582-hvojnymi_lesami-el-belye-rozhdestvenskij_den-drevesnye_rasteniya-2560x1440.jpg", "D110569C1735D4C59D441F658D58B8B4FEF4C4DE71C742BBED27EB73916245A1"}
    };
    static List<File> images(Context ctx) {
        File dir = new File(ctx.getFilesDir(), "akspic");
        List<File> photos = new ArrayList<>();
        for (String[] row : PHOTOS) {
            File photo = new File(dir, row[0]);
            if (photo.isFile()) photos.add(photo);
        }
        return photos;
    }

    static synchronized boolean download(Context ctx) {
        File dir = new File(ctx.getFilesDir(), "akspic");
        if (!dir.isDirectory() && !dir.mkdirs()) return false;
        for (String[] row : PHOTOS) {
            File dest = new File(dir, row[0]);
            if (dest.isFile()) continue;
            File tmp = new File(dir, row[0]+".part");
            HttpURLConnection conn = null;
            try {
                conn = (HttpURLConnection)new URL(row[1]).openConnection();
                conn.setConnectTimeout(10000);
                conn.setReadTimeout(20000);
                conn.setInstanceFollowRedirects(false);
                if (conn.getResponseCode() != 200) return false;
                MessageDigest digest = MessageDigest.getInstance("SHA-256");
                try (InputStream in = conn.getInputStream(); OutputStream out = new FileOutputStream(tmp)) {
                    byte[] buf = new byte[32768];
                    int total=0, n;
                    while ((n = in.read(buf)) != -1) {
                        total += n;
                        if (total > 6000000) return false;
                        digest.update(buf,0,n);
                        out.write(buf,0,n);
                    }
                }
                if (!row[2].equalsIgnoreCase(UpdateApk.hex(digest.digest())) || !tmp.renameTo(dest)) return false;
            } catch (IOException | GeneralSecurityException | RuntimeException e) {
                return false;
            } finally {
                if (conn != null) conn.disconnect();
                if (tmp.exists()) tmp.delete();
            }
        }
        return true;
    }
}
