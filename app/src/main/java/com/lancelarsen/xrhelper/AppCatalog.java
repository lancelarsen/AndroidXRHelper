package com.lancelarsen.xrhelper;

import android.content.*;
import android.content.pm.*;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.AdaptiveIconDrawable;
import android.graphics.drawable.LayerDrawable;
import java.util.*;

/** Launcher-visible apps only; install source and project ownership are separate facts. */
final class AppCatalog {
    // Draw both original layers without Android's launcher mask. Legacy artwork is already complete.
    static Drawable unmaskedIcon(Drawable icon) {
        if (!(icon instanceof AdaptiveIconDrawable adaptive)) return icon;
        Drawable background = adaptive.getBackground(), foreground = adaptive.getForeground();
        if (background == null || foreground == null) return foreground != null ? foreground : background != null ? background : icon;
        LayerDrawable layers = new LayerDrawable(new Drawable[]{background, foreground});
        layers.setPaddingMode(LayerDrawable.PADDING_MODE_STACK);
        return layers;
    }
    record Entry(String packageName, String label, Drawable icon, Intent launch, String version,
                 long build, long updated, String source, boolean mine) {}
    static boolean likelySideload(int flags, String source) {
        int excluded = ApplicationInfo.FLAG_SYSTEM | ApplicationInfo.FLAG_UPDATED_SYSTEM_APP
                | ApplicationInfo.FLAG_TEST_ONLY;
        return (flags & excluded) == 0 && (source.equals("ADB") || source.equals("Sideloaded")
                || source.equals("Unknown"));
    }
    static String sourceLabel(String installer, int source) {
        if ("com.android.vending".equals(installer)) return "Google Play";
        if ("com.android.shell".equals(installer)) return "ADB";
        if (source == PackageInstaller.PACKAGE_SOURCE_STORE) return "Store";
        if (source == PackageInstaller.PACKAGE_SOURCE_LOCAL_FILE || source == PackageInstaller.PACKAGE_SOURCE_DOWNLOADED_FILE) return "Sideloaded";
        return installer == null ? "Unknown" : installer;
    }
    static List<Entry> load(Context context) {
        PackageManager pm = context.getPackageManager();
        var prefs = context.getSharedPreferences("projects", Context.MODE_PRIVATE);
        Map<String, Entry> apps = new TreeMap<>();
        Intent query = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
        for (ResolveInfo info : pm.queryIntentActivities(query, 0)) {
            String pkg = info.activityInfo.packageName;
            if (apps.containsKey(pkg)) continue;
            try {
                PackageInfo details = pm.getPackageInfo(pkg, 0);
                String source = "Unknown";
                try {
                    InstallSourceInfo install = pm.getInstallSourceInfo(pkg);
                    source = sourceLabel(install.getInstallingPackageName(), android.os.Build.VERSION.SDK_INT >= 33 ? install.getPackageSource() : 0);
                } catch (SecurityException ignored) { /* Unknown is honest. */ }
                Intent launch = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
                        .setComponent(new ComponentName(pkg, info.activityInfo.name)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                apps.put(pkg, new Entry(pkg, info.loadLabel(pm).toString(), unmaskedIcon(info.loadIcon(pm)), launch,
                        details.versionName == null ? "Unknown" : details.versionName, details.getLongVersionCode(),
                        details.lastUpdateTime, source, prefs.getBoolean(pkg, likelySideload(details.applicationInfo.flags, source))));
            } catch (PackageManager.NameNotFoundException | SecurityException ignored) { /* Removed during scan. */ }
        }
        List<Entry> result = new ArrayList<>(apps.values());
        result.sort(Comparator.comparingLong(Entry::updated).reversed().thenComparing(Entry::label, String.CASE_INSENSITIVE_ORDER));
        return result;
    }
}
