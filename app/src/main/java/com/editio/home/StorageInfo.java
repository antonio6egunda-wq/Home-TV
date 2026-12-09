package com.editio.home;

import android.content.Context;
import android.os.Environment;
import android.os.StatFs;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Lê os blocos reais do sistema de ficheiros com android.os.StatFs.
 * Não precisa de permissões para ler /data nem o armazenamento partilhado.
 */
public final class StorageInfo {

    public static final class Volume {
        public final String name;
        public final long totalBytes;
        public final long freeBytes;

        Volume(String name, long totalBytes, long freeBytes) {
            this.name = name;
            this.totalBytes = totalBytes;
            this.freeBytes = freeBytes;
        }

        public long usedBytes() {
            return totalBytes - freeBytes;
        }

        /** Fração usada entre 0 e 1. */
        public double usedFraction() {
            return totalBytes <= 0 ? 0 : (double) usedBytes() / totalBytes;
        }
    }

    private StorageInfo() {
    }

    public static List<Volume> read(Context context) {
        List<Volume> volumes = new ArrayList<>();
        addVolume(volumes, "Dados do sistema (/data)", Environment.getDataDirectory());
        File shared = Environment.getExternalStorageDirectory();
        if (shared != null) {
            addVolume(volumes, "Armazenamento partilhado", shared);
        }
        return volumes;
    }

    private static void addVolume(List<Volume> out, String name, File dir) {
        if (dir == null || !dir.exists()) return;
        try {
            StatFs fs = new StatFs(dir.getAbsolutePath());
            long blockSize = fs.getBlockSizeLong();
            long total = fs.getBlockCountLong() * blockSize;
            long free = fs.getFreeBlocksLong() * blockSize; // blocos realmente livres
            out.add(new Volume(name, total, free));
        } catch (IllegalArgumentException | SecurityException ignored) {
            // caminho não suportado por este dispositivo
        }
    }

    public static String format(long bytes) {
        if (bytes >= 1024L * 1024 * 1024) {
            return String.format(Locale.getDefault(), "%.1f GB", bytes / (1024.0 * 1024 * 1024));
        }
        if (bytes >= 1024L * 1024) {
            return String.format(Locale.getDefault(), "%.0f MB", bytes / (1024.0 * 1024));
        }
        return String.format(Locale.getDefault(), "%.0f KB", bytes / 1024.0);
    }
}
