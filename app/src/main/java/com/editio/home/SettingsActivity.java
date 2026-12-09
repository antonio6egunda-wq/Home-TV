package com.editio.home;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.app.DatePickerDialog;
import android.app.TimePickerDialog;
import android.content.ActivityNotFoundException;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.net.wifi.WifiManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;

/** Definições dentro da app: Wi-Fi, ecrã, aplicações, armazenamento, idioma, data e sobre. */
public class SettingsActivity extends Activity {

    private static final int REQ_LOCATION = 101;
    private static final int REQ_STORAGE = 102;

    private static final int SECTION_NETWORK = 0;
    private static final int SECTION_DISPLAY = 1;
    private static final int SECTION_APPS = 2;
    private static final int SECTION_STORAGE = 3;
    private static final int SECTION_LANGUAGE = 4;
    private static final int SECTION_DATE = 5;
    private static final int SECTION_ABOUT = 6;

    private static final String[] TITLES = {
            "Rede & Internet", "Ecrã", "Aplicações", "Armazenamento", "Idioma", "Hora & Data", "Sobre"
    };
    private static final String[] DESCS = {
            "Ligue o Wi-Fi e escolha uma rede sem sair da aplicação.",
            "Escolha o papel de parede do ecrã inicial.",
            "Aplicações instaladas. Toque para abrir.",
            "Espaço real ocupado e livre nos volumes de armazenamento.",
            "Idioma atual do sistema.",
            "Relógio, data e fuso horário.",
            "Informações deste dispositivo."
    };
    private static final int[] ICONS = {
            R.drawable.ic_wifi, R.drawable.ic_brightness, R.drawable.ic_apps,
            R.drawable.ic_storage, R.drawable.ic_info, R.drawable.ic_clock, R.drawable.ic_info
    };

    private WifiController wifi;
    private AppRepository repo;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final List<View> menuViews = new ArrayList<>();

    private TextView sectionTitle;
    private TextView sectionDesc;
    private FrameLayout contentContainer;
    private int current = -1;
    private int tickCount;

    // Referências às vistas dinâmicas da secção atual
    private TextView wifiToggle;
    private TextView wifiStatus;
    private LinearLayout wifiList;
    private String wifiKey = "";
    private TextView clockView;
    private TextView dateView;

    private final BroadcastReceiver wifiReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            if (current == SECTION_NETWORK) refreshWifi();
        }
    };

    private final Runnable ticker = new Runnable() {
        @Override
        public void run() {
            tickCount++;
            if (current == SECTION_DATE) updateClock();
            // Procura redes a cada 15 s enquanto a secção Wi-Fi está aberta
            if (current == SECTION_NETWORK && tickCount % 15 == 0) wifi.startScan();
            handler.postDelayed(this, 1000);
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_settings);

        wifi = new WifiController(this);
        repo = new AppRepository(this);

        sectionTitle = findViewById(R.id.sectionTitle);
        sectionDesc = findViewById(R.id.sectionDesc);
        contentContainer = findViewById(R.id.contentContainer);
        LinearLayout menu = findViewById(R.id.menuContainer);

        for (int i = 0; i < TITLES.length; i++) {
            final int index = i;
            View item = getLayoutInflater().inflate(R.layout.item_setting_menu, menu, false);
            ((ImageView) item.findViewById(R.id.menuIcon)).setImageResource(ICONS[i]);
            ((TextView) item.findViewById(R.id.menuText)).setText(TITLES[i]);
            item.setOnFocusChangeListener((v, hasFocus) -> {
                if (hasFocus) select(index);
            });
            item.setOnClickListener(v -> select(index));
            menu.addView(item);
            menuViews.add(item);
        }

        IntentFilter filter = new IntentFilter();
        filter.addAction(WifiManager.SCAN_RESULTS_AVAILABLE_ACTION);
        filter.addAction(WifiManager.NETWORK_STATE_CHANGED_ACTION);
        filter.addAction(WifiManager.WIFI_STATE_CHANGED_ACTION);
        registerReceiver(wifiReceiver, filter);

        AppFonts.apply(this, findViewById(android.R.id.content));
        select(SECTION_NETWORK);
        menuViews.get(SECTION_NETWORK).post(() -> menuViews.get(SECTION_NETWORK).requestFocus());
    }

    @Override
    protected void onResume() {
        super.onResume();
        handler.removeCallbacks(ticker);
        handler.post(ticker);
    }

    @Override
    protected void onPause() {
        handler.removeCallbacks(ticker);
        super.onPause();
    }

    @Override
    protected void onDestroy() {
        unregisterReceiver(wifiReceiver);
        super.onDestroy();
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQ_LOCATION || requestCode == REQ_STORAGE) {
            select(current); // reconstrói a secção com o novo estado de permissões
        }
    }

    // ------------------------------------------------------------------ Navegação

    private void select(int index) {
        current = index;
        for (int i = 0; i < menuViews.size(); i++) {
            menuViews.get(i).setSelected(i == index);
        }
        sectionTitle.setText(TITLES[index]);
        sectionDesc.setText(DESCS[index]);

        contentContainer.removeAllViews();
        wifiToggle = null;
        wifiStatus = null;
        wifiList = null;
        wifiKey = "";
        clockView = null;
        dateView = null;

        View content;
        switch (index) {
            case SECTION_NETWORK: content = buildNetwork(); break;
            case SECTION_DISPLAY: content = buildDisplay(); break;
            case SECTION_APPS: content = buildApps(); break;
            case SECTION_STORAGE: content = buildStorage(); break;
            case SECTION_LANGUAGE: content = buildLanguage(); break;
            case SECTION_DATE: content = buildDate(); break;
            default: content = buildAbout(); break;
        }
        AppFonts.apply(this, content);
        contentContainer.addView(content, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        if (index == SECTION_NETWORK) {
            refreshWifi();
            wifi.startScan();
        }
        if (index == SECTION_DATE) updateClock();
    }

    // ------------------------------------------------------------------ Wi-Fi

    private View buildNetwork() {
        LinearLayout root = column();

        LinearLayout header = row();
        TextView label = text("Wi-Fi", 22, R.color.text_primary);
        header.addView(label, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        wifiToggle = chip("");
        wifiToggle.setOnClickListener(v -> {
            wifi.setEnabled(!wifi.isEnabled());
            handler.postDelayed(this::refreshWifi, 800);
        });
        header.addView(wifiToggle);
        root.addView(header, matchWidth(0));

        wifiStatus = text("", 16, R.color.text_secondary);
        root.addView(wifiStatus, matchWidth(10));

        if (!wifi.isAvailable()) {
            root.addView(text("Este dispositivo não tem Wi-Fi.", 16, R.color.text_secondary), matchWidth(16));
            return root;
        }

        if (!hasLocationPermission()) {
            root.addView(text("Para listar as redes, o Android exige permissão de localização.",
                    16, R.color.text_secondary), matchWidth(16));
            TextView allow = chip("Permitir localização");
            allow.setOnClickListener(v -> requestPermissions(
                    new String[]{Manifest.permission.ACCESS_FINE_LOCATION,
                            Manifest.permission.ACCESS_COARSE_LOCATION},
                    REQ_LOCATION));
            root.addView(allow, wrap(8));
        }

        TextView scan = chip("Procurar redes");
        scan.setOnClickListener(v -> {
            wifi.startScan();
            toast("A procurar redes...");
        });
        root.addView(scan, wrap(12));

        ScrollView scroll = new ScrollView(this);
        wifiList = column();
        scroll.addView(wifiList);
        root.addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        return root;
    }

    private void refreshWifi() {
        if (current != SECTION_NETWORK || wifiToggle == null || wifiStatus == null || wifiList == null) return;

        boolean enabled = wifi.isEnabled();
        wifiToggle.setText(enabled ? "Ligado" : "Desligado");
        wifiToggle.setTextColor(getColor(enabled ? R.color.ok : R.color.error));

        String connected = wifi.getConnectedSsid();
        if (!enabled) {
            wifiStatus.setText("Wi-Fi desligado");
        } else if (connected != null) {
            wifiStatus.setText("Ligado a " + connected);
        } else {
            wifiStatus.setText("Não ligado a nenhuma rede");
        }

        List<WifiController.WifiItem> items = enabled ? wifi.getNetworks() : new ArrayList<>();
        StringBuilder key = new StringBuilder(enabled ? "on" : "off");
        for (WifiController.WifiItem item : items) {
            key.append('|').append(item.ssid).append(item.level).append(item.connected).append(item.saved);
        }
        if (key.toString().equals(wifiKey)) return; // nada mudou: evita perder o foco
        wifiKey = key.toString();

        wifiList.removeAllViews();
        if (!enabled) {
            wifiList.addView(text("Ative o Wi-Fi para ver as redes disponíveis.", 16, R.color.text_secondary), matchWidth(12));
            return;
        }
        if (items.isEmpty()) {
            wifiList.addView(text("A procurar redes...", 16, R.color.text_secondary), matchWidth(12));
            return;
        }
        for (WifiController.WifiItem item : items) {
            wifiList.addView(networkRow(item), matchWidth(8));
        }
    }

    private View networkRow(WifiController.WifiItem item) {
        LinearLayout row = row();
        row.setBackgroundResource(R.drawable.bg_menu_item);
        row.setFocusable(true);
        row.setClickable(true);
        row.setPadding(dp(16), dp(10), dp(16), dp(10));

        LinearLayout texts = column();
        texts.addView(text(item.ssid, 18, R.color.text_primary), matchWidth(0));

        StringBuilder details = new StringBuilder();
        if (item.connected) details.append("Ligada · ");
        details.append(WifiController.signalLabel(item.level));
        details.append(item.secured ? " · Protegida" : " · Aberta");
        if (item.saved) details.append(" · Guardada");
        texts.addView(text(details.toString(), 14, R.color.text_secondary), matchWidth(2));

        row.addView(texts, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        row.setOnClickListener(v -> onNetworkClick(item));
        return row;
    }

    private void onNetworkClick(WifiController.WifiItem item) {
        if (item.connected) {
            new AlertDialog.Builder(this)
                    .setTitle(item.ssid)
                    .setItems(new String[]{"Desligar", "Esquecer rede"}, (dialog, which) -> {
                        if (which == 0) {
                            wifi.disconnect();
                        } else {
                            wifi.forget(item.ssid);
                        }
                        refreshLater();
                    })
                    .show();
            return;
        }

        if (item.saved && wifi.connectSaved(item.ssid)) {
            toast("A ligar a " + item.ssid + "...");
            refreshLater();
            return;
        }

        if (!item.secured) {
            wifi.connect(item.ssid, item.capabilities, null);
            toast("A ligar a " + item.ssid + "...");
            refreshLater();
            return;
        }

        askPassword(item);
    }

    private void askPassword(WifiController.WifiItem item) {
        final EditText input = new EditText(this);
        input.setHint("Palavra-passe");
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        new AlertDialog.Builder(this)
                .setTitle("Ligar a " + item.ssid)
                .setView(input)
                .setPositiveButton("Ligar", (dialog, which) -> {
                    String password = input.getText().toString();
                    boolean wep = item.capabilities.contains("WEP");
                    if (!wep && password.length() < 8) {
                        toast("A palavra-passe tem de ter pelo menos 8 caracteres");
                        return;
                    }
                    wifi.connect(item.ssid, item.capabilities, password);
                    refreshLater();
                })
                .setNegativeButton("Cancelar", null)
                .show();
    }

    private void refreshLater() {
        handler.postDelayed(this::refreshWifi, 1500);
    }

    private boolean hasLocationPermission() {
        return checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)
                == PackageManager.PERMISSION_GRANTED;
    }

    // ------------------------------------------------------------------ Ecrã

    private View buildDisplay() {
        LinearLayout root = column();
        root.addView(text("Papel de parede", 20, R.color.text_primary), matchWidth(0));

        LinearLayout row = row();
        int selected = repo.getWallpaperIndex();
        for (int i = 0; i < AppRepository.WALLPAPERS.length; i++) {
            final int index = i;
            LinearLayout card = column();

            FrameLayout frame = new FrameLayout(this);
            frame.setFocusable(true);
            frame.setClickable(true);
            frame.setForeground(getDrawable(R.drawable.fg_tile));
            ImageView image = new ImageView(this);
            image.setScaleType(ImageView.ScaleType.CENTER_CROP);
            image.setImageResource(AppRepository.WALLPAPERS[i]);
            frame.addView(image, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            frame.setOnClickListener(v -> {
                repo.setWallpaperIndex(index);
                toast("Papel de parede aplicado");
                select(SECTION_DISPLAY);
            });
            card.addView(frame, new LinearLayout.LayoutParams(dp(320), dp(180)));

            TextView caption = text((index == selected ? "Atual · " : "") + "Papel " + (i + 1),
                    16, index == selected ? R.color.accent : R.color.text_secondary);
            card.addView(caption, wrap(8));

            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.setMarginEnd(dp(24));
            row.addView(card, lp);
        }
        root.addView(row, wrap(16));
        return root;
    }

    // ------------------------------------------------------------------ Aplicações

    private View buildApps() {
        repo.reload();
        ScrollView scroll = new ScrollView(this);
        LinearLayout list = column();
        for (AppEntry app : repo.getAllApps()) {
            LinearLayout row = row();
            row.setBackgroundResource(R.drawable.bg_menu_item);
            row.setFocusable(true);
            row.setClickable(true);
            row.setPadding(dp(12), dp(8), dp(12), dp(8));

            ImageView icon = new ImageView(this);
            icon.setImageDrawable(app.icon);
            row.addView(icon, new LinearLayout.LayoutParams(dp(40), dp(40)));

            LinearLayout texts = column();
            texts.addView(text(app.label, 18, R.color.text_primary), matchWidth(0));
            texts.addView(text(app.packageName, 13, R.color.text_secondary), matchWidth(2));
            LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            tp.setMarginStart(dp(16));
            row.addView(texts, tp);

            row.setOnClickListener(v -> {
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
            });
            list.addView(row, matchWidth(8));
        }
        if (repo.getAllApps().isEmpty()) {
            list.addView(text("Sem aplicações instaladas.", 16, R.color.text_secondary), matchWidth(0));
        }
        scroll.addView(list);
        return scroll;
    }

    // ------------------------------------------------------------------ Armazenamento

    private View buildStorage() {
        LinearLayout root = column();
        boolean granted = checkSelfPermission(Manifest.permission.READ_EXTERNAL_STORAGE)
                == PackageManager.PERMISSION_GRANTED;
        if (!granted) {
            root.addView(text("Permita o acesso ao armazenamento para mostrar o espaço partilhado.",
                    16, R.color.text_secondary), matchWidth(0));
            TextView allow = chip("Permitir armazenamento");
            allow.setOnClickListener(v -> requestPermissions(
                    new String[]{Manifest.permission.READ_EXTERNAL_STORAGE,
                            Manifest.permission.WRITE_EXTERNAL_STORAGE},
                    REQ_STORAGE));
            root.addView(allow, wrap(8));
        }

        List<StorageInfo.Volume> volumes = StorageInfo.read(this);
        if (volumes.isEmpty()) {
            root.addView(text("Não foi possível ler o armazenamento.", 16, R.color.text_secondary), matchWidth(16));
        }
        for (StorageInfo.Volume v : volumes) {
            root.addView(text(v.name, 20, R.color.text_primary), matchWidth(20));

            ProgressBar bar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
            bar.setMax(1000);
            bar.setProgress((int) Math.round(v.usedFraction() * 1000));
            bar.setProgressTintList(ColorStateList.valueOf(getColor(R.color.accent)));
            bar.setProgressBackgroundTintList(ColorStateList.valueOf(getColor(R.color.chip)));
            root.addView(bar, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(14)));

            String percent = Math.round(v.usedFraction() * 100) + "%";
            root.addView(text("Usado " + StorageInfo.format(v.usedBytes())
                            + " de " + StorageInfo.format(v.totalBytes)
                            + " · Livre " + StorageInfo.format(v.freeBytes)
                            + " · " + percent,
                    15, R.color.text_secondary), matchWidth(8));
        }

        TextView refresh = chip("Atualizar");
        refresh.setOnClickListener(v -> select(SECTION_STORAGE));
        root.addView(refresh, wrap(24));
        return root;
    }

    // ------------------------------------------------------------------ Idioma, data e sobre

    private static final String[][] LANGUAGES = {
            {"pt-PT", "Português (Portugal)"},
            {"pt-BR", "Português (Brasil)"},
            {"en-US", "English (United States)"},
            {"es-ES", "Español"},
            {"fr-FR", "Français"}
    };

    private static final String[] TIME_ZONES = {
            "Africa/Luanda", "Europe/Lisbon", "Europe/London", "Europe/Paris",
            "America/Sao_Paulo", "America/New_York", "Asia/Dubai", "Asia/Tokyo", "UTC"
    };

    private View buildLanguage() {
        Locale current = Locale.getDefault();
        LinearLayout root = column();
        root.addView(text("Idioma atual: " + current.getDisplayName(current), 22, R.color.text_primary), matchWidth(0));

        if (!SystemTools.hasPermission(this, SystemTools.PERM_CHANGE_CONFIGURATION)) {
            root.addView(text("Sem permissão de sistema (CHANGE_CONFIGURATION). Instale a app em "
                    + "/system/priv-app e assine-a com a chave da plataforma para alterar o idioma.",
                    15, R.color.text_secondary), matchWidth(12));
        }

        for (String[] lang : LANGUAGES) {
            TextView option = chip(lang[1]);
            option.setOnClickListener(v -> {
                Locale locale = Locale.forLanguageTag(lang[0]);
                if (SystemTools.setSystemLocale(this, locale)) {
                    toast("Idioma alterado para " + lang[1]);
                } else {
                    toast("Não foi possível alterar o idioma");
                }
            });
            root.addView(option, wrap(10));
        }
        return root;
    }

    private View buildDate() {
        LinearLayout root = column();
        clockView = text("", 72, R.color.text_primary);
        clockView.setTag(AppFonts.TAG_DISPLAY);
        root.addView(clockView, matchWidth(0));

        dateView = text("", 22, R.color.text_secondary);
        root.addView(dateView, matchWidth(4));

        String zone = TimeZone.getDefault().getDisplayName(false, TimeZone.LONG, Locale.getDefault());
        root.addView(text("Fuso horário: " + zone, 18, R.color.text_secondary), matchWidth(20));

        TextView zoneButton = chip("Alterar fuso horário");
        zoneButton.setOnClickListener(v -> new AlertDialog.Builder(this)
                .setTitle("Fuso horário")
                .setItems(TIME_ZONES, (dialog, which) -> {
                    if (SystemTools.setTimeZone(this, TIME_ZONES[which])) {
                        toast("Fuso horário alterado");
                    } else {
                        toast("Sem permissão de sistema (SET_TIME_ZONE)");
                    }
                })
                .show());
        root.addView(zoneButton, wrap(16));

        TextView dateButton = chip("Definir data e hora");
        dateButton.setOnClickListener(v -> pickDateTime());
        root.addView(dateButton, wrap(10));

        if (!SystemTools.hasPermission(this, SystemTools.PERM_SET_TIME)) {
            root.addView(text("Alterar a data ou a hora exige permissão de sistema (SET_TIME).",
                    15, R.color.text_secondary), matchWidth(12));
        }
        return root;
    }

    private void pickDateTime() {
        Calendar now = Calendar.getInstance();
        new DatePickerDialog(this, (view, year, month, day) ->
                new TimePickerDialog(this, (tp, hour, minute) -> {
                    Calendar chosen = Calendar.getInstance();
                    chosen.set(year, month, day, hour, minute, 0);
                    if (SystemTools.setSystemTime(this, chosen.getTimeInMillis())) {
                        toast("Data e hora atualizadas");
                    } else {
                        toast("Sem permissão de sistema (SET_TIME)");
                    }
                }, now.get(Calendar.HOUR_OF_DAY), now.get(Calendar.MINUTE), true).show(),
                now.get(Calendar.YEAR), now.get(Calendar.MONTH), now.get(Calendar.DAY_OF_MONTH)).show();
    }

    private void updateClock() {
        if (clockView == null || dateView == null) return;
        Date now = new Date();
        clockView.setText(new SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(now));
        String date = new SimpleDateFormat("EEEE, d MMMM yyyy", Locale.getDefault()).format(now);
        dateView.setText(date.isEmpty() ? date
                : date.substring(0, 1).toUpperCase(Locale.getDefault()) + date.substring(1));
    }

    private View buildAbout() {
        LinearLayout root = column();
        addInfoRow(root, "Versão do Android", Build.VERSION.RELEASE);
        addInfoRow(root, "Nível de API", String.valueOf(Build.VERSION.SDK_INT));
        addInfoRow(root, "Modelo", Build.MODEL);
        addInfoRow(root, "Número de compilação", Build.DISPLAY);
        addInfoRow(root, "Endereço IP", getIpAddress());
        return root;
    }

    private void addInfoRow(LinearLayout parent, String label, String value) {
        LinearLayout row = row();
        row.setPadding(0, dp(8), 0, dp(8));
        TextView labelView = text(label, 16, R.color.text_secondary);
        row.addView(labelView, new LinearLayout.LayoutParams(dp(280), ViewGroup.LayoutParams.WRAP_CONTENT));
        TextView valueView = text(value, 16, R.color.text_primary);
        row.addView(valueView, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        parent.addView(row, matchWidth(0));
    }

    private String getIpAddress() {
        try {
            for (NetworkInterface ni : Collections.list(NetworkInterface.getNetworkInterfaces())) {
                if (!ni.isUp() || ni.isLoopback()) continue;
                for (InetAddress address : Collections.list(ni.getInetAddresses())) {
                    if (!address.isLoopbackAddress() && address instanceof Inet4Address) {
                        return address.getHostAddress();
                    }
                }
            }
        } catch (Exception ignored) {
            // sem interface disponível
        }
        return "Indisponível";
    }

    // ------------------------------------------------------------------ Helpers de vistas

    private TextView text(String value, int sp, int colorRes) {
        TextView t = new TextView(this);
        t.setText(value);
        t.setTextSize(sp);
        t.setTextColor(getColor(colorRes));
        return t;
    }

    private TextView chip(String label) {
        TextView t = text(label, 18, R.color.text_primary);
        t.setBackgroundResource(R.drawable.bg_button);
        t.setFocusable(true);
        t.setClickable(true);
        t.setPadding(dp(24), dp(10), dp(24), dp(10));
        return t;
    }

    private LinearLayout column() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    private LinearLayout row() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.HORIZONTAL);
        l.setGravity(android.view.Gravity.CENTER_VERTICAL);
        return l;
    }

    private LinearLayout.LayoutParams matchWidth(int topDp) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(topDp);
        return lp;
    }

    private LinearLayout.LayoutParams wrap(int topDp) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(topDp);
        return lp;
    }

    private void toast(String message) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
