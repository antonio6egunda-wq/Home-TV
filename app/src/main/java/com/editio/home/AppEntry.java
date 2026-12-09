package com.editio.home;

import android.graphics.drawable.Drawable;

/** Uma aplicação instalada que aparece na dock ou na gaveta. */
public final class AppEntry {

    public final String packageName;
    public final String label;
    public final Drawable icon;
    /** Banner 320x180 da aplicação (pode ser null). */
    public final Drawable banner;

    public AppEntry(String packageName, String label, Drawable icon, Drawable banner) {
        this.packageName = packageName;
        this.label = label;
        this.icon = icon;
        this.banner = banner;
    }
}
