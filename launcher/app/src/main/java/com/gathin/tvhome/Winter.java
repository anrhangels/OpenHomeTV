package com.gathin.tvhome;

import android.content.Context;
import java.io.*;
import java.util.*;

final class Winter {
    static final String ROTATE = "winter:holiday";
    static synchronized List<File> images(Context ctx) {
        File dir = new File(ctx.getFilesDir(), "holiday-115");
        if (!dir.isDirectory() && !dir.mkdirs()) return Collections.emptyList();
        // Retire only the bundled copy, leaving user wallpaper folders untouched.
        File retired = new File(dir,"01.jpg");
        if (retired.isFile()) retired.delete();
        List<File> photos = new ArrayList<>();
        for (String name : new String[]{"02.jpg","03.jpg"}) {
            File dest = new File(dir,name);
            if (!dest.isFile()) {
                File tmp = new File(dir,name+".tmp");
                try {
                    try (InputStream in=ctx.getAssets().open("winter/"+name);
                         OutputStream out=new FileOutputStream(tmp)) {
                        byte[] b=new byte[32768];
                        int n;
                        while ((n=in.read(b))!=-1) out.write(b,0,n);
                    }
                    if (!tmp.renameTo(dest)) continue;
                } catch(IOException e) { continue; }
                finally { if(tmp.exists()) tmp.delete(); }
            }
            photos.add(dest);
        }
        return photos;
    }
}
