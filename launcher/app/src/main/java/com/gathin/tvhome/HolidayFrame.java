package com.gathin.tvhome;

import android.graphics.*;

/** Composite once during wallpaper decode. Keep the clock, top actions and app title clear. */
final class HolidayFrame {
    static Bitmap compose(Bitmap photo, String name, int screenW, int screenH) {
        boolean gold = "03.jpg".equals(name);
        int w = Math.min(screenW, 1280);
        int h = Math.max(1, Math.round((float) w * screenH / screenW));
        Bitmap result = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(result);
        Paint p = new Paint(Paint.FILTER_BITMAP_FLAG | Paint.DITHER_FLAG);
        int wine = gold ? 0xff580305 : 0xff530810;
        c.drawColor(wine);
        float scale = Math.min(w*.86f/photo.getWidth(), h*(gold ? .84f : 1.08f)/photo.getHeight());
        float dw = scale*photo.getWidth(), dh = scale*photo.getHeight();
        float left = w-dw;
        float top = h*(gold ? .05f : .03f);
        c.drawBitmap(photo, null, new RectF(left,top,left+dw,top+dh),p);
        p.setShader(new LinearGradient(left,0,left+dw*.47f,0,wine,wine & 0xffffff,Shader.TileMode.CLAMP));
        c.drawRect(0,0,w,h,p);
        // The middle stays bright. Fade the photo into the background before any exposed edges.
        p.setShader(new LinearGradient(0,0,0,h,
            new int[]{0xff1d050c,0xed23050c,0xd028040b,0x5229030a,0x1028040a,0x2320030a,0xad16040b,0xff13050a,0xff100509},
            new float[]{0,.07f,.17f,.26f,.37f,.51f,.65f,.82f,1}, Shader.TileMode.CLAMP));
        c.drawRect(0,0,w,h,p);
        p.setShader(new LinearGradient(0,0,w*.7f,0,0x71120009,0x00120009,Shader.TileMode.CLAMP));
        c.drawRect(0,0,w,h,p);
        return result;
    }
}
