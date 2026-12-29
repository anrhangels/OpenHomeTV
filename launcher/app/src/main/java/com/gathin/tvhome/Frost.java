package com.gathin.tvhome;

import android.app.Activity;
import android.graphics.*;
import android.graphics.drawable.*;
import android.view.View;

final class Frost {
    static Drawable background(Activity owner) {
        Bitmap image = owner instanceof MainActivity ? ((MainActivity)owner).softWallpaper() : null;
        if (image==null) return new ColorDrawable(0xff141414);
        BitmapDrawable backdrop=new BitmapDrawable(owner.getResources(),image);
        backdrop.setFilterBitmap(true);
        return new LayerDrawable(new Drawable[]{backdrop,new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,new int[]{0x99050910,0xb908090e})});
    }

    static void enter(View view, boolean enabled) {
        if (!enabled || !android.animation.ValueAnimator.areAnimatorsEnabled()) return;
        view.animate().cancel();
        view.setTranslationY(view.getResources().getDisplayMetrics().density*12);
        view.animate().translationY(0).setDuration(145)
                .setInterpolator(new android.view.animation.PathInterpolator(.22f,.75f,.2f,1f)).start();
    }
}
