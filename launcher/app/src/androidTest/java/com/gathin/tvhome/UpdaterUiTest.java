package com.gathin.tvhome;

import android.app.*;
import android.content.*;
import android.graphics.Bitmap;
import android.view.View;
import android.widget.*;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import androidx.test.rule.ActivityTestRule;
import org.junit.*;
import org.junit.runner.RunWith;
import org.json.*;
import java.io.*;
import java.lang.reflect.Field;
import java.net.*;
import java.security.MessageDigest;
import java.util.function.BooleanSupplier;
import static org.junit.Assert.*;

/** Real Android UI and APK verification, with an explicitly labelled local delivery fixture. */
@RunWith(AndroidJUnit4.class)
public class UpdaterUiTest {
    @Rule public ActivityTestRule<MainActivity> rule=new ActivityTestRule<>(MainActivity.class,false,false);
    private final Instrumentation instrumentation=InstrumentationRegistry.getInstrumentation();
    private final Context context=InstrumentationRegistry.getInstrumentation().getTargetContext();
    private MainActivity activity;
    private UpdateManager manager;
    private UpdateUi ui;
    private byte[] apk;
    private void main(Runnable action) { instrumentation.runOnMainSync(action); instrumentation.waitForIdleSync(); }
    private void await(BooleanSupplier condition) throws Exception {
        long deadline=System.currentTimeMillis()+30000;
        while(!condition.getAsBoolean() && System.currentTimeMillis()<deadline) Thread.sleep(40);
        assertTrue("Timed out waiting for UI/worker condition; state="+(manager==null?-1:manager.state),condition.getAsBoolean());
    }
    private void shot(String name) throws Exception {
        Bitmap image=instrumentation.getUiAutomation().takeScreenshot(); assertNotNull(image);
        File dir=new File(context.getFilesDir(),"demo");dir.mkdirs();
        try(OutputStream out=new FileOutputStream(new File(dir,name+".png"))) { image.compress(Bitmap.CompressFormat.PNG,100,out); }
        image.recycle();
    }
    private Object field(Object value,String name) throws Exception { Field f=value.getClass().getDeclaredField(name);f.setAccessible(true);return f.get(value); }
    private JSONObject release(int code,boolean rc,String hash) throws Exception {
        String tag=rc?"test-v3.9-rc.1":"test-v1.1.0-fixture";
        String version=rc?"3.9-rc.1":"1.1.0-fixture";
        JSONObject metadata=new JSONObject().put("schema",1).put("tag",tag).put("versionCode",code).put("versionName",version)
            .put("channel",rc?"rc":"stable").put("applicationId",context.getPackageName()).put("size",apk.length).put("sha256",hash)
            .put("signerSha256",UpdateApk.installedSigner(context)).put("minSdk",26).put("track","production").put("variant","standard").put("asset","OpenHomeTV.apk")
            .put("notes","DEMO — local test manifest; not a published GitHub release.");
        JSONObject asset=new JSONObject().put("name","OpenHomeTV.apk").put("size",apk.length).put("state","uploaded")
            .put("browser_download_url","https://github.com/"+BuildConfig.UPDATE_REPO+"/releases/download/"+tag+"/OpenHomeTV.apk");
        return new JSONObject().put("draft",false).put("prerelease",rc).put("tag_name",tag).put("published_at","2026-10-24T00:00:00Z")
            .put("body",UpdateFeed.START+metadata+UpdateFeed.END).put("assets",new JSONArray().put(asset));
    }
    private AlertDialog confirmation() throws Exception { return (AlertDialog)field(ui,"confirmation"); }

    @Test public void realUiAndVerifiedDownload() throws Exception {
        File testFile = new File(context.getFilesDir(),"candidate.apk");
        org.junit.Assume.assumeTrue("Stage a signed debug update fixture first",testFile.isFile());
        try(InputStream in=new FileInputStream(new File(context.getFilesDir(),"candidate.apk"));ByteArrayOutputStream out=new ByteArrayOutputStream()) {
            byte[] buffer=new byte[32768];int n;while((n=in.read(buffer))!=-1)out.write(buffer,0,n);apk=out.toByteArray();
        }
        context.getSharedPreferences("openhometv_updates",0).edit().clear().putString("feed","[]").putLong("success",System.currentTimeMillis()).commit();
        context.getSharedPreferences(Config.SETTINGS_NAME,0).edit().remove(Config.WALLPAPER_CHOICE_KEY).putInt("intro",6).putInt(UpdatePolicy.KEY,UpdatePolicy.MANUAL).commit();
        assertEquals(7,Config.load(context).wallpapers.size());
        for (java.io.File wallpaper : Config.load(context).wallpapers) {
            android.graphics.BitmapFactory.Options bounds=new android.graphics.BitmapFactory.Options();
            bounds.inJustDecodeBounds=true;
            android.graphics.BitmapFactory.decodeFile(wallpaper.getPath(),bounds);
            assertEquals(3840,bounds.outWidth);
            assertEquals(2160,bounds.outHeight);
        }
        assertEquals(BundledTheme.FIRST, Config.load(context).wallpapers.get(0).getName());
        File cached = new File(context.getCacheDir(),"updates/update.apk");
        if (cached.exists()) assertTrue(cached.delete());
        activity=rule.launchActivity(new Intent(Intent.ACTION_MAIN));manager=UpdateManager.get(context);ui=(UpdateUi)field(activity,"updateUi");
        await(() -> !manager.isChecking());
        main(() -> assertEquals(View.GONE,activity.findViewById(R.id.btnUpdate).getVisibility()));
        Thread.sleep(1100);shot("home");
        String hash=UpdateApk.hex(MessageDigest.getInstance("SHA-256").digest(apk));
        JSONArray feed=new JSONArray().put(release(20,false,hash)).put(release(21,true,hash));
        Field factory=UpdateHttp.class.getDeclaredField("connectionFactory");
        factory.setAccessible(true);
        factory.set(null,(UpdateHttp.ConnectionFactory)url -> new HttpURLConnection(url) {
            public void disconnect() {} public boolean usingProxy(){return false;} public void connect(){}
            public int getResponseCode(){return 200;}
            public InputStream getInputStream(){return new ByteArrayInputStream(feed.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8));}
        });
        Instrumentation.ActivityMonitor monitor = instrumentation.addMonitor(
                LauncherSettingsActivity.class.getName(), null, false);
        main(() -> activity.startActivity(new Intent(activity, LauncherSettingsActivity.class)));
        Activity settings = instrumentation.waitForMonitorWithTimeout(monitor, 5000);
        assertNotNull(settings);
        instrumentation.removeMonitor(monitor);
        instrumentation.waitForIdleSync();
        main(() -> settings.findViewById(R.id.checkUpdates).performClick());
        await(() -> manager.releases.size()==1 && !manager.isChecking());
        instrumentation.waitForIdleSync();
        main(() -> assertEquals(View.VISIBLE, activity.findViewById(R.id.btnUpdate).getVisibility()));
        File actual = new File(context.getFilesDir(), "candidate.apk");
        UpdateRelease good = manager.releases.get(0);
        for (int i=0; i<3; i++) {
            UpdateRelease bad = new UpdateRelease(i==0?good.code+1:good.code,good.bytes,good.minSdk,good.name,
                    good.channel,i==1?good.signer:good.sha256,i==2?good.sha256:good.signer,
                    good.url,good.notes,good.date,good.track,good.packageName);
            try {
                UpdateApk.verify(context,actual,bad);
                fail("Rejected metadata expected: "+i);
            } catch (SecurityException expected) { /* wrong version, digest or signer */ }
        }
        main(() -> activity.findViewById(R.id.btnUpdate).requestFocus());shot("update-available");
        main(() -> activity.findViewById(R.id.btnUpdate).performClick());Thread.sleep(250);
        shot("update-confirm");
        AlertDialog dialog=confirmation();assertNotNull(dialog);
        main(() -> dialog.getButton(AlertDialog.BUTTON_NEGATIVE).performClick());
        assertNotEquals(UpdateManager.DOWNLOADING,manager.state);
        // Only this in-process instrumentation swaps the transport; no production test server/IPC exists.

        factory.set(null,(UpdateHttp.ConnectionFactory)url -> new HttpURLConnection(url) {
            public void disconnect() { } public boolean usingProxy() {return false;} public void connect() { }
            public int getResponseCode(){return 200;} public long getContentLengthLong(){return apk.length;}
            public InputStream getInputStream(){return new ByteArrayInputStream(apk){
                public synchronized int read(byte[] buffer,int off,int len){
                    try{Thread.sleep(5);}catch(InterruptedException e){Thread.currentThread().interrupt();}
                    return super.read(buffer,off,Math.min(len,8192));
                }
            };}
        });
        main(() -> activity.findViewById(R.id.btnUpdate).performClick());AlertDialog yes=confirmation();assertNotNull(yes);
        main(() -> yes.getButton(AlertDialog.BUTTON_POSITIVE).performClick());
        await(() -> manager.state==UpdateManager.DOWNLOADING && manager.percent>5 && manager.percent<90);
        instrumentation.waitForIdleSync(); Thread.sleep(150);
        shot("update-progress");
        await(() -> manager.state==UpdateManager.READY || manager.state==UpdateManager.ERROR);
        assertEquals(manager.error,UpdateManager.READY,manager.state);
        assertTrue(manager.readyFile.isFile());assertEquals(hash,UpdateApk.digest(manager.readyFile));
        Thread.sleep(400);shot("install-permission-or-installer");
    }
}
