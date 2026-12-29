package com.gathin.tvhome;

import android.content.Context;
import android.util.Log;
import java.io.*;

/** Keep the bundled fallback separate from ThemeProvider's user-writable external folder. */
final class BundledTheme {
    static final String FIRST = "hd-06-alpine-waterscape.jpg";
    private static final String ROOT = "ambient-glass";
    private BundledTheme() {}

    static synchronized File resolve(Context context) {
        File external = Config.dir(context);
        if (external != null && (new File(external, Config.FILE_NAME).isFile()
                || new File(external, Config.WALLPAPER_NAME).isFile()
                || new File(external, "wallpapers").isDirectory()
                || new File(external, "theme_revision").exists())) return external;
        File root = new File(context.getFilesDir(), ROOT + "-v3");
        File config = new File(root, Config.FILE_NAME);
        if (config.isFile()) return root;
        try {
            File images = new File(root, "wallpapers");
            if (!images.isDirectory() && !images.mkdirs()) throw new IOException("Cannot create wallpaper folder");
            String[] names = context.getAssets().list(ROOT + "/wallpapers");
            if (names == null || names.length == 0) throw new IOException("Missing wallpaper assets");
            for (String name : names) copy(context, root, "wallpapers/" + name);
            copy(context, root, Config.FILE_NAME); // Commit marker last, retry after interruption.
            return root;
        } catch (IOException e) {
            Log.w("OpenHomeTV", "Using plain Home while theme is unavailable", e);
            return external;
        }
    }

    private static void copy(Context context, File root, String path) throws IOException {
        File destination = new File(root, path);
        File temp = new File(root, "install.tmp");
        try (InputStream input = context.getAssets().open(ROOT + "/" + path);
             OutputStream out = new FileOutputStream(temp)) {
            byte[] buf = new byte[32768];
            int n;
            while ((n = input.read(buf)) != -1) out.write(buf, 0, n);
        }
        if (!temp.renameTo(destination)) throw new IOException("Cannot commit " + path);
    }
}
