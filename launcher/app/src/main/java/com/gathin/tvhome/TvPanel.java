package com.gathin.tvhome;

import android.app.Activity;
import android.app.Dialog;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.ColorDrawable;
import android.view.*;
import android.widget.*;
import java.util.ArrayList;

/** A D-pad list with an explicit initial focus, including when a submenu returns. */
final class TvPanel {
    final Activity owner;
    final Dialog dialog;
    private Runnable close;


    void dismiss() { close.run(); }

    void attach(MainActivity home, View content, FrameLayout.LayoutParams lp) {
        close=home::closeOverlay;
        home.presentOverlay(content,lp,null);
        if (!rows.isEmpty()) rows.get(0).requestFocus();
    }
    final LinearLayout body;
    final ArrayList<TextView> rows = new ArrayList<>();
    final boolean ru;
    int width = 392;
    int gravity = Gravity.CENTER;

    TvPanel(Activity owner, String title) {
        this(owner,title,false);
    }

    TvPanel(Activity owner, String title, boolean embedded) {

        this.owner = owner;
        ru = russian(owner);
        dialog = embedded ? null : new Dialog(owner, android.R.style.Theme_Material_Dialog_NoActionBar);
        if (!embedded) {
            close=dialog::dismiss;
            Window window = dialog.getWindow();
            window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            window.setDimAmount(.32f);
            window.setWindowAnimations(0);
        }
        ScrollView scroll = new ScrollView(owner);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setBackground(shape(0xf0101419, 24, 0x36ffffff));
        body = new LinearLayout(owner);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(dp(18), dp(16), dp(18), dp(16));
        scroll.addView(body);
        if (!embedded) dialog.setContentView(scroll);
        if (!title.isEmpty()) text(title, 23, Color.WHITE);
    }

    static boolean russian(Activity a) {
        return "ru".equals(a.getResources().getConfiguration().getLocales().get(0).getLanguage());
    }

    int dp(int value) { return Math.round(owner.getResources().getDisplayMetrics().density * value); }

    GradientDrawable shape(int color, int radius, int stroke) {
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(color);
        bg.setCornerRadius(dp(radius));
        bg.setStroke(dp(1), stroke);
        return bg;
    }

    TextView text(String label, int size, int color) {
        TextView view = new TextView(owner);
        view.setText(label);
        view.setTextSize(size);
        view.setTextColor(color);
        view.setPadding(dp(14), dp(7), dp(14), dp(9));
        body.addView(view, -1, -2);
        return view;
    }

    TextView row(String label, Runnable action) {
        TextView view = text(label, 17, Color.WHITE);
        rows.add(view);
        view.setFocusable(true);
        view.setGravity(Gravity.CENTER_VERTICAL);
        view.setMinHeight(dp(44));
        view.setOnFocusChangeListener((v, focused) -> {
            view.setBackground(focused ? shape(0xfff3f5f7, 14, 0) : null);
            view.setTextColor(focused ? 0xff101419 : Color.WHITE);
        });
        view.setOnClickListener(v -> {
            dismiss();
            action.run();
        });
        return view;
    }

    void show(int focus) {
        if (owner.isFinishing() || owner.isDestroyed()) return;
        Window window = dialog.getWindow();
        window.setGravity(gravity);
        int max = owner.getResources().getDisplayMetrics().heightPixels - dp(64);
        View content = (View) body.getParent();
        content.measure(View.MeasureSpec.makeMeasureSpec(dp(width), View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
        window.setLayout(dp(width), Math.min(max, content.getMeasuredHeight()));
        dialog.show();
        if (!rows.isEmpty()) rows.get(Math.min(rows.size()-1, Math.max(0, focus))).requestFocus();
    }
}
