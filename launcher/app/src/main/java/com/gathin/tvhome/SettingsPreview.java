// Adapted from Milo Home SettingsPreview. See MILO-LICENSE.txt.
package com.gathin.tvhome;

import android.content.Context;
import android.graphics.*;
import android.util.AttributeSet;
import android.view.View;
import java.io.File;

/** Small, static UI illustration, redrawn only when a setting changes; never starts a renderer loop. */
public final class SettingsPreview extends View {
    private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect=new RectF();
    private Config config;
    private final Path clip = new Path();
    private LinearGradient glass;
    private final android.graphics.drawable.Drawable[] icons = new android.graphics.drawable.Drawable[7];
    private boolean updateExample;
    private Bitmap wallpaper;
    private String wallpaperPath="";
    private final Typeface font;
    public SettingsPreview(Context c,AttributeSet attrs) {
        super(c,attrs); font=UiFont.get(c,R.string.font_regular);
    }
    void update(Config value,int page) {
        if (config==null) {
            android.os.AsyncTask.THREAD_POOL_EXECUTOR.execute(() -> {
            android.graphics.drawable.Drawable[] loaded=new android.graphics.drawable.Drawable[icons.length];
            android.content.pm.PackageManager pm=getContext().getPackageManager();
            android.content.Intent intent=new android.content.Intent(android.content.Intent.ACTION_MAIN)
                    .addCategory(android.content.Intent.CATEGORY_LEANBACK_LAUNCHER);
            int i=0;
            for (android.content.pm.ResolveInfo app:pm.queryIntentActivities(intent,0)) {
                if (app.activityInfo.packageName.equals(getContext().getPackageName())) continue;
                try { loaded[i]=app.loadIcon(pm); i++; } catch (RuntimeException unavailable) { continue; }
                if (i==icons.length) break;
            }
            post(() -> { System.arraycopy(loaded,0,icons,0,icons.length); invalidate(); });
            });
        }
        config=value;
        updateExample=page==5;
        int top=config.dockOpacity*36/40, bottom=config.dockOpacity*13/40;
        glass=new LinearGradient(0,96,0,137,(top<<24)|0xffffff,(bottom<<24)|0xffffff,Shader.TileMode.CLAMP);
        File file=WallpaperRotation.find(value.wallpapers,getContext().getSharedPreferences("wallpaper_rotation",0).getString("image",""));
        if (file==null && !value.wallpapers.isEmpty()) file=value.wallpapers.get(0);
        String path=file==null?"":file.getAbsolutePath();
        if(!path.equals(wallpaperPath)) {
            wallpaperPath=path; wallpaper=null;
            if(file!=null) {
                android.os.AsyncTask.THREAD_POOL_EXECUTOR.execute(() -> {
                BitmapFactory.Options o=new BitmapFactory.Options(); o.inJustDecodeBounds=true;
                BitmapFactory.decodeFile(path,o);
                if(o.outWidth>0 && o.outHeight>0) {
                    o.inSampleSize=1;
                    while(o.outWidth/o.inSampleSize>512 || o.outHeight/o.inSampleSize>288) o.inSampleSize*=2;
                    o.inJustDecodeBounds=false; o.inPreferredConfig=Bitmap.Config.RGB_565;
                    Bitmap result=BitmapFactory.decodeFile(path,o);
                    post(() -> { if(path.equals(wallpaperPath)) { wallpaper=result; invalidate(); } });
                }
                });
            }
        }
        invalidate();
    }
    private void box(Canvas c,float l,float t,float r,float b,float radius,int color) {
        rect.set(l,t,r,b); paint.setColor(color); paint.setStyle(Paint.Style.FILL);
        c.drawRoundRect(rect,radius,radius,paint);
    }
    private void text(Canvas c,String value,float x,float y,float size,int color) {
        paint.setShader(null); paint.setTypeface(font); paint.setTextSize(size); paint.setColor(color);
        c.drawText(value,x,y,paint);
    }
    @Override protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if(config==null) return;
        canvas.save(); canvas.scale(getWidth()/240f,getWidth()/240f);
        box(canvas,0,12,240,170,14,0xff080b12);
        canvas.save();
        clip.reset();
        rect.set(0,12,240,170); clip.addRoundRect(rect,14,14,android.graphics.Path.Direction.CW);
        canvas.clipPath(clip);
        {
            if(wallpaper!=null) {
                float scale=Math.max(240f/wallpaper.getWidth(),158f/wallpaper.getHeight());
                float w=wallpaper.getWidth()*scale,h=wallpaper.getHeight()*scale;
                rect.set((240-w)/2,12+(158-h)/2,(240+w)/2,12+(158+h)/2);
                canvas.drawBitmap(wallpaper,null,rect,paint);
            }
            canvas.drawColor(0x43000000);
            text(canvas,ClockFormat.is24(getContext(),config.clockFormat) ? "20:43" : "8:43 PM",13,44,20,0xfff3f4f8);
            int pills=1+(config.showNetworkPill?1:0)+(config.showInputsPill?1:0)+(config.libraryButton?1:0);
            int right=updateExample?217:237;
            for(int i=0;i<pills;i++) box(canvas,right-pills*20+i*20,28,right+16-pills*20+i*20,38,5,0x60ffffff);
            if(updateExample) {
                box(canvas,215,28,231,40,6,0xff74ce92);
                paint.setColor(0xff163424);paint.setStrokeWidth(1.2f);
                canvas.drawLine(223,37,223,31,paint);
                canvas.drawLine(223,31,220,34,paint);canvas.drawLine(223,31,226,34,paint);
            }
            if(config.dockTitle) text(canvas,"OpenHome",14,87,20,0xffeeeeef);
            int opacity=config.dockOpacity*255/100;
            if(config.dockGlass) {
                paint.setShader(glass);
                rect.set(9,96,231,137);canvas.drawRoundRect(rect,10,10,paint);paint.setShader(null);
            } else box(canvas,9,96,231,137,10,(opacity<<24)|0x141416);
            int columns=Math.min(icons.length,config.columns);
            float gap=5, width=(212-(columns-1)*gap)/columns;
            for(int i=0;i<columns;i++) {
                float x=14+i*(width+gap);
                box(canvas,x,102,x+width,130,6,icons[i]==null ? 0x42ffffff : 0xe6eeeeee);
                if (icons[i]!=null) {
                    int center=Math.round(x+width/2);
                    icons[i].setBounds(center-10,106,center+10,126);
                    icons[i].draw(canvas);
                }
                if(config.alwaysShowNames) box(canvas,x+3,132,x+width-3,134,1,0xffc1c5ce);
            }
            for(int row=0;row<config.rowsBelowDock;row++) {
                for(int i=0;i<columns;i++) {
                    float x=14+i*(width+gap);
                    box(canvas,x,142+row*10,x+width,149+row*10,2,0x55bac5d6);
                }
            }
        }
        canvas.restore();
        canvas.restore();
    }
}
