package com.editio.home;

import android.content.Context;
import android.content.res.AssetManager;
import android.graphics.Typeface;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

/**
 * Carrega Inter (UI) e Playfair Display (títulos e relógio) a partir de assets/fonts.
 * Usa Typeface.createFromAsset porque <font> em res/font só existe a partir do API 26.
 * Um TextView com android:tag="display" usa Playfair Display.
 */
public final class AppFonts {

    public static final String TAG_DISPLAY = "display";

    private static Typeface ui;
    private static Typeface uiBold;
    private static Typeface display;
    private static Typeface displayBold;

    private AppFonts() {
    }

    private static synchronized void load(Context context) {
        if (ui != null) return;
        AssetManager assets = context.getApplicationContext().getAssets();
        ui = Typeface.createFromAsset(assets, "fonts/Inter-Regular.ttf");
        uiBold = Typeface.createFromAsset(assets, "fonts/Inter-Bold.ttf");
        display = Typeface.createFromAsset(assets, "fonts/PlayfairDisplay-Regular.ttf");
        displayBold = Typeface.createFromAsset(assets, "fonts/PlayfairDisplay-Bold.ttf");
    }

    /** Aplica a fonte a todos os TextView dentro de root (recursivo). */
    public static void apply(Context context, View root) {
        if (root == null) return;
        load(context);
        if (root instanceof TextView) {
            TextView tv = (TextView) root;
            boolean bold = tv.getTypeface() != null
                    && (tv.getTypeface().getStyle() & Typeface.BOLD) != 0;
            boolean isDisplay = TAG_DISPLAY.equals(tv.getTag());
            Typeface face;
            if (isDisplay) {
                face = bold ? displayBold : display;
            } else {
                face = bold ? uiBold : ui;
            }
            tv.setTypeface(face);
        }
        if (root instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) root;
            for (int i = 0; i < group.getChildCount(); i++) {
                apply(context, group.getChildAt(i));
            }
        }
    }
}
