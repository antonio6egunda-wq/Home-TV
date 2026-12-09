package com.editio.home;

import android.content.Context;
import android.net.wifi.ScanResult;
import android.net.wifi.SupplicantState;
import android.net.wifi.WifiConfiguration;
import android.net.wifi.WifiInfo;
import android.net.wifi.WifiManager;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Operações Wi-Fi feitas dentro da app com WifiManager (API 25). */
public final class WifiController {

    public static final class WifiItem {
        public final String ssid;
        public final String capabilities;
        /** 0 (fraco) a 3 (forte). */
        public final int level;
        public final boolean secured;
        public final boolean saved;
        public final boolean connected;

        WifiItem(String ssid, String capabilities, int level,
                 boolean secured, boolean saved, boolean connected) {
            this.ssid = ssid;
            this.capabilities = capabilities == null ? "" : capabilities;
            this.level = level;
            this.secured = secured;
            this.saved = saved;
            this.connected = connected;
        }
    }

    private final WifiManager wifi;

    public WifiController(Context context) {
        wifi = (WifiManager) context.getApplicationContext().getSystemService(Context.WIFI_SERVICE);
    }

    public boolean isAvailable() {
        return wifi != null;
    }

    public boolean isEnabled() {
        return wifi != null && wifi.isWifiEnabled();
    }

    public void setEnabled(boolean enabled) {
        if (wifi != null) wifi.setWifiEnabled(enabled);
    }

    public void startScan() {
        if (wifi != null && isEnabled()) wifi.startScan();
    }

    public String getConnectedSsid() {
        if (!isEnabled()) return null;
        WifiInfo info = wifi.getConnectionInfo();
        if (info == null || info.getNetworkId() == -1
                || info.getSupplicantState() != SupplicantState.COMPLETED) {
            return null;
        }
        return unquote(info.getSSID());
    }

    /** Redes encontradas (uma entrada por SSID), ligada primeiro, depois por sinal. */
    public List<WifiItem> getNetworks() {
        List<WifiItem> result = new ArrayList<>();
        if (!isEnabled()) return result;

        String connected = getConnectedSsid();
        Map<String, WifiConfiguration> saved = savedByName();

        Map<String, ScanResult> best = new HashMap<>();
        List<ScanResult> scan;
        try {
            scan = wifi.getScanResults();
        } catch (SecurityException e) {
            scan = null; // sem permissão de localização o Android não devolve redes
        }
        if (scan != null) {
            for (ScanResult r : scan) {
                if (r.SSID == null || r.SSID.isEmpty()) continue;
                ScanResult old = best.get(r.SSID);
                if (old == null || r.level > old.level) best.put(r.SSID, r);
            }
        }

        for (ScanResult r : best.values()) {
            result.add(new WifiItem(
                    r.SSID,
                    r.capabilities,
                    WifiManager.calculateSignalLevel(r.level, 4),
                    isSecured(r.capabilities),
                    saved.containsKey(r.SSID),
                    r.SSID.equals(connected)));
        }

        Collections.sort(result, (a, b) -> {
            if (a.connected != b.connected) return a.connected ? -1 : 1;
            if (a.level != b.level) return b.level - a.level;
            return a.ssid.compareToIgnoreCase(b.ssid);
        });
        return result;
    }

    /** Liga a uma rede nova ou atualiza a palavra-passe de uma rede já guardada. */
    public boolean connect(String ssid, String capabilities, String password) {
        if (wifi == null) return false;
        if (!isEnabled()) wifi.setWifiEnabled(true);

        WifiConfiguration config = new WifiConfiguration();
        config.SSID = quote(ssid);

        if (!isSecured(capabilities)) {
            config.allowedKeyManagement.set(WifiConfiguration.KeyMgmt.NONE);
        } else if (capabilities.contains("WEP")) {
            config.allowedKeyManagement.set(WifiConfiguration.KeyMgmt.NONE);
            config.wepKeys[0] = quote(password);
            config.wepTxKeyIndex = 0;
        } else {
            config.allowedKeyManagement.set(WifiConfiguration.KeyMgmt.WPA_PSK);
            config.preSharedKey = quote(password);
        }

        forget(ssid); // substitui configuração antiga (palavra-passe errada, por exemplo)
        int netId = wifi.addNetwork(config);
        return netId != -1 && enable(netId);
    }

    /** Liga a uma rede já guardada sem pedir a palavra-passe novamente. */
    public boolean connectSaved(String ssid) {
        WifiConfiguration config = savedByName().get(ssid);
        return config != null && enable(config.networkId);
    }

    public void disconnect() {
        if (wifi != null) wifi.disconnect();
    }

    /** Esquece a rede guardada. */
    public boolean forget(String ssid) {
        if (wifi == null) return false;
        boolean removed = false;
        List<WifiConfiguration> configs = wifi.getConfiguredNetworks();
        if (configs != null) {
            for (WifiConfiguration c : configs) {
                if (c.SSID != null && ssid.equals(unquote(c.SSID))) {
                    removed |= wifi.removeNetwork(c.networkId);
                }
            }
        }
        if (removed) wifi.saveConfiguration();
        return removed;
    }

    private boolean enable(int netId) {
        wifi.disconnect();
        boolean ok = wifi.enableNetwork(netId, true);
        wifi.reconnect();
        wifi.saveConfiguration();
        return ok;
    }

    private Map<String, WifiConfiguration> savedByName() {
        Map<String, WifiConfiguration> map = new HashMap<>();
        if (wifi == null) return map;
        List<WifiConfiguration> configs = wifi.getConfiguredNetworks();
        if (configs != null) {
            for (WifiConfiguration c : configs) {
                if (c.SSID != null) map.put(unquote(c.SSID), c);
            }
        }
        return map;
    }

    public static boolean isSecured(String capabilities) {
        if (capabilities == null) return false;
        return capabilities.contains("WPA") || capabilities.contains("WEP")
                || capabilities.contains("EAP") || capabilities.contains("SAE");
    }

    public static String signalLabel(int level) {
        switch (level) {
            case 3: return "Forte";
            case 2: return "Boa";
            case 1: return "Média";
            default: return "Fraca";
        }
    }

    private static String quote(String s) {
        return "\"" + s + "\"";
    }

    private static String unquote(String s) {
        if (s == null) return null;
        if (s.length() >= 2 && s.startsWith("\"") && s.endsWith("\"")) {
            return s.substring(1, s.length() - 1);
        }
        return s;
    }
}
