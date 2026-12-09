package com.editio.home;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Lista as aplicações instaladas (launcher + Leanback) e guarda os 4 favoritos da dock.
 */
public final class AppRepository {

    public static final int DOCK_SIZE = 4;

    private static final String PREFS = "home_tv_prefs";
    private static final String KEY_SAVED = "dock_saved";
    private static final String KEY_SLOT = "dock_slot_";
    private static final String KEY_WALLPAPER = "wallpaper";

    /** Papéis de parede disponíveis (drawable-nodpi). */
    public static final int[] WALLPAPERS = {R.drawable.wallpaper_01, R.drawable.wallpaper_02};

    private final Context context;
    private final PackageManager pm;
    private final SharedPreferences prefs;
    private List<AppEntry> allApps = new ArrayList<>();

    public AppRepository(Context context) {
        this.context = context.getApplicationContext();
        this.pm = this.context.getPackageManager();
        this.prefs = this.context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    /** Recarrega a lista de aplicações, ordenada de A a Z. */
    public void reload() {
        Map<String, AppEntry> map = new LinkedHashMap<>();
        queryLaunchers(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LEANBACK_LAUNCHER), map);
        queryLaunchers(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), map);
        map.remove(context.getPackageName()); // não mostrar o próprio launcher

        List<AppEntry> list = new ArrayList<>(map.values());
        Collections.sort(list, (a, b) -> a.label.compareToIgnoreCase(b.label));
        allApps = list;
    }

    private void queryLaunchers(Intent query, Map<String, AppEntry> out) {
        for (ResolveInfo ri : pm.queryIntentActivities(query, 0)) {
            String pkg = ri.activityInfo.packageName;
            if (out.containsKey(pkg)) continue;

            CharSequence label = ri.loadLabel(pm);
            out.put(pkg, new AppEntry(
                    pkg,
                    label != null ? label.toString() : pkg,
                    ri.loadIcon(pm),
                    ri.activityInfo.applicationInfo.loadBanner(pm)));
        }
    }

    public List<AppEntry> getAllApps() {
        return allApps;
    }

    /** Devolve os 4 slots da dock; um slot vazio é null. */
    public List<AppEntry> getDock() {
        String[] slots = loadSlots();
        List<AppEntry> dock = new ArrayList<>(DOCK_SIZE);
        for (String pkg : slots) {
            dock.add(findApp(pkg));
        }
        return dock;
    }

    public boolean isInDock(String packageName) {
        for (String slot : loadSlots()) {
            if (slot.equals(packageName)) return true;
        }
        return false;
    }

    /** Coloca uma aplicação num slot (packageName null limpa o slot). */
    public void setSlot(int index, String packageName) {
        String[] slots = loadSlots();
        slots[index] = packageName == null ? "" : packageName;
        saveSlots(slots);
    }

    /** Adiciona à primeira posição livre. Devolve false se a dock estiver cheia. */
    public boolean addToFirstFreeSlot(String packageName) {
        String[] slots = loadSlots();
        for (int i = 0; i < DOCK_SIZE; i++) {
            if (findApp(slots[i]) == null) {
                setSlot(i, packageName);
                return true;
            }
        }
        return false;
    }

    public Intent getLaunchIntent(String packageName) {
        Intent intent = pm.getLeanbackLaunchIntentForPackage(packageName);
        if (intent == null) {
            intent = pm.getLaunchIntentForPackage(packageName);
        }
        return intent;
    }

    private String[] loadSlots() {
        String[] slots = new String[DOCK_SIZE];
        boolean saved = prefs.getBoolean(KEY_SAVED, false);
        for (int i = 0; i < DOCK_SIZE; i++) {
            if (saved) {
                slots[i] = prefs.getString(KEY_SLOT + i, "");
            } else {
                // Primeira utilização: as 4 primeiras aplicações (A–Z) ficam na dock
                slots[i] = i < allApps.size() ? allApps.get(i).packageName : "";
            }
        }
        return slots;
    }

    private void saveSlots(String[] slots) {
        SharedPreferences.Editor editor = prefs.edit().putBoolean(KEY_SAVED, true);
        for (int i = 0; i < DOCK_SIZE; i++) {
            editor.putString(KEY_SLOT + i, slots[i]);
        }
        editor.apply();
    }

    private AppEntry findApp(String packageName) {
        if (packageName == null || packageName.isEmpty()) return null;
        for (AppEntry app : allApps) {
            if (app.packageName.equals(packageName)) return app;
        }
        return null;
    }

    public int getWallpaperIndex() {
        int index = prefs.getInt(KEY_WALLPAPER, 0);
        return index >= 0 && index < WALLPAPERS.length ? index : 0;
    }

    public void setWallpaperIndex(int index) {
        prefs.edit().putInt(KEY_WALLPAPER, index).apply();
    }
}
