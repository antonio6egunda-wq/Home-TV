package com.editio.home;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInstaller;
import android.content.pm.PackageManager;
import android.content.res.Configuration;

import java.lang.reflect.Method;
import java.util.Locale;

/**
 * Operações de sistema. Só funcionam quando a app é instalada como aplicação privilegiada
 * (/system/priv-app, assinada com a chave da plataforma). Sem essas permissões devolvem false
 * e a interface usa os caminhos normais (diálogos do sistema).
 */
public final class SystemTools {

    public static final String PERM_CHANGE_CONFIGURATION = "android.permission.CHANGE_CONFIGURATION";
    public static final String PERM_SET_TIME = "android.permission.SET_TIME";
    public static final String PERM_SET_TIME_ZONE = "android.permission.SET_TIME_ZONE";
    public static final String PERM_DELETE_PACKAGES = "android.permission.DELETE_PACKAGES";

    public static final String ACTION_UNINSTALL_RESULT = "com.editio.home.UNINSTALL_RESULT";

    private SystemTools() {
    }

    public static boolean hasPermission(Context context, String permission) {
        return context.checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED;
    }

    /**
     * Altera o idioma global. Usa ActivityManagerNative (classe oculta) por reflexão
     * e a permissão CHANGE_CONFIGURATION.
     */
    public static boolean setSystemLocale(Context context, Locale locale) {
        if (!hasPermission(context, PERM_CHANGE_CONFIGURATION)) return false;
        try {
            Class<?> amNative = Class.forName("android.app.ActivityManagerNative");
            Object am = amNative.getMethod("getDefault").invoke(null);

            Class<?> iam = Class.forName("android.app.IActivityManager");
            Method update = iam.getMethod("updateConfiguration", Configuration.class);

            Configuration config = new Configuration(context.getResources().getConfiguration());
            config.setLocale(locale);
            update.invoke(am, config);
            return true;
        } catch (ReflectiveOperationException | RuntimeException e) {
            return false;
        }
    }

    /** Define o fuso horário do sistema via AlarmManager (requer SET_TIME_ZONE). */
    public static boolean setTimeZone(Context context, String zoneId) {
        if (!hasPermission(context, PERM_SET_TIME_ZONE)) return false;
        try {
            AlarmManager am = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
            am.setTimeZone(zoneId);
            return true;
        } catch (SecurityException e) {
            return false;
        }
    }

    /** Define a data e hora do sistema via AlarmManager (requer SET_TIME). */
    public static boolean setSystemTime(Context context, long millis) {
        if (!hasPermission(context, PERM_SET_TIME)) return false;
        try {
            AlarmManager am = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
            am.setTime(millis);
            return true;
        } catch (SecurityException e) {
            return false;
        }
    }

    /**
     * Desinstala em segundo plano com PackageInstaller (requer DELETE_PACKAGES).
     * Lança SecurityException se a app não for privilegiada.
     * Se o sistema precisar de confirmação, o resultado é tratado em UninstallResultReceiver.
     */
    public static void uninstallSilently(Context context, String packageName) {
        PackageInstaller installer = context.getPackageManager().getPackageInstaller();
        Intent intent = new Intent(context, UninstallResultReceiver.class)
                .setAction(ACTION_UNINSTALL_RESULT);
        PendingIntent pi = PendingIntent.getBroadcast(
                context, packageName.hashCode(), intent, PendingIntent.FLAG_UPDATE_CURRENT);
        installer.uninstall(packageName, pi.getIntentSender());
    }
}
