package com.editio.home;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.Uri;
import android.net.wifi.WifiManager;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.view.KeyEvent;
import android.view.View;
import android.view.animation.DecelerateInterpolator;
import android.widget.GridView;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/** Ecrã principal do launcher: relógio, estado do Wi-Fi, dock de favoritos e gaveta de aplicações. */
public class HomeActivity extends Activity {

    private enum NetState { ON, NO_INTERNET, OFF }

    private static final int DRAWER_SLIDE_DP = 40;

    private TextView timeText;
    private TextView dateText;
    private View wifiChip;
    private ImageView wifiIcon;
    private TextView wifiText;
    private final View[] dockTiles = new View[AppRepository.DOCK_SIZE];
    private View navHome;
    private View navApps;
    private View navSettings;
    private ImageView wallpaperView;
    private View drawerPanel;
    private GridView appGrid;
    private TextView emptyText;

    private AppRepository repo;
    private AppAdapter adapter;
    private ConnectivityManager connectivityManager;
    private ConnectivityManager.NetworkCallback networkCallback;
    private boolean drawerOpen;

    private final Handler handler = new Handler(Looper.getMainLooper());

    private final Runnable clockTick = new Runnable() {
        @Override
        public void run() {
            updateClock();
            handler.postDelayed(this, 1000);
        }
    };

    private final BroadcastReceiver wifiReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            updateWifiStatus();
        }
    };

    private final BroadcastReceiver packageReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            reloadApps();
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_home);
        AppFonts.apply(this, findViewById(android.R.id.content));

        repo = new AppRepository(this);
        connectivityManager = (ConnectivityManager) getSystemService(Context.CONNECTIVITY_SERVICE);

        bindViews();
        setupDock();
        setupNavigation();
        setupDrawer();

        registerReceiver(wifiReceiver, new IntentFilter(WifiManager.WIFI_STATE_CHANGED_ACTION));

        IntentFilter packageFilter = new IntentFilter();
        packageFilter.addAction(Intent.ACTION_PACKAGE_ADDED);
        packageFilter.addAction(Intent.ACTION_PACKAGE_REMOVED);
        packageFilter.addAction(Intent.ACTION_PACKAGE_CHANGED);
        packageFilter.addDataScheme("package");
        registerReceiver(packageReceiver, packageFilter);

        networkCallback = new ConnectivityManager.NetworkCallback() {
            @Override
            public void onAvailable(Network network) {
                handler.post(() -> updateWifiStatus());
            }

            @Override
            public void onLost(Network network) {
                handler.post(() -> updateWifiStatus());
            }

            @Override
            public void onCapabilitiesChanged(Network network, NetworkCapabilities capabilities) {
                handler.post(() -> updateWifiStatus());
            }
        };
        connectivityManager.registerDefaultNetworkCallback(networkCallback);

        dockTiles[0].post(() -> dockTiles[0].requestFocus());
    }

    @Override
    protected void onResume() {
        super.onResume();
        applyWallpaper();
        reloadApps();
        updateWifiStatus();
        handler.removeCallbacks(clockTick);
        handler.post(clockTick);
    }

    @Override
    protected void onPause() {
        handler.removeCallbacks(clockTick);
        super.onPause();
    }

    @Override
    protected void onDestroy() {
        connectivityManager.unregisterNetworkCallback(networkCallback);
        unregisterReceiver(wifiReceiver);
        unregisterReceiver(packageReceiver);
        handler.removeCallbacksAndMessages(null);
        super.onDestroy();
    }

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (keyCode == KeyEvent.KEYCODE_BACK && drawerOpen) {
            closeDrawer();
            return true;
        }
        return super.onKeyDown(keyCode, event);
    }

    // ------------------------------------------------------------------ Setup

    private void bindViews() {
        timeText = findViewById(R.id.timeText);
        dateText = findViewById(R.id.dateText);
        wifiChip = findViewById(R.id.wifiChip);
        wifiIcon = findViewById(R.id.wifiIcon);
        wifiText = findViewById(R.id.wifiText);
        dockTiles[0] = findViewById(R.id.dock0);
        dockTiles[1] = findViewById(R.id.dock1);
        dockTiles[2] = findViewById(R.id.dock2);
        dockTiles[3] = findViewById(R.id.dock3);
        navHome = findViewById(R.id.navHome);
        navApps = findViewById(R.id.navApps);
        navSettings = findViewById(R.id.navSettings);
        wallpaperView = findViewById(R.id.wallpaperView);
        drawerPanel = findViewById(R.id.drawerPanel);
        appGrid = findViewById(R.id.appGrid);
        emptyText = findViewById(R.id.emptyText);
    }

    private void setupDock() {
        for (int i = 0; i < dockTiles.length; i++) {
            final int slot = i;
            View tile = dockTiles[i];
            AppAdapter.attachFocusScale(tile);
            tile.setOnClickListener(v -> onDockClick(slot));
            tile.setOnLongClickListener(v -> {
                onDockLongClick(slot);
                return true;
            });
        }
    }

    private void setupNavigation() {
        navHome.setOnClickListener(v -> closeDrawer());
        navApps.setOnClickListener(v -> {
            if (drawerOpen) closeDrawer();
            else openDrawer();
        });
        navSettings.setOnClickListener(v -> openInAppSettings());
        wifiChip.setOnClickListener(v -> openInAppSettings());
    }

    private void setupDrawer() {
        adapter = new AppAdapter(this, repo);
        appGrid.setAdapter(adapter);
        appGrid.setOnItemClickListener((parent, view, position, id) ->
                launch(repo.getAllApps().get(position)));
        appGrid.setOnItemLongClickListener((parent, view, position, id) -> {
            showAppOptions(repo.getAllApps().get(position));
            return true;
        });
    }

    // ------------------------------------------------------------------ Dock

    private void refreshDock() {
        List<AppEntry> dock = repo.getDock();
        for (int i = 0; i < dockTiles.length; i++) {
            AppAdapter.bindTile(dockTiles[i], dock.get(i));
        }
    }

    private void onDockClick(int slot) {
        AppEntry app = repo.getDock().get(slot);
        if (app == null) {
            pickAppForSlot(slot);
        } else {
            launch(app);
        }
    }

    private void onDockLongClick(int slot) {
        AppEntry app = repo.getDock().get(slot);
        if (app == null) {
            pickAppForSlot(slot);
        } else {
            showDockOptions(slot, app);
        }
    }

    private void showDockOptions(int slot, AppEntry app) {
        String[] options = {
                "Abrir",
                "Substituir por outra aplicação",
                "Remover dos favoritos",
                "Informações da aplicação",
                "Desinstalar"
        };
        new AlertDialog.Builder(this)
                .setTitle(app.label)
                .setItems(options, (dialog, which) -> {
                    switch (which) {
                        case 0:
                            launch(app);
                            break;
                        case 1:
                            pickAppForSlot(slot);
                            break;
                        case 2:
                            repo.setSlot(slot, null);
                            refreshDock();
                            break;
                        case 3:
                            openAppInfo(app.packageName);
                            break;
                        case 4:
                            uninstall(app.packageName);
                            break;
                        default:
                            break;
                    }
                })
                .show();
    }

    private void pickAppForSlot(int slot) {
        final List<AppEntry> apps = repo.getAllApps();
        if (apps.isEmpty()) {
            toast("Não há aplicações disponíveis");
            return;
        }
        String[] labels = new String[apps.size()];
        for (int i = 0; i < apps.size(); i++) {
            labels[i] = apps.get(i).label;
        }
        new AlertDialog.Builder(this)
                .setTitle("Escolher aplicação")
                .setItems(labels, (dialog, which) -> {
                    String pkg = apps.get(which).packageName;
                    removeFromDock(pkg);      // evita a mesma app em dois slots
                    repo.setSlot(slot, pkg);
                    refreshDock();
                })
                .show();
    }

    private void removeFromDock(String packageName) {
        List<AppEntry> dock = repo.getDock();
        for (int i = 0; i < dock.size(); i++) {
            AppEntry app = dock.get(i);
            if (app != null && app.packageName.equals(packageName)) {
                repo.setSlot(i, null);
            }
        }
    }

    // ------------------------------------------------------------------ Gaveta

    private void openDrawer() {
        if (drawerOpen) return;
        drawerOpen = true;

        drawerPanel.animate().cancel();
        drawerPanel.setVisibility(View.VISIBLE);
        drawerPanel.setAlpha(0f);
        drawerPanel.setTranslationY(dp(DRAWER_SLIDE_DP));
        drawerPanel.animate()
                .alpha(1f)
                .translationY(0f)
                .setDuration(220)
                .setInterpolator(new DecelerateInterpolator())
                .start();

        appGrid.post(() -> {
            if (appGrid.getCount() > 0) appGrid.setSelection(0);
            appGrid.requestFocus();
        });
    }

    private void closeDrawer() {
        if (!drawerOpen) return;
        drawerOpen = false;

        drawerPanel.animate().cancel();
        drawerPanel.animate()
                .alpha(0f)
                .translationY(dp(DRAWER_SLIDE_DP))
                .setDuration(180)
                .withEndAction(() -> {
                    if (!drawerOpen) drawerPanel.setVisibility(View.GONE);
                })
                .start();

        navApps.requestFocus();
    }

    private void showAppOptions(AppEntry app) {
        final boolean inDock = repo.isInDock(app.packageName);
        String[] options = {
                "Abrir",
                inDock ? "Remover dos favoritos" : "Adicionar aos favoritos",
                "Informações da aplicação",
                "Desinstalar"
        };
        new AlertDialog.Builder(this)
                .setTitle(app.label)
                .setItems(options, (dialog, which) -> {
                    switch (which) {
                        case 0:
                            launch(app);
                            break;
                        case 1:
                            if (inDock) {
                                removeFromDock(app.packageName);
                            } else if (!repo.addToFirstFreeSlot(app.packageName)) {
                                toast("Favoritos cheios. Use 'Substituir' num favorito.");
                            }
                            refreshDock();
                            break;
                        case 2:
                            openAppInfo(app.packageName);
                            break;
                        case 3:
                            uninstall(app.packageName);
                            break;
                        default:
                            break;
                    }
                })
                .show();
    }

    // ------------------------------------------------------------------ Dados

    private void reloadApps() {
        repo.reload();
        refreshDock();
        if (adapter != null) adapter.notifyDataSetChanged();
        emptyText.setVisibility(repo.getAllApps().isEmpty() ? View.VISIBLE : View.GONE);
    }

    // ------------------------------------------------------------------ Relógio

    private void updateClock() {
        Date now = new Date();
        timeText.setText(new SimpleDateFormat("HH:mm", Locale.getDefault()).format(now));

        String date = new SimpleDateFormat("EEEE, d MMMM yyyy", Locale.getDefault()).format(now);
        dateText.setText(date.isEmpty() ? date : date.substring(0, 1).toUpperCase(Locale.getDefault()) + date.substring(1));
    }

    // ------------------------------------------------------------------ Wi-Fi

    private void updateWifiStatus() {
        NetState state = computeNetState();
        int color;
        String text;
        switch (state) {
            case ON:
                color = getColor(R.color.ok);
                text = "Ligado";
                break;
            case NO_INTERNET:
                color = getColor(R.color.warn);
                text = "Sem Internet";
                break;
            default:
                color = getColor(R.color.error);
                text = "Desligado";
                break;
        }
        wifiText.setText(text);
        wifiText.setTextColor(color);
        wifiIcon.setColorFilter(color);
    }

    private NetState computeNetState() {
        WifiManager wifi = (WifiManager) getApplicationContext().getSystemService(Context.WIFI_SERVICE);
        boolean wifiOn = wifi != null && wifi.isWifiEnabled();

        Network network = connectivityManager.getActiveNetwork();
        NetworkCapabilities caps = network != null ? connectivityManager.getNetworkCapabilities(network) : null;

        if (caps != null
                && caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                && caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)) {
            return NetState.ON;
        }
        boolean ethernet = caps != null && caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET);
        if (wifiOn || ethernet) {
            return NetState.NO_INTERNET;
        }
        return NetState.OFF;
    }

    // ------------------------------------------------------------------ Ações

    private void launch(AppEntry app) {
        Intent intent = repo.getLaunchIntent(app.packageName);
        if (intent == null) {
            toast("Não é possível abrir " + app.label);
            return;
        }
        try {
            startActivity(intent);
        } catch (ActivityNotFoundException e) {
            toast("Não é possível abrir " + app.label);
        }
    }

    private void openAppInfo(String packageName) {
        Intent intent = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.parse("package:" + packageName));
        openSystemSettings(intent);
    }

    private void uninstall(String packageName) {
        String[] options = {
                "Confirmação padrão do sistema",
                "Em segundo plano (requer app de sistema)"
        };
        new AlertDialog.Builder(this)
                .setTitle("Desinstalar")
                .setItems(options, (dialog, which) -> {
                    if (which == 0) {
                        openSystemSettings(new Intent(Intent.ACTION_DELETE, Uri.parse("package:" + packageName)));
                        return;
                    }
                    try {
                        SystemTools.uninstallSilently(this, packageName);
                    } catch (SecurityException e) {
                        toast("Sem permissão de sistema: a pedir confirmação");
                        openSystemSettings(new Intent(Intent.ACTION_DELETE, Uri.parse("package:" + packageName)));
                    }
                })
                .show();
    }

    private void openSystemSettings(String action) {
        openSystemSettings(new Intent(action));
    }

    private void openSystemSettings(Intent intent) {
        try {
            startActivity(intent);
        } catch (ActivityNotFoundException e) {
            toast("Definição indisponível neste dispositivo");
        }
    }

    private void toast(String message) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
    }

    private float dp(float value) {
        return value * getResources().getDisplayMetrics().density;
    }

    private void applyWallpaper() {
        wallpaperView.setImageResource(AppRepository.WALLPAPERS[repo.getWallpaperIndex()]);
    }

    private void openInAppSettings() {
        startActivity(new Intent(this, SettingsActivity.class));
    }
}
