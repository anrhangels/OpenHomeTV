package com.gathin.tvhome;

import android.app.*;
import android.content.*;
import android.content.pm.*;
import android.net.Uri;
import android.provider.Settings;
import android.view.*;
import android.widget.*;
import androidx.core.content.FileProvider;
import java.io.File;

/** Home update indicator and explicit confirmation for a verified stable release. */
final class UpdateUi implements UpdateManager.Listener {
    private final Activity activity;
    private final UpdateButton button;
    private final UpdateManager manager;
    private AlertDialog confirmation;
    private boolean manual;
    private Toast status;
    private void message(int id) {
        if (status!=null) status.cancel();
        status=Toast.makeText(activity,id,Toast.LENGTH_SHORT);
        status.show();
    }
    UpdateUi(Activity activity,UpdateButton button) {
        this.activity=activity; this.button=button; manager=UpdateManager.get(activity);
        button.setOnClickListener(v -> { if(manager.state==UpdateManager.READY && manager.readyFile!=null) ready(manager.readyFile); else menu(); });
    }
    // The settings activity can be opened outside Home. Always return to a visible owner.
    private static boolean pending;
    static void requestCheck(Activity activity) {
        pending = true;
        activity.startActivity(new Intent(activity, MainActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP));
    }
    void start() {
        manual = pending;
        pending = false;
        manager.attach(this, manual);
        if (manual) message(R.string.update_checking);
    }
    void checkNow() {
        manual=true;
        manager.check(true);
        message(R.string.update_checking);
    }
    void resume() {
        if (pending) {
            pending = false;
            manual = true;
            if (!manager.isChecking()) manager.check(true);
            message(R.string.update_checking);
        }
    }
    void stop() { if(confirmation!=null) confirmation.dismiss(); manager.detach(this); }
    private String shownError="";
    public void changed() {
        if(!manual && manager.selected!=null && manager.state==UpdateManager.ERROR && !manager.error.isEmpty() && !manager.error.equals(shownError)){
            shownError=manager.error;Toast.makeText(activity,manager.error,Toast.LENGTH_LONG).show();
        }else if(manager.state!=UpdateManager.ERROR)shownError="";
        boolean active=manager.state==UpdateManager.DOWNLOADING || manager.state==UpdateManager.VERIFYING;
        button.setVisibility(!manager.releases.isEmpty() || active || manager.state==UpdateManager.READY?View.VISIBLE:View.GONE);
        button.progress(manager.state==UpdateManager.DOWNLOADING?manager.percent:-1);
        int label=manager.state==UpdateManager.VERIFYING?R.string.update_verifying:
            manager.state==UpdateManager.READY?R.string.update_install:R.string.update_available;
        button.setContentDescription(activity.getString(label)+(active&&manager.percent>=0?" "+manager.percent+"%":""));
        if(manual && !manager.isChecking()) {
            manual=false;
            message(manager.deferred?R.string.update_deferred:manager.state==UpdateManager.ERROR?R.string.update_failure:
                manager.releases.isEmpty()?R.string.update_none:R.string.update_available);
        }
    }
    private void menu() {
        if(confirmation!=null && confirmation.isShowing())return;
        if(manager.isChecking()) { message(R.string.update_checking); return; }
        if(manager.state==UpdateManager.DOWNLOADING || manager.state==UpdateManager.VERIFYING) {
            Toast.makeText(activity,R.string.update_in_progress,Toast.LENGTH_SHORT).show(); return;
        }
        if (!manager.releases.isEmpty()) confirm(manager.releases.get(0));
    }
    private void confirm(UpdateRelease release) {
        if (status!=null) status.cancel();
        String message=activity.getString(R.string.update_stable)
            +" — "+release.name+(manager.hasPartial()?"\n"+activity.getString(R.string.opt_interrupted):"")+"\n"+android.text.format.Formatter.formatShortFileSize(activity,release.bytes)+"\n\n"+release.notes;
        confirmation=new AlertDialog.Builder(activity).setTitle(R.string.update_confirm).setMessage(message)
            .setNegativeButton(R.string.update_no, null)
            .setPositiveButton(R.string.update_yes,(d,w) -> manager.download(release)).create();
        confirmation.setOnDismissListener(d -> { if (confirmation == d) confirmation=null; });
        confirmation.show();
    }
    public void ready(File file) {
        if(activity.isFinishing() || activity.isDestroyed() || !activity.hasWindowFocus()) return;
        if(!activity.getPackageManager().canRequestPackageInstalls()) {
            new AlertDialog.Builder(activity).setTitle(R.string.update_install_permission).setMessage(R.string.update_install_permission_help)
                .setNegativeButton(android.R.string.cancel,null).setPositiveButton(R.string.settings,(d,w) -> {
                    Intent request=new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,Uri.parse("package:"+activity.getPackageName()));
                    if(request.resolveActivity(activity.getPackageManager())!=null) activity.startActivity(request);
                }).show();
            return;
        }
        Uri uri=FileProvider.getUriForFile(activity,activity.getPackageName()+".updates",file);
        Intent install=new Intent(Intent.ACTION_VIEW).setDataAndType(uri,"application/vnd.android.package-archive")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        install.setClipData(ClipData.newRawUri("OpenHomeTV update",uri));
        for(ResolveInfo candidate:activity.getPackageManager().queryIntentActivities(install,0)) {
            if((candidate.activityInfo.applicationInfo.flags & (ApplicationInfo.FLAG_SYSTEM|ApplicationInfo.FLAG_UPDATED_SYSTEM_APP))!=0) {
                install.setComponent(new ComponentName(candidate.activityInfo.packageName,candidate.activityInfo.name));
                try { activity.startActivity(install); return; } catch(ActivityNotFoundException ignored) { }
            }
        }
        Toast.makeText(activity,R.string.update_installer_missing,Toast.LENGTH_LONG).show();
    }
}
